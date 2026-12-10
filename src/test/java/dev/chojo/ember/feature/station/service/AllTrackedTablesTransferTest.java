/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.station.service;

import dev.chojo.ember.conf.file.elements.Api;
import dev.chojo.ember.event.DomainEventBus;
import dev.chojo.ember.feature.accountlink.service.TestAccountLinks;
import dev.chojo.ember.feature.attendance.entity.AttendanceFieldConfig;
import dev.chojo.ember.feature.events.entity.AppointmentOwner;
import dev.chojo.ember.feature.events.entity.EventFieldDefault;
import dev.chojo.ember.feature.events.entity.EventTemplateSettings;
import dev.chojo.ember.feature.events.entity.RegistrationDeadline;
import dev.chojo.ember.feature.events.repository.EventAttachmentRepository;
import dev.chojo.ember.feature.events.repository.EventFederationRepository;
import dev.chojo.ember.feature.events.repository.EventTemplateRepository;
import dev.chojo.ember.feature.federation.entity.ShareScope;
import dev.chojo.ember.feature.federation.repository.FederationRepository;
import dev.chojo.ember.feature.federation.repository.LendingRepository;
import dev.chojo.ember.feature.federation.service.LendingUidClashes;
import dev.chojo.ember.feature.federationgroup.transport.GroupsOnTheMove;
import dev.chojo.ember.feature.inventory.entity.InventoryType;
import dev.chojo.ember.feature.question.FieldType;
import dev.chojo.ember.feature.station.entity.StationModule;
import dev.chojo.ember.feature.station.transfer.AccountCredentialTableImporter;
import dev.chojo.ember.feature.station.transfer.AccountTableImporter;
import dev.chojo.ember.feature.station.transfer.ActiveImports;
import dev.chojo.ember.feature.station.transfer.DisabledModuleTableImporter;
import dev.chojo.ember.feature.station.transfer.StationTableImporter;
import dev.chojo.ember.feature.station.transfer.TransferPace;
import dev.chojo.ember.lifecycle.TaskScheduler;
import dev.chojo.ember.repository.RepositoryTestBase;
import dev.chojo.ember.tracking.DataTrackingLoader;
import dev.chojo.ember.tracking.OutputShape;
import dev.chojo.ember.tracking.TableEntry;
import dev.chojo.ember.tracking.TrackingStatus;
import dev.chojo.ember.util.TestRemoteUrlValidator;
import dev.chojo.ember.util.TestStationKeys;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;
import static org.mockito.Mockito.mock;

/**
 * Exhaustively exercises the generic transfer engine on every TRACKED table:
 * <ul>
 *   <li>{@code allTrackedTablesAreExportable} - calls {@code exportTable} for every TRACKED table
 *       in the tracking JSON and asserts no SQL/binding error is thrown. Verifies the engine's
 *       SQL is syntactically valid for every table, even on an empty station.</li>
 *   <li>{@code paginationIsConsistent} - seeds 7 rows into a multi-row table, walks pages of size
 *       3, and confirms the concatenated pages equal the single-call export with no duplicates
 *       or gaps.</li>
 *   <li>{@code roundTripAllTablesImportSucceeds} - seeds data across many domains, exports, deletes
 *       source-side artefacts, imports, and asserts every table that had source rows now has the
 *       same count on the target.</li>
 * </ul>
 */
@Tag("database")
class AllTrackedTablesTransferTest extends RepositoryTestBase {

    private static StationExportService exportService;
    private static StationImportService importService;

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
    }

    @Test
    void allTrackedTablesAreExportable() throws IOException {
        var tracking = DataTrackingLoader.loadFromClasspath();
        var station = stationRepo.create("Exportability Probe");
        int stationId = station.id();

        List<String> failures = new ArrayList<>();
        for (var entry : tracking.tables().entrySet()) {
            String tableName = entry.getKey();
            TableEntry table = entry.getValue();
            if (table.stationTransfer() == null || table.stationTransfer().status() != TrackingStatus.TRACKED) continue;
            try {
                var page = exportService.exportTable(stationId, tableName, 0, 100);
                assertEquals(
                        tableName, page.get("table"), "the envelope carries the wire key even for an empty single row");
            } catch (RuntimeException e) {
                failures.add(tableName + ": " + e.getMessage());
            }
        }

        if (!failures.isEmpty()) {
            fail("Engine could not export the following TRACKED tables:\n  " + String.join("\n  ", failures));
        }
        stationRepo.delete(stationId);
    }

    @Test
    void paginationIsConsistent() {
        var station = stationRepo.create("Pagination Probe");
        int stationId = station.id();
        for (int i = 0; i < 7; i++) {
            memberGroupRepo.create(stationId, "G" + i);
        }

        var single = (List<?>)
                exportService.exportTable(stationId, "member_group", 0, 1000).get("member_group");
        assertEquals(7, single.size());

        var p1 = (List<?>)
                exportService.exportTable(stationId, "member_group", 0, 3).get("member_group");
        var p2 = (List<?>)
                exportService.exportTable(stationId, "member_group", 3, 3).get("member_group");
        var p3 = (List<?>)
                exportService.exportTable(stationId, "member_group", 6, 3).get("member_group");
        var p4 = (List<?>)
                exportService.exportTable(stationId, "member_group", 9, 3).get("member_group");

        assertEquals(3, p1.size());
        assertEquals(3, p2.size());
        assertEquals(1, p3.size());
        assertEquals(0, p4.size(), "page past the end must be empty");

        var paged = new ArrayList<>();
        paged.addAll(p1);
        paged.addAll(p2);
        paged.addAll(p3);
        assertEquals(single.size(), paged.size(), "pages must cover the same rows as a single-call export");
        assertEquals(single, paged, "pages joined in order must equal the single-call export");

        stationRepo.delete(stationId);
    }

    /**
     * The source station and its accounts are deleted before the import, so in the shared container
     * database the import is the sole creator of what the target holds.
     */
    @Test
    void roundTripAllTablesImportSucceeds() throws IOException {
        var tracking = DataTrackingLoader.loadFromClasspath();

        var source = stationRepo.create("Round-trip Probe");
        int sourceStationId = source.id();
        stationRepo.updateLocale(sourceStationId, "de-DE");
        stationRepo.updateTimezone(sourceStationId, "Europe/Berlin");
        stationRepo.setDisabledModules(sourceStationId, Set.of(StationModule.LOST_AND_FOUND));

        var accA = accountRepo.create("rta@example.com", "Anna", "A", true);
        var accB = accountRepo.create("rtb@example.com", "Bob", "B", true);
        accountRepo.createCredential(accB.id(), "$bcrypt$src-hash");
        var memberA = stationMemberRepo.create(sourceStationId, accA.id());
        var memberB = stationMemberRepo.create(sourceStationId, accB.id());

        var groupA = memberGroupRepo.create(sourceStationId, "Group A");
        var groupB = memberGroupRepo.create(sourceStationId, "Group B");
        memberGroupRepo.addMember(groupA.id(), memberA.id());
        memberGroupRepo.addMember(groupB.id(), memberB.id());

        userTagRepo.create(sourceStationId, "Tag1");
        userTagRepo.create(sourceStationId, "Tag2");

        eventCategoryRepo.create(sourceStationId, "Cat", 0, null);
        inventoryRepo.create(sourceStationId, "Inv", InventoryType.INTERNAL, false);
        seedEventTemplateCarrying(sourceStationId);

        Map<String, Integer> sourceCounts = new LinkedHashMap<>();
        for (String table : exportService.getTableOrder()) {
            sourceCounts.put(
                    table,
                    sizeOf(exportService
                            .exportTable(sourceStationId, table, 0, 10_000)
                            .get(table)));
        }

        Map<String, Object> bundle = new LinkedHashMap<>();
        for (String table : exportService.getTableOrder()) {
            Object payload =
                    exportService.exportTable(sourceStationId, table, 0, 10_000).get(table);
            if (payload != null) bundle.put(table, payload);
        }

        stationRepo.delete(sourceStationId);
        for (String email : List.of("rta@example.com", "rtb@example.com")) {
            accountRepo.findByEmail(email).ifPresent(a -> accountRepo.delete(a.id()));
        }

        var result = importService.importStation(bundle);
        int targetStationId = result.stationId();

        List<String> mismatches = new ArrayList<>();
        for (var e : sourceCounts.entrySet()) {
            String table = e.getKey();
            int expected = e.getValue();
            if (expected == 0) continue;
            int actual = sizeOf(
                    exportService.exportTable(targetStationId, table, 0, 10_000).get(table));
            if (actual != expected) {
                mismatches.add("  %s: expected %d, got %d".formatted(table, expected, actual));
            }
        }

        long touchedTables = sourceCounts.values().stream().filter(v -> v > 0).count();
        assertTrue(touchedTables >= 5, "expected several seeded tables, got " + touchedTables);

        assertNotNull(accountRepo.findByEmail("rta@example.com").orElse(null));
        assertNotNull(accountRepo.findByEmail("rtb@example.com").orElse(null));
        var importedB = accountRepo.findByEmail("rtb@example.com").orElseThrow();
        var credB = accountRepo.findCredential(importedB.id()).orElseThrow();
        assertTrue(credB.forcePasswordChange(), "imported credential must require a password reset");

        if (!mismatches.isEmpty()) {
            fail("Round-trip row counts diverged for:\n" + String.join("\n", mismatches));
        }

        Object stationPayload =
                exportService.exportTable(targetStationId, "station", 0, 1).get("station");
        assertInstanceOf(Map.class, stationPayload, "station wire entry must be SINGLE-shape (Map)");
        var disabled = (List<?>) exportService
                .exportTable(targetStationId, "station_disabled_module", 0, 10)
                .get("station_disabled_module");
        assertTrue(disabled.contains("LOST_AND_FOUND"), "the flat-shape disabled modules must round-trip");

        stationRepo.delete(targetStationId);
        for (String email : List.of("rta@example.com", "rtb@example.com")) {
            accountRepo.findByEmail(email).ifPresent(a -> accountRepo.delete(a.id()));
        }

        long trackedRowTables = tracking.tables().values().stream()
                .filter(t -> t.stationTransfer() != null && t.stationTransfer().status() == TrackingStatus.TRACKED)
                .filter(t -> t.effectiveShape() == OutputShape.ROWS)
                .count();
        assertTrue(trackedRowTables > 50, "expected many TRACKED ROWS-shape tables, got " + trackedRowTables);
    }

    private static int sizeOf(Object payload) {
        return switch (payload) {
            case null -> 0;
            case List<?> l -> l.size();
            default -> 1;
        };
    }

    /**
     * An event template with what it carries for the events made from it: a share naming a partner,
     * an attached file and a starting value for a field of its sheet. Each of these points at
     * another row of the station by id, so each is a case of the importer finding the new id.
     */
    private static void seedEventTemplateCarrying(int stationId) {
        var partner = new FederationRepository().createPartner(stationId, UUID.randomUUID(), null, null, null);
        var sheet = attendanceRepo.createTemplate(stationId, "Bogen");
        attendanceRepo.createTemplateField(sheet.id(), "Leitung", FieldType.TEXT, AttendanceFieldConfig.parse("{}"), 0);
        int fieldId = attendanceRepo.findTemplateFields(sheet.id()).getFirst().id();
        var templates = new EventTemplateRepository();
        int templateId = templates.create(stationId, "Vorlage").id();
        templates.update(
                templateId,
                new EventTemplateSettings(
                        "Vorlage",
                        null,
                        null,
                        null,
                        null,
                        null,
                        RegistrationDeadline.none(),
                        null,
                        null,
                        sheet.id(),
                        null,
                        null,
                        null,
                        null));
        var shares = new EventFederationRepository();
        var share = shares.setShare(AppointmentOwner.TEMPLATE, templateId, ShareScope.SPECIFIC);
        shares.setShareTargets(AppointmentOwner.TEMPLATE, share.id(), List.of(partner.id()));
        int fileId = mediaFileRepo
                .create(null, stationId, UUID.randomUUID().toString(), "plan.pdf", "application/pdf", 10)
                .id();
        new EventAttachmentRepository().attach(AppointmentOwner.TEMPLATE, templateId, fileId, null, true);
        eventFieldDefaultRepo.replace(
                AppointmentOwner.TEMPLATE,
                templateId,
                List.of(new EventFieldDefault(templateId, fieldId, "VALUE", "Greta")));
    }
}
