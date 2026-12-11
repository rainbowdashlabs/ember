/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.station.service;

import dev.chojo.ember.conf.file.elements.Api;
import dev.chojo.ember.event.DomainEventBus;
import dev.chojo.ember.event.DomainEventHandler;
import dev.chojo.ember.event.events.StationAudienceChanged;
import dev.chojo.ember.feature.account.entity.Account;
import dev.chojo.ember.feature.accountlink.service.TestAccountLinks;
import dev.chojo.ember.feature.federation.entity.LendingMessage;
import dev.chojo.ember.feature.federation.entity.LendingStatus;
import dev.chojo.ember.feature.federation.repository.FederationRepository;
import dev.chojo.ember.feature.federation.repository.LendingRepository;
import dev.chojo.ember.feature.federation.service.LendingUidClashes;
import dev.chojo.ember.feature.federationgroup.transport.GroupsOnTheMove;
import dev.chojo.ember.feature.inventory.entity.InventoryType;
import dev.chojo.ember.feature.messages.repository.ConversationRepository;
import dev.chojo.ember.feature.messages.repository.MessageReportRepository;
import dev.chojo.ember.feature.messages.repository.MessageRepository;
import dev.chojo.ember.feature.messages.repository.ReactionRepository;
import dev.chojo.ember.feature.messages.repository.StationChatRepository;
import dev.chojo.ember.feature.messages.service.MessageFixtures;
import dev.chojo.ember.feature.restriction.RestrictionAudience;
import dev.chojo.ember.feature.restriction.RestrictionMode;
import dev.chojo.ember.feature.restriction.RestrictionType;
import dev.chojo.ember.feature.station.entity.StationModule;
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
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;

/**
 * Drives a full export → import round-trip through {@link StationExportService} and
 * {@link StationImportService} using the new metadata-driven engines. Covers:
 * <ul>
 *   <li>Station settings preserved across the trip (themes, public toggles).</li>
 *   <li>Account match-by-email: existing target accounts are linked, new ones are created with
 *       {@code force_password_change=TRUE}.</li>
 *   <li>Member groups + group memberships re-link via ID remap.</li>
 *   <li>Disabled-modules flat list round-trips correctly.</li>
 * </ul>
 */
@Tag("database")
class GenericTransferRoundtripTest extends RepositoryTestBase {

    private static StationExportService exportService;
    private static StationImportService importService;

    /** The audience events the imports announce, so a test sees the chats being looked at again. */
    private static final List<StationAudienceChanged> ANNOUNCED = new CopyOnWriteArrayList<>();

    private static final DomainEventHandler<StationAudienceChanged> AUDIENCE_EVENTS = new DomainEventHandler<>() {
        @Override
        public Class<StationAudienceChanged> eventType() {
            return StationAudienceChanged.class;
        }

        @Override
        public void handle(StationAudienceChanged event) {
            ANNOUNCED.add(event);
        }
    };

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
                new DomainEventBus(Set.of(AUDIENCE_EVENTS)));
    }

    /**
     * Deletes the source before the import to simulate a transfer between instances, where the source
     * rows never shadow the imported ones.
     */
    @Test
    void roundtripCreatesNewStationWithEquivalentData() {
        var sourceStation = stationRepo.create("Source Station");
        stationRepo.updateLocale(sourceStation.id(), "de-DE");
        stationRepo.updateTimezone(sourceStation.id(), "Europe/Berlin");
        stationRepo.setDisabledModules(sourceStation.id(), Set.of(StationModule.LOST_AND_FOUND));

        Account sourceAccount = accountRepo.create("roundtrip-new@example.com", "Anna", "Aalto", true);
        accountRepo.createCredential(sourceAccount.id(), "$bcrypt$source-hash");
        var sourceMember = stationMemberRepo.create(sourceStation.id(), sourceAccount.id());
        memberGroupRepo.create(sourceStation.id(), "Trainers");
        memberGroupRepo.create(sourceStation.id(), "Veterans");
        int sourceMemberId = sourceMember.id();

        Map<String, Object> bundle = collectBundle(sourceStation.id());

        stationRepo.delete(sourceStation.id());
        accountRepo.delete(sourceAccount.id());

        var result = importService.importStation(bundle);

        var targetStation = stationRepo.findById(result.stationId()).orElseThrow();
        assertEquals("Source Station", targetStation.name());
        assertEquals("de-DE", targetStation.locale());
        assertEquals("Europe/Berlin", targetStation.timezone());

        assertTrue(
                stationRepo.findDisabledModules(result.stationId()).contains(StationModule.LOST_AND_FOUND),
                "disabled modules round-trip in the flat shape");

        var targetAccount = accountRepo.findByEmail("roundtrip-new@example.com").orElseThrow();
        assertEquals("Anna", targetAccount.firstName());
        var cred = accountRepo.findCredential(targetAccount.id()).orElseThrow();
        assertEquals("$bcrypt$source-hash", cred.passwordHash());
        assertTrue(cred.forcePasswordChange(), "newly created accounts must reset password on first login");

        var targetMembers = stationMemberRepo.findByStation(result.stationId());
        assertFalse(targetMembers.isEmpty());
        assertTrue(
                targetMembers.stream().anyMatch(m -> m.accountId() == targetAccount.id()),
                "the member resolves to the target account by email");

        var targetGroups = memberGroupRepo.findByStation(result.stationId());
        assertEquals(2, targetGroups.size());
        assertTrue(targetGroups.stream().anyMatch(g -> "Trainers".equals(g.name())));

        var targetMemberWithSourceAccount = targetMembers.stream()
                .filter(m -> m.accountId() == targetAccount.id())
                .findFirst()
                .orElseThrow();
        assertNotEquals(sourceMemberId, targetMemberWithSourceAccount.id(), "the member id is remapped");
    }

    /** Builds the bundle by hand, since only the import path is under test here. */
    @Test
    void existingTargetAccountIsLinkedWithoutOverwriting() {
        String email = "roundtrip-existing@example.com";
        Account preExisting = accountRepo.create(email, "Bea", "Berger", true);
        accountRepo.createCredential(preExisting.id(), "$bcrypt$target-hash");

        Map<String, Object> bundle = new LinkedHashMap<>();
        bundle.put(
                "account",
                List.of(Map.of(
                        "email", email,
                        "first_name", "Source Bea",
                        "last_name", "Berger")));
        bundle.put(
                "account_credential", List.of(Map.of("account_email", email, "password_hash", "$bcrypt$source-only")));
        bundle.put("station", Map.of("name", "Existing-Wins Station"));

        importService.importStation(bundle);

        var cred = accountRepo.findCredential(preExisting.id()).orElseThrow();
        assertEquals("$bcrypt$target-hash", cred.passwordHash(), "existing target credential must not be replaced");
        assertFalse(cred.forcePasswordChange(), "existing target accounts keep their password-change flag");

        var targetAccount = accountRepo.findByEmail(email).orElseThrow();
        assertEquals("Bea", targetAccount.firstName(), "the existing account's name stays untouched");
    }

    /**
     * A station's modules arrive as they were: a source station keeps a FINANCE row while finance is off there, so a
     * bundle without one comes from a station using finance and leaves it on, and a bundle with one leaves it off.
     */
    @Test
    void financeArrivesAsTheSourceHadIt() {
        var on = stationRepo.create("Finance On Source");
        stationRepo.setDisabledModules(on.id(), Set.of(StationModule.QUIZ));
        var off = stationRepo.create("Finance Off Source");
        stationRepo.switchOffForNewStation(off.id());
        Map<String, Object> onBundle = collectBundle(on.id());
        Map<String, Object> offBundle = collectBundle(off.id());
        stationRepo.delete(on.id());
        stationRepo.delete(off.id());

        var keptOn = importService.importStation(onBundle);
        var keptOff = importService.importStation(offBundle);

        assertEquals(Set.of(StationModule.QUIZ), stationRepo.findDisabledModules(keptOn.stationId()));
        assertEquals(Set.of(StationModule.FINANCE), stationRepo.findDisabledModules(keptOff.stationId()));
        stationRepo.delete(keptOn.stationId());
        stationRepo.delete(keptOff.stationId());
    }

    /**
     * Shares its first name with an account already in the shared test database. The flattened foreign
     * key lookup matches by UID first; the name fallback once linked the wrong same-named account and lost
     * the row to the unique station and account constraint.
     */
    @Test
    void blankEmailApplicantTransfersWithMemberAndWaitlistEntry() {
        var sourceStation = stationRepo.create("Blank-Email Source");
        Account blankAccount = accountRepo.create(null, "Tim", "Bauer", true);
        var sourceMember = stationMemberRepo.create(sourceStation.id(), blankAccount.id());

        Map<String, Object> bundle = collectBundle(sourceStation.id());

        stationRepo.delete(sourceStation.id());
        accountRepo.delete(blankAccount.id());

        var result = importService.importStation(bundle);

        var targetMembers = stationMemberRepo.findByStation(result.stationId());
        assertEquals(1, targetMembers.size(), "blank-email source member must arrive on destination");
        var targetMember = targetMembers.getFirst();
        assertTrue(targetMember.accountId() > 0, "destination station_member must point at a destination account");
        var targetAccount =
                accountRepo.findById(targetMember.accountId()).orElseThrow(() -> new AssertionError("account missing"));
        assertNull(targetAccount.email(), "blank email round-trips as NULL, not empty string");
        assertEquals("Tim", targetAccount.firstName());
        assertEquals(
                blankAccount.uid(),
                targetAccount.uid(),
                "source UID preserved on the destination account so the FK-flattened lookup resolves it uniquely");
        assertNotEquals(
                sourceMember.id(),
                targetMember.id(),
                "destination member must have a remapped integer id (uid stays stable)");
        assertEquals(
                sourceMember.uid(),
                targetMember.uid(),
                "station_member uid must round-trip across transfer so author_member_uid columns on comments resolve");
    }

    @Test
    void multipleBlankEmailApplicantsTransferWithoutUniqueConstraintCollision() {
        var sourceStation = stationRepo.create("Multi-Blank Source");
        Account first = accountRepo.create(null, "Tim", "Bauer", true);
        Account second = accountRepo.create(null, "Anna", "Klein", true);
        stationMemberRepo.create(sourceStation.id(), first.id());
        stationMemberRepo.create(sourceStation.id(), second.id());

        Map<String, Object> bundle = collectBundle(sourceStation.id());

        stationRepo.delete(sourceStation.id());
        accountRepo.delete(first.id());
        accountRepo.delete(second.id());

        var result = importService.importStation(bundle);

        var targetMembers = stationMemberRepo.findByStation(result.stationId());
        assertEquals(
                2,
                targetMembers.size(),
                "both blank-email applicants must arrive - null emails do not collide on the partial unique index");
    }

    /**
     * A station that lent gear to a partner on another installation moves to that installation: its
     * copy of the request arrives where the partner keeps its own under the same uid, and the two
     * become the one request both stations of an installation share.
     */
    @Test
    void aRequestArrivingWhereItsPartnerKeepsItIsMergedIntoThatCopy() {
        var lending = new LendingRepository();
        var lender = stationRepo.create("Merge Lender");
        var partner = stationRepo.create("Merge Partner");
        var partnerMember = stationMemberRepo.create(
                partner.id(),
                accountRepo
                        .create("merge-partner@example.com", "Pia", "Partner", true)
                        .id());
        int radios = inventoryRepo
                .create(lender.id(), "Funk", InventoryType.INTERNAL, false)
                .id();
        var radio = inventoryRepo.createItem(radios, "HRT-M", "Handfunkgerät M", null, null);
        var request = lending.createRequest(
                UUID.randomUUID(),
                partner.uid(),
                lender.uid(),
                LocalDate.now(),
                LocalDate.now().plusDays(2),
                partnerMember.id(),
                null,
                null,
                "Übung");
        int line = lending.addRequestItem(request.id(), radios, radio.id(), null, 1, null)
                .id();
        lending.assignItem(line, radio.id());
        lending.updateRequestStatus(request.id(), LendingStatus.LENT);
        lending.createMessage(request.id(), lender.uid(), null, "Liegt bereit", false);
        itemCustodyService.lendToPartner(radio.id(), partner.id());
        borrowedGearService.handOver(radio, lender.id(), lender.uid(), partner.id(), line);
        var federation = new FederationRepository();
        federation.activatePartner(
                federation
                        .createPartner(partner.id(), lender.uid(), null, null, "https://lender.example")
                        .id(),
                "key");

        Map<String, Object> bundle = collectBundle(lender.id());
        stationRepo.markMovedAway(lender.id(), "https://partner.example");
        lending.leaveBehind(lender.uid());
        inventoryRepo.forgetMovedStation(lender.id());
        stationRepo.delete(lender.id());

        var result = importService.importStation(bundle);

        var merged = lending.findRequestByUid(request.uid()).orElseThrow();
        assertEquals(request.id(), merged.id(), "the partner's copy is the one that stays");
        assertEquals(partnerMember.id(), merged.createdBy());
        assertEquals(LendingStatus.LENT, merged.status());
        assertEquals(1, lending.findRequestsByStation(lender.uid()).size(), "no second request is left");
        var arrivedRadio = inventoryRepo.findItemsByStation(result.stationId()).stream()
                .filter(item -> "HRT-M".equals(item.internalId()))
                .findFirst()
                .orElseThrow();
        var mergedLine = lending.findItemsByRequest(merged.id()).getFirst();
        assertEquals(line, mergedLine.id());
        assertEquals(arrivedRadio.id(), mergedLine.itemId(), "the line names the gear that arrived");
        assertEquals(List.of(arrivedRadio.id()), lending.findAssignedItems(mergedLine.id()));
        assertEquals(partner.id(), arrivedRadio.custodyPartnerStationId());
        assertEquals(
                List.of("Liegt bereit"),
                lending.findMessagesByRequest(merged.id()).stream()
                        .map(LendingMessage::message)
                        .toList());
        var copy = inventoryRepo.findBorrowedItems(partner.id()).getFirst();
        assertEquals(result.stationId(), copy.ownerStationId(), "the partner's copy names its owner here again");
    }

    private static RestrictionAudience groupAudience(int groupId) {
        return new RestrictionAudience(List.of(), List.of(groupId), List.of(), List.of(), RestrictionMode.AND);
    }

    /**
     * A station chat moves with its station: its group found again by its new id, its messages
     * with their authors found again by address, its members, reactions and reports. A private
     * conversation between the same people stays behind.
     */
    @Test
    void stationChatsMoveWithTheirStationAndPrivateOnesStay() {
        var messaging = MessageFixtures.build();
        var sourceStation = stationRepo.create("Chat Source");
        Account anna = accountRepo.create("chat-anna-" + System.nanoTime() + "@example.com", "Anna", "Aalto", true);
        Account ben = accountRepo.create("chat-ben-" + System.nanoTime() + "@example.com", "Ben", "Berger", true);
        var annaMember = stationMemberRepo.create(sourceStation.id(), anna.id());
        var benMember = stationMemberRepo.create(sourceStation.id(), ben.id());
        var group = memberGroupRepo.create(sourceStation.id(), "Jugend");
        memberGroupRepo.addMember(group.id(), annaMember.id());
        memberGroupRepo.addMember(group.id(), benMember.id());
        var chat = messaging
                .stationChats()
                .open(sourceStation.id(), anna.id(), "Jugend", groupAudience(group.id()), false);
        int hello = messaging
                .messages()
                .send(anna.id(), chat.uid(), "Hallo", null)
                .message()
                .id();
        messaging.reactions().react(ben.id(), chat.uid(), hello, "👍");
        messaging.reports().report(ben.id(), chat.uid(), hello, "Zu laut");
        var direct = messaging.conversations().openDirect(anna.id(), ben.uid());
        messaging.messages().send(anna.id(), direct.uid(), "Privat", null);

        Map<String, Object> bundle = collectBundle(sourceStation.id());
        assertEquals(1, ((List<?>) bundle.get("conversation")).size(), "only the station chat is exported");
        assertTrue(
                ((List<?>) bundle.get("message"))
                        .stream().map(row -> ((Map<?, ?>) row).get("content")).noneMatch("Privat"::equals),
                "no message of a private conversation is exported");
        stationRepo.delete(sourceStation.id());
        new ConversationRepository().forgetAccount(anna.id());
        new ConversationRepository().forgetAccount(ben.id());
        accountRepo.delete(anna.id());
        accountRepo.delete(ben.id());

        var result = importService.importStation(bundle);

        assertTrue(ANNOUNCED.contains(StationAudienceChanged.at(result.stationId())), "the chats are looked at again");
        var chats = new StationChatRepository().ofStation(result.stationId());
        assertEquals(1, chats.size(), "only the station chat arrives");
        var arrived = chats.getFirst();
        var arrivedGroup = memberGroupRepo.findByStation(result.stationId()).stream()
                .filter(found -> found.name().equals("Jugend"))
                .findFirst()
                .orElseThrow();
        assertEquals(
                List.of(arrivedGroup.id()),
                restrictionService
                        .audienceOf(RestrictionType.STATION_CHAT, arrived.id())
                        .groupIds());
        var newAnna = accountRepo.findByEmail(anna.email()).orElseThrow();
        var newBen = accountRepo.findByEmail(ben.email()).orElseThrow();
        var lines = new MessageRepository().before(arrived.id(), null, 10);
        var written = lines.stream()
                .filter(line -> "Hallo".equals(line.content()))
                .findFirst()
                .orElseThrow();
        assertEquals(newAnna.id(), written.author().accountId());
        assertEquals(
                List.of(newBen.id()),
                new ReactionRepository()
                        .forMessages(List.of(written.id()), newAnna.id()).stream()
                                .map(reaction -> reaction.person().accountId())
                                .toList());
        var reports = new MessageReportRepository().open(result.stationId());
        assertEquals(1, reports.size());
        assertEquals(newBen.id(), reports.getFirst().reporter().accountId());
        assertEquals(
                Set.of(newAnna.id(), newBen.id()),
                new ConversationRepository()
                        .activeMembers(arrived.id()).stream()
                                .map(member -> member.accountId())
                                .collect(Collectors.toSet()));
    }

    /** Collects every wire entry produced by the exporter into a single Map. */
    private static Map<String, Object> collectBundle(int stationId) {
        Map<String, Object> bundle = new LinkedHashMap<>();
        for (String table : exportService.getTableOrder()) {
            var page = exportService.exportTable(stationId, table, 0, 10_000);
            Object payload = page.get(table);
            if (payload != null) bundle.put(table, payload);
        }
        return bundle;
    }
}
