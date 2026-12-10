/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.station.service;

import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.auth.StationUserType;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.api.refusal.StationRefusal;
import dev.chojo.ember.conf.file.elements.Api;
import dev.chojo.ember.event.DomainEventBus;
import dev.chojo.ember.feature.accountlink.entity.LinkOrigin;
import dev.chojo.ember.feature.accountlink.repository.AccountLinkRepository;
import dev.chojo.ember.feature.accountlink.service.TestAccountLinks;
import dev.chojo.ember.feature.attendance.entity.AttendanceFieldConfig;
import dev.chojo.ember.feature.events.entity.RegistrationDeadline;
import dev.chojo.ember.feature.events.entity.StationEvent;
import dev.chojo.ember.feature.federation.entity.LendingMessage;
import dev.chojo.ember.feature.federation.entity.LendingRequest;
import dev.chojo.ember.feature.federation.repository.FederationRepository;
import dev.chojo.ember.feature.federation.repository.LendingRepository;
import dev.chojo.ember.feature.federation.service.LendingUidClashes;
import dev.chojo.ember.feature.federationgroup.transport.GroupsOnTheMove;
import dev.chojo.ember.feature.form.entity.FormPurpose;
import dev.chojo.ember.feature.form.entity.FormQuestionConfig;
import dev.chojo.ember.feature.form.entity.FormQuestionType;
import dev.chojo.ember.feature.inventory.entity.InventoryType;
import dev.chojo.ember.feature.members.entity.MemberGroup;
import dev.chojo.ember.feature.members.entity.MemberGroupSet;
import dev.chojo.ember.feature.members.entity.Permission;
import dev.chojo.ember.feature.members.entity.ProfileField;
import dev.chojo.ember.feature.members.entity.ProfileFieldConfig;
import dev.chojo.ember.feature.members.entity.ProfileFieldScope;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.members.repository.MemberGroupSetRepository;
import dev.chojo.ember.feature.question.FieldType;
import dev.chojo.ember.feature.station.entity.StationModule;
import dev.chojo.ember.feature.station.repository.StationOverviewRepository;
import dev.chojo.ember.feature.station.transfer.AccountCredentialTableImporter;
import dev.chojo.ember.feature.station.transfer.AccountTableImporter;
import dev.chojo.ember.feature.station.transfer.ActiveImports;
import dev.chojo.ember.feature.station.transfer.DisabledModuleTableImporter;
import dev.chojo.ember.feature.station.transfer.StationTableImporter;
import dev.chojo.ember.feature.station.transfer.TransferPace;
import dev.chojo.ember.lifecycle.TaskScheduler;
import dev.chojo.ember.repository.RepositoryTestBase;
import dev.chojo.ember.util.TestRemoteUrlValidator;
import dev.chojo.ember.util.TestStationKeys;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import tools.jackson.databind.node.StringNode;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

/**
 * End-to-end station transfer test driving the metadata-driven engines:
 * {@link StationExportService} produces a bundle keyed by DB table names, and
 * {@link StationImportService} consumes it via {@code GenericTableImporter} +
 * {@code TableOrder}.
 *
 * <p>Each test that consumes a round-trip bundle deletes the source-side station before
 * the import to simulate cross-instance reality (the testcontainer DB is shared between
 * source and target).
 */
@Tag("database")
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class StationTransferTest extends RepositoryTestBase {
    private static StationExportService exportService;
    private static StationImportService importService;
    private static int sourceStationId;
    private static Map<String, Object> exportedData;

    private static int sourceManagerId;
    private static int sourceTrainerId;
    private static int sourceChildId;

    /** Collects every wire entry the exporter produces for {@code stationId} into a single Map. */
    private static Map<String, Object> exportAllTables(int stationId) {
        Map<String, Object> bundle = new LinkedHashMap<>();
        for (String table : exportService.getTableOrder()) {
            try {
                var page = exportService.exportTable(stationId, table, 0, 10_000);
                Object payload = page.get(table);
                if (payload != null) bundle.put(table, payload);
            } catch (Exception e) {
                throw new RuntimeException("Failed to export table: " + table, e);
            }
        }
        return bundle;
    }

    @BeforeAll
    static void setup() {
        exportService = new StationExportService(
                stationRepo,
                TestStationKeys.transfer(),
                TestStationKeys.partnersLeftBehind(),
                mock(GroupsOnTheMove.class),
                TestStationKeys.aiKeyTransfer(),
                new Api());
        var stationImporter = new StationTableImporter(stationRepo);
        importService = new StationImportService(
                stationRepo,
                exportService,
                new Api(),
                null,
                null,
                null,
                TestStationKeys.partnerFixup(new FederationRepository(), null),
                TestStationKeys.transfer(),
                TestStationKeys.partnersLeftBehind(),
                mock(GroupsOnTheMove.class),
                new LendingUidClashes(new LendingRepository()),
                TestStationKeys.aiKeyTransfer(),
                TestRemoteUrlValidator.permissive(),
                TestRemoteUrlValidator.permissiveOutbound(),
                TransferPace.unthrottled(),
                stationImporter,
                Set.of(
                        stationImporter,
                        new AccountTableImporter(accountRepo, stationMemberRepo),
                        new AccountCredentialTableImporter(accountRepo, passkeyModeService),
                        new DisabledModuleTableImporter(stationRepo)),
                accountRepo,
                org.mockito.Mockito.mock(dev.chojo.ember.feature.account.service.AuthService.class),
                TestAccountLinks.importedLinks(accountRepo, stationRepo, stationMemberRepo),
                new ActiveImports(),
                new TaskScheduler(),
                new DomainEventBus(Set.of()));

        var station = stationRepo.create("Jugendfeuerwehr Musterstadt");
        sourceStationId = station.id();
        stationRepo.updateTimezone(sourceStationId, "Europe/Berlin");
        stationRepo.updateLocale(sourceStationId, "de-DE");
        stationRepo.setDisabledModules(sourceStationId, Set.of(StationModule.LOST_AND_FOUND));

        var managerAccount = accountRepo.create("manager@jf-musterstadt.de", "Thomas", "Müller", true);
        var manager = stationMemberRepo.create(sourceStationId, managerAccount.id());
        sourceManagerId = manager.id();

        var trainerAccount = accountRepo.create("trainer@jf-musterstadt.de", "Sandra", "Weber", true);
        var trainer = stationMemberRepo.create(sourceStationId, trainerAccount.id());
        sourceTrainerId = trainer.id();

        var guardianAccount = accountRepo.create("eltern@jf-musterstadt.de", "Maria", "Schmidt", true);
        var guardian = stationMemberRepo.create(sourceStationId, guardianAccount.id());

        var childAccount = accountRepo.create("kind@jf-musterstadt.de", "Luca", "Schmidt", true);
        var child = stationMemberRepo.create(sourceStationId, childAccount.id());
        sourceChildId = child.id();

        var formerAccount = accountRepo.create("ehemalig@jf-musterstadt.de", "Max", "Alt", true);
        var former = stationMemberRepo.create(sourceStationId, formerAccount.id());

        Permission managerPerm = stationMemberRepo
                .findPermissionByName(StationPermission.STATION_ADMINISTRATOR)
                .orElseThrow();
        Permission loginPerm =
                stationMemberRepo.findPermissionByName(StationPermission.LOGIN).orElseThrow();
        Permission memberPerm =
                stationMemberRepo.findPermissionByName(StationPermission.USER).orElseThrow();
        Permission guardianPerm = stationMemberRepo
                .findPermissionByName(StationPermission.MEMBER_GUARDIAN)
                .orElseThrow();
        Permission attendancePerm = stationMemberRepo
                .findPermissionByName(StationPermission.ATTENDANCE_MANAGER)
                .orElseThrow();

        stationMemberRepo.grantPermission(manager.id(), managerPerm.id());
        stationMemberRepo.grantPermission(trainer.id(), loginPerm.id());
        stationMemberRepo.grantPermission(trainer.id(), attendancePerm.id());
        stationMemberRepo.grantPermission(guardian.id(), guardianPerm.id());
        stationMemberRepo.grantPermission(child.id(), memberPerm.id());
        stationMemberRepo.grantPermission(former.id(), memberPerm.id());

        stationMemberRepo.setUserType(manager.id(), StationUserType.MANAGER);
        stationMemberRepo.setUserType(trainer.id(), StationUserType.TEAM);
        stationMemberRepo.setUserType(guardian.id(), StationUserType.GUARDIAN);
        stationMemberRepo.setUserType(child.id(), StationUserType.MEMBER);
        stationMemberRepo.setUserType(former.id(), StationUserType.MEMBER);

        stationMemberRepo.addManager(guardian.id(), child.id());

        var anfaenger = memberGroupRepo.create(sourceStationId, "Anfänger");
        var fortgeschritten = memberGroupRepo.create(sourceStationId, "Fortgeschrittene");
        memberGroupRepo.addMember(anfaenger.id(), child.id());
        memberGroupRepo.addMember(fortgeschritten.id(), trainer.id());
        memberGroupRepo.addMember(fortgeschritten.id(), manager.id());
        var levels = new MemberGroupSetRepository().create(sourceStationId, "Stufen");
        memberGroupRepo.assignSet(anfaenger.id(), levels.id());
        memberGroupRepo.assignSet(fortgeschritten.id(), levels.id());
        memberGroupRepo.replaceUserTypes(fortgeschritten.id(), List.of(StationUserType.TEAM, StationUserType.MANAGER));

        var tagSchwimmer = userTagRepo.create(sourceStationId, "Schwimmer");
        var tagErsteHilfe = userTagRepo.create(sourceStationId, "Erste Hilfe");
        userTagRepo.addMember(tagSchwimmer.id(), child.id());
        userTagRepo.addMember(tagSchwimmer.id(), trainer.id());
        userTagRepo.addMember(tagErsteHilfe.id(), manager.id());

        var fieldTelefon = profileFieldRepo.create(
                sourceStationId, "Telefon", FieldType.TEXT, ProfileFieldConfig.parse("{}"), false, false, null);
        profileFieldRepo.assignToRole(fieldTelefon.id(), ProfileFieldScope.MEMBER, 0, null, null, null);
        var fieldGeburtstag = profileFieldRepo.create(
                sourceStationId, "Geburtstag", FieldType.DATE, ProfileFieldConfig.parse("{}"), false, false, null);
        profileFieldRepo.assignToRole(fieldGeburtstag.id(), ProfileFieldScope.MEMBER, 1, null, null, null);
        var fieldNotizen = profileFieldRepo.create(
                sourceStationId, "Notizen", FieldType.TEXT, ProfileFieldConfig.parse("{}"), false, false, null);
        profileFieldRepo.assignToRole(fieldNotizen.id(), ProfileFieldScope.TEAM, 0, null, null, null);
        profileFieldRepo.setValue(manager.id(), fieldTelefon.id(), StringNode.valueOf("0151-11111"));
        profileFieldRepo.setValue(trainer.id(), fieldTelefon.id(), StringNode.valueOf("0151-22222"));
        profileFieldRepo.setValue(child.id(), fieldGeburtstag.id(), StringNode.valueOf("2012-05-15"));
        profileFieldRepo.setValue(trainer.id(), fieldNotizen.id(), StringNode.valueOf("Sehr zuverlässig"));

        var templateStandard = attendanceRepo.createTemplate(sourceStationId, "Standard-Übung");
        attendanceRepo.createTemplateField(
                templateStandard.id(), "Leiter", FieldType.MEMBER, AttendanceFieldConfig.parse("{}"), 0);
        attendanceRepo.createTemplateField(
                templateStandard.id(), "Thema", FieldType.TEXT, AttendanceFieldConfig.parse("{}"), 1);
        var templateSonder = attendanceRepo.createTemplate(sourceStationId, "Sondertermin");
        attendanceRepo.createTemplateField(
                templateSonder.id(), "Verantwortlich", FieldType.MEMBER, AttendanceFieldConfig.parse("{}"), 0);

        var catTraining = eventCategoryRepo.create(sourceStationId, "Training", 0, "#ff6421");
        var catSonder = eventCategoryRepo.create(sourceStationId, "Sondertermin", 1, null);

        var now = Instant.now();
        eventRepo.create(
                sourceStationId,
                "Montags Training",
                "Wöchentliches Training",
                StationEvent.EventType.RECURRING,
                1,
                now,
                now.plusSeconds(5400),
                templateStandard.id(),
                false,
                RegistrationDeadline.none(),
                false,
                catTraining.id(),
                null,
                null,
                null);
        eventRepo.create(
                sourceStationId,
                "Donnerstags Training",
                "Fortgeschrittene",
                StationEvent.EventType.RECURRING,
                4,
                now,
                now.plusSeconds(5400),
                null,
                true,
                RegistrationDeadline.fixed(now.plusSeconds(86400)),
                true,
                catTraining.id(),
                null,
                null,
                null);
        eventRepo.create(
                sourceStationId,
                "Sommerfest",
                "Jährliches Sommerfest",
                StationEvent.EventType.ONE_TIME,
                null,
                now.plusSeconds(2592000),
                now.plusSeconds(2592000 + 14400),
                null,
                true,
                RegistrationDeadline.fixed(now.plusSeconds(2505600)),
                false,
                catSonder.id(),
                null,
                null,
                null);

        var invHelme = inventoryRepo.create(sourceStationId, "Helme", InventoryType.INTERNAL, true);
        inventoryRepo.createSize(invHelme.id(), "S", 0, "");
        inventoryRepo.createSize(invHelme.id(), "M", 1, "");
        inventoryRepo.createSize(invHelme.id(), "L", 2, "");
        inventoryRepo.createItem(invHelme.id(), "H-001", "Helm 1", null, null);
        inventoryRepo.createItem(invHelme.id(), "H-002", "Helm 2", null, null);
        inventoryRepo.createItem(invHelme.id(), "H-003", "Helm 3", null, null);

        var invStiefel = inventoryRepo.create(sourceStationId, "Stiefel", InventoryType.INTERNAL, true);
        inventoryRepo.createSize(invStiefel.id(), "38", 0, "");
        inventoryRepo.createSize(invStiefel.id(), "42", 1, "");
        inventoryRepo.createItem(invStiefel.id(), "S-001", "Stiefel 1", null, null);
        inventoryRepo.createItem(invStiefel.id(), "S-002", "Stiefel 2", null, null);

        var form = formRepo.create(
                sourceStationId,
                "Zufriedenheitsumfrage",
                "Wie zufrieden bist du?",
                false,
                true,
                false,
                null,
                null,
                manager.id(),
                FormPurpose.INTERNAL);
        formRepo.createQuestion(
                form.id(),
                0,
                FormQuestionType.RATING,
                "Gesamtzufriedenheit",
                "Bewerte von 1-5",
                true,
                false,
                new FormQuestionConfig.Rating(5, FormQuestionConfig.Rating.RatingIcon.STAR));
        formRepo.createQuestion(
                form.id(),
                1,
                FormQuestionType.TEXT,
                "Verbesserungsvorschläge",
                "Was können wir besser machen?",
                false,
                false,
                new FormQuestionConfig.Text(false));
        formRepo.createQuestion(
                form.id(),
                2,
                FormQuestionType.CHOICE,
                "Lieblingsübung",
                "",
                false,
                false,
                FormQuestionConfig.parse(FormQuestionType.CHOICE, """
                        {"options":[{"key":"o0","label":"Löschangriff"},{"key":"o1","label":"Knoten"},\
                        {"key":"o2","label":"Erste Hilfe"},{"key":"o3","label":"Sport"}]}"""));
    }

    @Test
    @Order(10)
    void exportContainsAllSections() {
        exportedData = exportAllTables(sourceStationId);

        assertNotNull(exportedData.get("station"));
        assertNotNull(exportedData.get("station_member"));
        assertNotNull(exportedData.get("member_group"));
        assertNotNull(exportedData.get("member_group_entry"));
        assertNotNull(exportedData.get("user_tag"));
        assertNotNull(exportedData.get("user_tag_entry"));
        assertNotNull(exportedData.get("member_manager"));
        assertNotNull(exportedData.get("profile_field"));
        assertNotNull(exportedData.get("profile_field_value"));
        assertNotNull(exportedData.get("event_category"));
        assertNotNull(exportedData.get("station_event"));
        assertNotNull(exportedData.get("attendance_template"));
        assertNotNull(exportedData.get("attendance_template_field"));
        assertNotNull(exportedData.get("inventory"));
        assertNotNull(exportedData.get("inventory_size"));
        assertNotNull(exportedData.get("inventory_item"));
        assertNotNull(exportedData.get("form"));
        assertNotNull(exportedData.get("form_question"));
        assertNotNull(exportedData.get("station_disabled_module"));
        assertNotNull(exportedData.get("account"), "accounts are reached through the station members");
    }

    @SuppressWarnings("unchecked")
    @Test
    @Order(11)
    void exportHasCorrectCounts() {
        assertEquals(5, ((List<?>) exportedData.get("station_member")).size());
        assertEquals(2, ((List<?>) exportedData.get("member_group")).size());
        assertEquals(3, ((List<?>) exportedData.get("member_group_entry")).size());
        assertEquals(2, ((List<?>) exportedData.get("user_tag")).size());
        assertEquals(3, ((List<?>) exportedData.get("user_tag_entry")).size());
        assertEquals(1, ((List<?>) exportedData.get("member_manager")).size());
        assertEquals(3, ((List<?>) exportedData.get("profile_field")).size());
        assertEquals(4, ((List<?>) exportedData.get("profile_field_value")).size());
        assertEquals(2, ((List<?>) exportedData.get("event_category")).size());
        assertEquals(3, ((List<?>) exportedData.get("station_event")).size());
        assertEquals(2, ((List<?>) exportedData.get("attendance_template")).size());
        assertEquals(3, ((List<?>) exportedData.get("attendance_template_field")).size());
        assertEquals(2, ((List<?>) exportedData.get("inventory")).size());
        assertEquals(5, ((List<?>) exportedData.get("inventory_size")).size());
        assertEquals(5, ((List<?>) exportedData.get("inventory_item")).size());
        assertEquals(1, ((List<?>) exportedData.get("form")).size());
        assertEquals(3, ((List<?>) exportedData.get("form_question")).size());
        assertTrue(
                ((List<?>) exportedData.get("station_disabled_module")).contains("LOST_AND_FOUND"),
                "disabled modules are a flat list of names");
        assertEquals(5, ((List<?>) exportedData.get("account")).size(), "each of the five members brings its account");
    }

    @SuppressWarnings("unchecked")
    @Test
    @Order(12)
    void exportMembersIncludeAccountData() {
        var members = (List<Map<String, Object>>) exportedData.get("station_member");
        var manager = members.stream()
                .filter(m -> "manager@jf-musterstadt.de".equals(m.get("account_email")))
                .findFirst();
        assertTrue(manager.isPresent());
        assertNotNull(
                manager.get().get("account_uid"),
                "the importer matches by the stable account UID, since matching people by name is never unique");
        assertEquals("MANAGER", manager.get().get("user_type"));
    }

    @Test
    @Order(15)
    void paginationWorks() {
        var page1 = exportService.exportTable(sourceStationId, "station_member", 0, 2);
        assertEquals(2, ((List<?>) page1.get("station_member")).size());

        var page2 = exportService.exportTable(sourceStationId, "station_member", 2, 2);
        assertEquals(2, ((List<?>) page2.get("station_member")).size());

        var page3 = exportService.exportTable(sourceStationId, "station_member", 4, 2);
        assertEquals(1, ((List<?>) page3.get("station_member")).size());

        var page4 = exportService.exportTable(sourceStationId, "station_member", 5, 2);
        assertTrue(((List<?>) page4.get("station_member")).isEmpty());
    }

    /**
     * Removes the source data after taking the bundle, so in the container database that source and
     * target share the import is the sole creator.
     */
    @Test
    @Order(20)
    void importCreatesNewStationWithAllData() {
        var bundle = new HashMap<>(exportedData);
        stationRepo.delete(sourceStationId);
        for (String email : List.of(
                "manager@jf-musterstadt.de",
                "trainer@jf-musterstadt.de",
                "eltern@jf-musterstadt.de",
                "kind@jf-musterstadt.de",
                "ehemalig@jf-musterstadt.de")) {
            accountRepo.findByEmail(email).ifPresent(a -> accountRepo.delete(a.id()));
        }

        var result = importService.importStation(bundle);

        assertTrue(result.stationId() > 0);
        assertNotEquals(sourceStationId, result.stationId());
        assertEquals("Jugendfeuerwehr Musterstadt", result.stationName());

        var imported = stationRepo.findById(result.stationId()).orElseThrow();
        assertEquals("Europe/Berlin", imported.timezone());
        assertEquals("de-DE", imported.locale());

        var importedMembers = stationMemberRepo.findByStation(result.stationId());
        assertEquals(5, importedMembers.size());

        var importedGroups = memberGroupRepo.findByStation(result.stationId());
        assertEquals(2, importedGroups.size());
        var groupNames = importedGroups.stream().map(MemberGroup::name).sorted().toList();
        assertEquals(List.of("Anfänger", "Fortgeschrittene"), groupNames);
        var importedSets = new MemberGroupSetRepository().findByStation(result.stationId());
        assertEquals(
                List.of("Stufen"),
                importedSets.stream().map(MemberGroupSet::name).toList());
        int importedSetId = importedSets.getFirst().id();
        assertTrue(importedGroups.stream()
                .allMatch(group -> Integer.valueOf(importedSetId).equals(group.groupSetId())));
        assertEquals(
                List.of(StationUserType.TEAM, StationUserType.MANAGER),
                importedGroups.stream()
                        .filter(group -> group.name().equals("Fortgeschrittene"))
                        .findFirst()
                        .orElseThrow()
                        .userTypes());
        var importedMemberIdList =
                importedMembers.stream().map(StationMember::id).toList();
        assertEquals(
                3,
                memberGroupRepo
                        .findGroupInSet(importedSetId, importedMemberIdList)
                        .size());

        var importedTags = userTagRepo.findByStation(result.stationId());
        assertEquals(2, importedTags.size());

        var importedFields = profileFieldRepo.findByStation(result.stationId());
        assertEquals(3, importedFields.size());
        var fieldNames =
                importedFields.stream().map(ProfileField::name).sorted().toList();
        assertEquals(List.of("Geburtstag", "Notizen", "Telefon"), fieldNames);

        var importedEvents = eventRepo.findByStation(result.stationId());
        assertEquals(3, importedEvents.size());

        var importedInventories = inventoryRepo.findByStation(result.stationId());
        assertEquals(2, importedInventories.size());

        assertTrue(stationRepo.findDisabledModules(result.stationId()).contains(StationModule.LOST_AND_FOUND));

        assertNotNull(imported.ownerMemberId(), "Station owner should be set after import");
        assertNotNull(
                new StationOverviewRepository()
                        .find(result.stationId())
                        .orElseThrow()
                        .waitingSince(),
                "a moved station that still waits for its manager waits from its arrival");

        var importedMemberIds = importedMembers.stream().map(StationMember::id).toList();
        assertTrue(importedMemberIds.stream().noneMatch(id -> id == sourceManagerId), "member ids are remapped");
        assertTrue(importedMemberIds.stream().noneMatch(id -> id == sourceTrainerId));
        assertTrue(importedMemberIds.stream().noneMatch(id -> id == sourceChildId));

        stationRepo.delete(result.stationId());
    }

    /**
     * A minimal bundle whose account carries the same email but a different name and hash. The import
     * changes nothing on the existing account and does not attach it: the member arrives without an
     * account, and the owner is asked to link it.
     */
    @Test
    @Order(30)
    void anAccountFoundByEmailIsAskedForAndLeftAsItWas() {
        String email = "linked-import@example.com";
        var existingAccount = accountRepo.create(email, "Existing", "User", true);
        accountRepo.createCredential(existingAccount.id(), "$bcrypt$target-original");

        Map<String, Object> bundle = new LinkedHashMap<>();
        bundle.put("station", Map.of("name", "Link-Test Station"));
        bundle.put(
                "account",
                List.of(Map.of(
                        "email", email,
                        "first_name", "Attacker",
                        "last_name", "Override")));
        bundle.put(
                "account_credential",
                List.of(Map.of("account_email", email, "password_hash", "$bcrypt$source-override")));
        bundle.put(
                "station_member",
                List.of(Map.of(
                        "id",
                        9999,
                        "display_name",
                        "Linked Member",
                        "former",
                        false,
                        "user_type",
                        "MEMBER",
                        "account_email",
                        email)));

        var result = importService.importStation(bundle);

        var account = accountRepo.findById(existingAccount.id()).orElseThrow();
        assertEquals("Existing", account.firstName(), "account name must not be overwritten");
        assertEquals("User", account.lastName(), "account last name must not be overwritten");
        var cred = accountRepo.findCredential(existingAccount.id()).orElseThrow();
        assertEquals("$bcrypt$target-original", cred.passwordHash(), "existing credential must be preserved");
        assertFalse(
                accountRepo.isUnconfirmed(existingAccount.id()), "an account found here was not made by the import");
        assertEquals(
                List.of(),
                stationMemberRepo.findAllByAccountId(existingAccount.id()),
                "the account is attached nowhere");

        var arrived = stationMemberRepo.findByStation(result.stationId());
        assertEquals(1, arrived.size());
        assertNull(arrived.getFirst().accountId(), "the member waits without the account");
        var request = new AccountLinkRepository()
                .findUnansweredForMember(arrived.getFirst().id())
                .orElseThrow();
        assertEquals(existingAccount.id(), request.accountId());
        assertEquals(LinkOrigin.IMPORT, request.origin());
        assertNull(request.createdBy());

        stationRepo.delete(result.stationId());
        accountRepo.delete(existingAccount.id());
    }

    /** Seeds a fresh source station, since the earlier round trip deleted the first one. */
    @Test
    @Order(35)
    void importIntoExistingStationAddsData() {
        var targetStation = stationRepo.create("Target Station");
        var targetAccount = accountRepo.create("target-owner@example.com", "Owner", "User", true);
        stationMemberRepo.create(targetStation.id(), targetAccount.id());
        assertEquals(1, stationMemberRepo.findByStation(targetStation.id()).size());

        var freshSourceStation = stationRepo.create("Source Station 2");
        var newAccount = accountRepo.create("merge-source@example.com", "Merge", "Source", true);
        stationMemberRepo.create(freshSourceStation.id(), newAccount.id());
        memberGroupRepo.create(freshSourceStation.id(), "Imported Group A");
        memberGroupRepo.create(freshSourceStation.id(), "Imported Group B");

        var bundle = new ArrayList<>(exportService.getTableOrder())
                .stream()
                        .map(t -> Map.entry(t, exportService.exportTable(freshSourceStation.id(), t, 0, 10_000)))
                        .collect(Collectors.toMap(
                                Map.Entry::getKey, e -> e.getValue().get(e.getKey())));

        stationRepo.delete(freshSourceStation.id());
        accountRepo.findByEmail("merge-source@example.com").ifPresent(a -> accountRepo.delete(a.id()));

        importService.importStationInto(targetStation.id(), bundle);

        var allMembers = stationMemberRepo.findByStation(targetStation.id());
        assertEquals(2, allMembers.size());
        var groupNames = memberGroupRepo.findByStation(targetStation.id()).stream()
                .map(MemberGroup::name)
                .sorted()
                .toList();
        assertEquals(List.of("Imported Group A", "Imported Group B"), groupNames);

        stationRepo.delete(targetStation.id());
        accountRepo.delete(targetAccount.id());
        accountRepo.findByEmail("merge-source@example.com").ifPresent(a -> accountRepo.delete(a.id()));
    }

    /**
     * A bundle comes from whoever runs the source. A member that names an account here by its name only
     * arrives without one, and a password it carries never reaches an account that was here before, even
     * one without a password of its own.
     */
    @Test
    @Order(36)
    void aBundleNeverAttachesOrOpensAStrangersAccount() {
        var stranger = accountRepo.create("stranger-import@example.com", "Stella", "Fremd", true);

        Map<String, Object> bundle = new LinkedHashMap<>();
        bundle.put("station", Map.of("name", "Name-Lookup Station"));
        bundle.put(
                "account",
                List.of(Map.of("email", "stranger-import@example.com", "first_name", "Stella", "last_name", "Fremd")));
        bundle.put(
                "account_credential",
                List.of(Map.of("account_email", "stranger-import@example.com", "password_hash", "$bcrypt$known")));
        bundle.put(
                "station_member",
                List.of(Map.of(
                        "id", 7777,
                        "display_name", "By Name",
                        "former", false,
                        "user_type", "MEMBER",
                        "account_first_name", "Stella",
                        "account_last_name", "Fremd")));

        var result = importService.importStation(bundle);

        assertTrue(
                accountRepo.findCredential(stranger.id()).isEmpty(), "no password arrives for an account found here");
        var arrived = stationMemberRepo.findByStation(result.stationId());
        assertEquals(1, arrived.size());
        assertNull(
                arrived.getFirst().accountId(), "a name identifies nobody, so the member arrives without an account");

        stationRepo.delete(result.stationId());
        accountRepo.delete(stranger.id());
    }

    /** A password arrives for an account the import made, as a member moving with the station needs it. */
    @Test
    @Order(37)
    void aPasswordArrivesForAnAccountTheImportMade() {
        Map<String, Object> bundle = new LinkedHashMap<>();
        bundle.put("station", Map.of("name", "Password Station"));
        bundle.put(
                "account",
                List.of(Map.of("email", "moving-password@example.com", "first_name", "Moritz", "last_name", "Umzug")));
        bundle.put(
                "account_credential",
                List.of(Map.of("account_email", "moving-password@example.com", "password_hash", "$bcrypt$moved")));

        var result = importService.importStation(bundle);

        var moved = accountRepo.findByEmail("moving-password@example.com").orElseThrow();
        assertEquals(
                "$bcrypt$moved",
                accountRepo.findCredential(moved.id()).orElseThrow().passwordHash());

        stationRepo.delete(result.stationId());
        accountRepo.delete(moved.id());
    }

    /**
     * Lending requests and their messages name stations by uid, and the stations named see them. Only a
     * request the imported station is a party to, with a partner of it or a station elsewhere, arrives,
     * and only a message one of its two stations sent.
     */
    @Test
    @Order(38)
    void lendingRowsArriveOnlyWhereTheImportedStationIsAParty() {
        var partner = stationRepo.create("Lending Partner Here");
        var stranger = stationRepo.create("Lending Stranger Here");
        var other = stationRepo.create("Lending Other Here");
        var sourceUid = UUID.randomUUID();
        var elsewhere = UUID.randomUUID();
        var federation = new FederationRepository();
        var partnership = federation.createPartner(partner.id(), sourceUid, null, null, null);
        federation.activatePartner(partnership.id(), "key");

        Map<String, Object> bundle = new LinkedHashMap<>();
        bundle.put("station", Map.of("name", "Lending Import", "uid", sourceUid.toString()));
        bundle.put(
                "federation_lending_request",
                List.of(
                        lendingRequest(1, sourceUid, partner.uid(), "mit Partner"),
                        lendingRequest(2, elsewhere, sourceUid, "von anderswo"),
                        lendingRequest(3, sourceUid, stranger.uid(), "mit Fremden"),
                        lendingRequest(4, other.uid(), stranger.uid(), "zwischen Fremden")));
        bundle.put(
                "federation_lending_message",
                List.of(
                        lendingMessage(10, 1, sourceUid, "von uns"),
                        lendingMessage(11, 1, partner.uid(), "vom Partner"),
                        lendingMessage(12, 1, stranger.uid(), "untergeschoben"),
                        lendingMessage(13, 4, other.uid(), "fremdes Gespraech")));

        var result = importService.importStation(bundle);

        var lending = new LendingRepository();
        assertTrue(lending.findRequestsByStation(stranger.uid()).isEmpty(), "nothing reaches the stranger");
        assertTrue(lending.findRequestsByStation(other.uid()).isEmpty());
        var arrived = lending.findRequestsByStation(sourceUid);
        assertEquals(
                Set.of("mit Partner", "von anderswo"),
                arrived.stream().map(LendingRequest::occasion).collect(Collectors.toSet()));
        var withPartner = arrived.stream()
                .filter(request -> "mit Partner".equals(request.occasion()))
                .findFirst()
                .orElseThrow();
        assertEquals(
                Set.of("von uns", "vom Partner"),
                lending.findMessagesByRequest(withPartner.id()).stream()
                        .map(LendingMessage::message)
                        .collect(Collectors.toSet()));

        stationRepo.delete(result.stationId());
        arrived.forEach(request -> lending.deleteRequest(request.uid()));
        for (var station : List.of(partner, stranger, other)) stationRepo.delete(station.id());
    }

    private static Map<String, Object> lendingRequest(int id, UUID requesting, UUID owning, String occasion) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("id", id);
        row.put("uid", UUID.randomUUID().toString());
        row.put("status", "REQUESTED");
        row.put("requested_date_from", "2026-11-01");
        row.put("created_at", Instant.now().toEpochMilli());
        row.put("updated_at", Instant.now().toEpochMilli());
        row.put("requesting_station_uid", requesting.toString());
        row.put("owning_station_uid", owning.toString());
        row.put("occasion", occasion);
        return row;
    }

    private static Map<String, Object> lendingMessage(int id, int requestId, UUID sender, String text) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("id", id);
        row.put("request_id", requestId);
        row.put("message", text);
        row.put("is_system", false);
        row.put("created_at", Instant.now().toEpochMilli());
        row.put("sender_station_uid", sender.toString());
        return row;
    }

    @Test
    @Order(40)
    void importEmptyStationWorks() {
        var emptyStation = stationRepo.create("Empty Source");
        var data = exportAllTables(emptyStation.id());
        stationRepo.delete(emptyStation.id());

        var result = importService.importStation(data);
        assertTrue(result.stationId() > 0);
        assertEquals("Empty Source", result.stationName());
        assertTrue(stationMemberRepo.findByStation(result.stationId()).isEmpty());
        assertNull(
                new StationOverviewRepository()
                        .find(result.stationId())
                        .orElseThrow()
                        .waitingSince(),
                "a station without a manager waits for nobody");

        stationRepo.delete(result.stationId());
    }

    /**
     * A station the import creates takes the uid its source gave it, nobody here carrying it, so its
     * partners find it under the identity they know.
     */
    @Test
    @Order(41)
    void aNewStationTakesTheUidOfItsSource() {
        UUID sourceUid = UUID.randomUUID();

        var result = importService.importStation(stationBundle("Arriving With Its Uid", sourceUid));

        assertEquals(sourceUid, stationRepo.requireUid(result.stationId()));
        stationRepo.delete(result.stationId());
    }

    /**
     * A station merged into keeps its own uid, under which its files are kept and its partners know
     * it, even where nobody here carries the uid the bundle names.
     */
    @Test
    @Order(42)
    void aStationImportedIntoKeepsItsOwnUid() {
        var target = stationRepo.create("Keeps Its Uid");
        UUID claimed = UUID.randomUUID();

        importService.importStationInto(target.id(), stationBundle("Claims Another Uid", claimed));

        assertEquals(
                target.uid(), stationRepo.findById(target.id()).orElseThrow().uid());
        assertTrue(stationRepo.findByUid(claimed).isEmpty(), "no station here took the uid the bundle named");
        stationRepo.delete(target.id());
    }

    /**
     * A station coming back to the installation it once moved away from finds the copy it left here
     * still holding its uid. The import is refused rather than giving it a fresh uid none of its
     * partners knows, and no station is made.
     */
    @Test
    @Order(43)
    void aStationComingBackWhileItsCopyIsHereIsRefused() {
        var leftBehind = stationRepo.create("Moved Away Once");
        stationRepo.markMovedAway(leftBehind.id(), "https://elsewhere.example");

        var refusal = assertThrows(
                RefusalResponse.class,
                () -> importService.importStation(stationBundle("Coming Back", leftBehind.uid())));

        assertEquals(StationRefusal.STATION_IMPORT_MOVED_AWAY_COPY_HERE, refusal.refusal());
        assertTrue(stationRepo.findAll().stream().noneMatch(station -> "Coming Back".equals(station.name())));
        stationRepo.delete(leftBehind.id());
    }

    private static Map<String, Object> stationBundle(String name, UUID uid) {
        var station = new HashMap<String, Object>();
        station.put("name", name);
        station.put("uid", uid.toString());
        return Map.of("station", station);
    }
}
