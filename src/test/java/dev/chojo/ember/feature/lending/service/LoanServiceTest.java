/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.service;

import dev.chojo.ember.api.refusal.FederationRefusal;
import dev.chojo.ember.api.refusal.InventoryRefusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.event.DomainEventBus;
import dev.chojo.ember.feature.account.entity.Account;
import dev.chojo.ember.feature.equipment.EquipmentTestSupport;
import dev.chojo.ember.feature.equipment.repository.EquipmentAvailabilityRepository;
import dev.chojo.ember.feature.equipment.repository.EquipmentNeedRepository;
import dev.chojo.ember.feature.equipment.service.EquipmentAvailabilityService;
import dev.chojo.ember.feature.federation.FederationTestContracts;
import dev.chojo.ember.feature.federation.contract.FederationRequest;
import dev.chojo.ember.feature.federation.entity.BlockScope;
import dev.chojo.ember.feature.federation.entity.CapabilityType;
import dev.chojo.ember.feature.federation.entity.Direction;
import dev.chojo.ember.feature.federation.entity.FederationPartner;
import dev.chojo.ember.feature.federation.entity.LendingMessage;
import dev.chojo.ember.feature.federation.entity.LendingRequestItem;
import dev.chojo.ember.feature.federation.entity.LendingStatus;
import dev.chojo.ember.feature.federation.entity.ShareGrant;
import dev.chojo.ember.feature.federation.entity.ShareScope;
import dev.chojo.ember.feature.federation.repository.FederationRepository;
import dev.chojo.ember.feature.federation.route.RemoteLendingRoutes;
import dev.chojo.ember.feature.federation.service.FederatedLendingService;
import dev.chojo.ember.feature.federation.service.FederationHttpClient;
import dev.chojo.ember.feature.federation.service.FederationService;
import dev.chojo.ember.feature.federation.share.ShareGroupTargets;
import dev.chojo.ember.feature.federation.transport.ServingPartner;
import dev.chojo.ember.feature.inventory.entity.InventoryItem;
import dev.chojo.ember.feature.inventory.entity.InventoryType;
import dev.chojo.ember.feature.inventory.entity.ItemCustody;
import dev.chojo.ember.feature.inventory.entity.ItemOwner;
import dev.chojo.ember.feature.lending.repository.InventoryShareRepository;
import dev.chojo.ember.feature.lending.repository.LendingRepository;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.repository.RepositoryTestBase;
import dev.chojo.ember.util.TestFederationServices;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.mockito.ArgumentCaptor;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import static dev.chojo.ember.feature.federation.FederationTestContracts.pathIs;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class LoanServiceTest extends RepositoryTestBase {

    private static LoanService service;
    private static FederatedLendingService federated;
    private static LendingRepository lendingRepo;
    private static FederationRepository federationRepo;
    private static InventoryShareRepository shareRepo;
    private static InventoryShareService shareService;
    private static FederationService federationService;
    private static FederationHttpClient httpClient;

    private static Station stationA;
    private static Station stationB;
    private static Station clusterHome;
    private static Account account;
    private static StationMember memberA;
    private static StationMember memberB;

    private static int requestId;
    private static int requestItemId;
    private static int inventoryIdA;
    private static int itemIdA;
    private static int clusterId;
    private static int partnerIdBtoA;
    private static int partnerIdAtoB;

    @BeforeAll
    static void setup() {
        lendingRepo = new LendingRepository();
        federationRepo = new FederationRepository();
        shareRepo = new InventoryShareRepository();
        federationService = TestFederationServices.of(federationRepo, stationRepo);
        shareService = new InventoryShareService(
                shareRepo, federationService, inventoryRepo, artRepo, new ShareGroupTargets());
        httpClient = mock(FederationHttpClient.class);
        var wired = newLendingWithCatalog(
                new DomainEventBus(Set.of()),
                new EquipmentAvailabilityService(
                        new EquipmentAvailabilityRepository(),
                        new EquipmentNeedRepository(),
                        eventRepo,
                        occurrenceCalendar),
                httpClient);
        service = wired.lending();
        federated = wired.federated();

        stationA = stationRepo.create("LendSvcTestStationA");
        stationB = stationRepo.create("LendSvcTestStationB");

        clusterHome = stationRepo.create("LendSvcClusterHome");
        onTheTestClock(stationA, stationB, clusterHome);
        clusterId = clusterRepo
                .create("LendSvcKreisverband", null, clusterHome.id())
                .id();

        account = accountRepo.create("lendsvc@test.com", "Lend", "SvcTester");
        memberA = stationMemberRepo.create(stationA.id(), account.id());
        memberB = stationMemberRepo.create(stationB.id(), account.id());

        var inv = inventoryRepo.create(stationA.id(), "LendSvcInventory", InventoryType.INTERNAL, false);
        inventoryIdA = inv.id();
        var item = inventoryRepo.createItem(inventoryIdA, "LSVC-001", "Lend Svc Item", null, null);
        itemIdA = item.id();

        var keyPair = federationService.generateKeyPair();
        federationService.acceptInvite(
                stationB.id(), stationA.id(), federationService.encodePublicKey(keyPair), null, null);
        partnerIdBtoA = federationService.findPartners(stationB.id()).stream()
                .filter(p -> stationA.uid().equals(p.partnerStationId()))
                .findFirst()
                .orElseThrow()
                .id();
        partnerIdAtoB = federationService.findPartners(stationA.id()).stream()
                .filter(p -> stationB.uid().equals(p.partnerStationId()))
                .findFirst()
                .orElseThrow()
                .id();

        shareService.setInventoryShare(
                stationA.id(), inventoryIdA, ShareScope.ALL_PARTNERS, ShareGrant.GRANT, List.of());
    }

    @AfterAll
    static void cleanup() {
        for (var p : federationService.findPartners(stationA.id())) federationRepo.deletePartner(p.id());
        for (var p : federationService.findPartners(stationB.id())) federationRepo.deletePartner(p.id());
        stationRepo.delete(stationA.id());
        stationRepo.delete(stationB.id());
        clusterRepo.delete(clusterId);
        stationRepo.delete(clusterHome.id());
        accountRepo.delete(account.id());
    }

    @Test
    @Order(1)
    void createRequest() {
        var dateFrom = LocalDate.now();
        var dateTo = LocalDate.now().plusDays(7);
        var request =
                federated.createRequest(stationB.id(), stationA.id(), dateFrom, dateTo, memberB.id(), null, null, "");
        assertNotNull(request);
        assertTrue(request.id() > 0);
        assertEquals(LendingStatus.REQUESTED, request.status());
        requestId = request.id();
    }

    @Test
    @Order(2)
    void findRequest() {
        var found = service.findRequest(requestId);
        assertTrue(found.isPresent());
        assertEquals(requestId, found.get().id());
    }

    @Test
    @Order(3)
    void addRequestItem() {
        var item = service.addRequestItem(requestId, inventoryIdA, itemIdA, null, 2, null);
        assertNotNull(item);
        assertEquals(2, item.quantity());
        requestItemId = item.id();
    }

    @Test
    @Order(4)
    void findRequestItems() {
        var items = service.findRequestItems(requestId);
        assertFalse(items.isEmpty());
        assertTrue(items.stream().anyMatch(i -> i.id() == requestItemId));
    }

    @Test
    @Order(10)
    void approveRequest() {
        assertTrue(service.approveRequest(requestId, stationA.id()));
        var request = service.findRequest(requestId).orElseThrow();
        assertEquals(LendingStatus.APPROVED, request.status());
    }

    @Test
    @Order(11)
    void markLent() {
        assertTrue(service.markLent(requestId, stationA.id()));
        var request = service.findRequest(requestId).orElseThrow();
        assertEquals(LendingStatus.LENT, request.status());
    }

    @Test
    @Order(12)
    void markReturned() {
        assertTrue(service.markReturned(requestId, stationA.id()));
        var request = service.findRequest(requestId).orElseThrow();
        assertEquals(LendingStatus.RETURNED, request.status());
    }

    @Test
    @Order(13)
    void closeRequest() {
        assertTrue(service.closeRequest(requestId, stationA.id()));
        var request = service.findRequest(requestId).orElseThrow();
        assertEquals(LendingStatus.CLOSED, request.status());
    }

    @Test
    @Order(14)
    void declineRequest() {
        var req = federated.createRequest(
                stationB.id(),
                stationA.id(),
                LocalDate.now(),
                LocalDate.now().plusDays(3),
                memberB.id(),
                null,
                null,
                "");
        assertTrue(service.declineRequest(req.id(), stationA.id(), "Not available"));
        var declined = service.findRequest(req.id()).orElseThrow();
        assertEquals(LendingStatus.DECLINED, declined.status());
    }

    @Test
    @Order(20)
    void sendMessage() {
        var msg = service.sendMessage(requestId, stationA.id(), memberA.id(), "Tester A", "Test message from A");
        assertNotNull(msg);
        assertEquals("Test message from A", msg.message());
        assertFalse(msg.isSystem());
    }

    @Test
    @Order(21)
    void getMessagesForLocalPartner() {
        service.sendMessage(requestId, stationA.id(), memberA.id(), "Tester A", "Hello from A");
        service.sendMessage(requestId, stationB.id(), memberB.id(), "Tester B", "Hello from B");

        var messages = service.getMessages(requestId, stationA.id());
        assertFalse(messages.isEmpty());
        assertTrue(messages.stream().anyMatch(m -> stationA.uid().equals(m.senderStationUid())));
        assertTrue(messages.stream().anyMatch(m -> stationB.uid().equals(m.senderStationUid())));

        verify(httpClient, never()).getList(anyString(), any(FederationRequest.class), any(), anyInt(), any());
    }

    @Test
    @Order(22)
    void getMessagesForRemotePartner() {
        var stationC = stationRepo.create("LendSvcTestStationC");
        var memberC = stationMemberRepo.create(stationC.id(), account.id());

        var keyPairC = federationService.generateKeyPair();
        var partner = federationService.acceptInvite(
                stationC.id(),
                stationA.id(),
                federationService.encodePublicKey(keyPairC),
                null,
                "https://remote.example.com");

        var req = federated.createRequest(
                stationC.id(),
                stationA.id(),
                LocalDate.now(),
                LocalDate.now().plusDays(3),
                memberC.id(),
                null,
                null,
                "");
        service.sendMessage(req.id(), stationA.id(), memberA.id(), "Tester A", "Local msg from A");

        var remoteMsg = new LendingMessage(
                9999, req.id(), stationC.uid(), memberC.id(), "Remote msg from C", false, Instant.now());
        when(httpClient.getList(
                        eq("https://remote.example.com"),
                        pathIs("/remote/lending/requests/" + req.uid() + "/messages"),
                        any(),
                        eq(stationA.id()),
                        eq(LendingMessage.class)))
                .thenReturn(List.of(remoteMsg));

        when(httpClient.canSign(stationA.id())).thenReturn(true);

        var messages = service.getMessages(req.id(), stationA.id());
        assertFalse(messages.isEmpty());
        assertTrue(messages.stream().anyMatch(m -> stationA.uid().equals(m.senderStationUid())));
        assertTrue(messages.stream().anyMatch(m -> m.message().equals("Remote msg from C")));

        verify(httpClient)
                .getList(
                        eq("https://remote.example.com"),
                        pathIs("/remote/lending/requests/" + req.uid() + "/messages"),
                        any(),
                        eq(stationA.id()),
                        eq(LendingMessage.class));

        federationService.endFederation(partner.id());
        stationRepo.delete(stationC.id());
    }

    @Test
    @Order(30)
    void assignItem() {
        int line = lineOn(stationA, inventoryIdA, itemIdA);
        assertTrue(service.assignItem(requestOf(line), line, itemIdA, stationA.id()));
        assertEquals(List.of(itemIdA), lendingRepo.findAssignedItems(line));
        lendingRepo.updateRequestStatus(requestOf(line), LendingStatus.CLOSED);
    }

    @Test
    @Order(40)
    void createBlock() {
        var block = service.createBlock(
                stationA.id(),
                new LoanService.BlockTarget(null, null, List.of(), null),
                LocalDate.now(),
                LocalDate.now().plusDays(7),
                "Maintenance");
        assertNotNull(block);
        assertTrue(block.id() > 0);
        assertEquals("Maintenance", block.reason());
    }

    @Test
    @Order(41)
    void findBlocks() {
        var blocks = service.findBlocks(stationA.id());
        assertFalse(blocks.isEmpty());
    }

    @Test
    @Order(43)
    void deleteBlock() {
        var blocks = service.findBlocks(stationA.id());
        assertFalse(blocks.isEmpty());
        for (var block : blocks) {
            assertTrue(service.deleteBlock(block.block().id(), stationA.id()));
        }
        assertTrue(service.findBlocks(stationA.id()).isEmpty());
    }

    @Test
    @Order(50)
    void findRequestsByStation() {
        var requests = service.findRequestsByStation(stationA.id());
        assertNotNull(requests);
        assertTrue(requests.stream().anyMatch(r -> r.id() == requestId));
    }

    @Test
    @Order(51)
    void getLocalMessages() {
        var request = service.findRequest(requestId).orElseThrow();
        var msgs = federated.serveMessages(servingAForB(stationB.uid()), request.uid());
        assertNotNull(msgs);
        assertTrue(msgs.stream().anyMatch(m -> stationA.uid().equals(m.senderStationUid())));
    }

    /**
     * A partner reads the messages of a request it is a party to and no other. Without the check,
     * one partner reads what this station sent to another.
     */
    @Test
    @Order(51)
    void getLocalMessagesRefusesAPartnerOutsideTheRequest() {
        var outsider = stationRepo.create("LendServiceOutsider");
        var request = service.findRequest(requestId).orElseThrow();

        var refused = assertThrows(
                RefusalResponse.class, () -> federated.serveMessages(servingAForB(outsider.uid()), request.uid()));
        assertEquals(FederationRefusal.LENDING_REQUEST_NOT_HERE_OR_NOT_YOURS, refused.refusal());
        assertThrows(
                RefusalResponse.class, () -> federated.serveMessages(servingAForB(stationB.uid()), UUID.randomUUID()));

        stationRepo.delete(outsider.id());
    }

    @Test
    @Order(52)
    void declineRequestWithNoReason() {
        var req = federated.createRequest(
                stationB.id(),
                stationA.id(),
                LocalDate.now(),
                LocalDate.now().plusDays(2),
                memberB.id(),
                null,
                null,
                "");
        assertTrue(service.declineRequest(req.id(), stationA.id(), null));
        var found = service.findRequest(req.id()).orElseThrow();
        assertEquals(LendingStatus.DECLINED, found.status());
    }

    @Test
    @Order(53)
    void declineRequestWithBlankReason() {
        var req = federated.createRequest(
                stationB.id(),
                stationA.id(),
                LocalDate.now(),
                LocalDate.now().plusDays(2),
                memberB.id(),
                null,
                null,
                "");
        assertTrue(service.declineRequest(req.id(), stationA.id(), ""));
        var found = service.findRequest(req.id()).orElseThrow();
        assertEquals(LendingStatus.DECLINED, found.status());
    }

    @Test
    @Order(56)
    void findRequestNotFound() {
        assertTrue(service.findRequest(999999).isEmpty());
    }

    @Test
    @Order(57)
    void createRequestWithItemsBuildsSummary() {
        var req = federated.createRequest(
                stationB.id(),
                stationA.id(),
                LocalDate.now(),
                LocalDate.now().plusDays(5),
                memberB.id(),
                null,
                null,
                "");
        service.addRequestItem(req.id(), inventoryIdA, itemIdA, null, 3, null);

        var req2 = federated.createRequest(
                stationB.id(),
                stationA.id(),
                LocalDate.now(),
                LocalDate.now().plusDays(5),
                memberB.id(),
                null,
                null,
                "");
        service.addRequestItem(req2.id(), inventoryIdA, itemIdA, null, 1, null);

        assertTrue(service.approveRequest(req.id(), stationA.id()));
        lendingRepo.updateRequestStatus(req.id(), LendingStatus.CLOSED);
    }

    @Test
    @Order(58)
    void getMessagesFromRequestingStationPerspective() {
        var req = federated.createRequest(
                stationB.id(),
                stationA.id(),
                LocalDate.now(),
                LocalDate.now().plusDays(3),
                memberB.id(),
                null,
                null,
                "");
        service.sendMessage(req.id(), stationA.id(), memberA.id(), "A", "msg from A");
        service.sendMessage(req.id(), stationB.id(), memberB.id(), "B", "msg from B");

        var messages = service.getMessages(req.id(), stationB.id());
        assertFalse(messages.isEmpty());
        assertTrue(messages.stream().anyMatch(m -> stationA.uid().equals(m.senderStationUid())));
        assertTrue(messages.stream().anyMatch(m -> stationB.uid().equals(m.senderStationUid())));
    }

    @Test
    @Order(59)
    void getMessagesRemotePartnerNoPrivateKey() {
        var stationC = stationRepo.create("LendNoKeyC");
        var stationD = stationRepo.create("LendNoKeyD");
        var memberC = stationMemberRepo.create(stationC.id(), account.id());

        var keyPair = federationService.generateKeyPair();
        federationService.acceptInvite(
                stationD.id(),
                stationC.id(),
                federationService.encodePublicKey(keyPair),
                "https://remote-lending.example.com",
                null);

        var req = federated.createRequest(
                stationC.id(),
                stationD.id(),
                LocalDate.now(),
                LocalDate.now().plusDays(2),
                memberC.id(),
                null,
                null,
                "");
        service.sendMessage(req.id(), stationC.id(), memberC.id(), "C", "msg from C");

        var messages = service.getMessages(req.id(), stationD.id());
        assertNotNull(messages);

        stationRepo.delete(stationC.id());
        stationRepo.delete(stationD.id());
    }

    @Test
    @Order(203)
    void getMessagesLocalPartner() {
        var req = federated.createRequest(
                stationB.id(),
                stationA.id(),
                LocalDate.now(),
                LocalDate.now().plusDays(5),
                memberB.id(),
                null,
                null,
                "");

        lendingRepo.createMessage(req.id(), stationA.uid(), memberA.id(), "Msg from A side", false);
        lendingRepo.createMessage(req.id(), stationB.uid(), memberB.id(), "Msg from B side", false);

        var messages = service.getMessages(req.id(), stationA.id());
        assertFalse(messages.isEmpty());
        assertTrue(messages.stream().anyMatch(m -> m.message().equals("Msg from A side")));
        assertTrue(messages.stream().anyMatch(m -> m.message().equals("Msg from B side")));
        for (int i = 1; i < messages.size(); i++) {
            assertFalse(
                    messages.get(i).createdAt().isBefore(messages.get(i - 1).createdAt()),
                    "Messages should be sorted by createdAt");
        }
    }

    @Test
    @Order(205)
    void getMessagesRemotePartnerSortsCorrectly() {
        var stationR = stationRepo.create("LendRemoteSortR");
        var memberR = stationMemberRepo.create(stationR.id(), account.id());

        var keyPairR = federationService.generateKeyPair();
        var partnerR = federationService.acceptInvite(
                stationR.id(),
                stationA.id(),
                federationService.encodePublicKey(keyPairR),
                null,
                "https://remote-sort.example.com");

        var req = federated.createRequest(
                stationR.id(),
                stationA.id(),
                LocalDate.now(),
                LocalDate.now().plusDays(3),
                memberR.id(),
                null,
                null,
                "");
        service.sendMessage(req.id(), stationA.id(), memberA.id(), "A", "Local msg 1");

        var now = Instant.now();
        var earlyMsg = new LendingMessage(
                8001, req.id(), stationR.uid(), memberR.id(), "Remote early", false, now.minusSeconds(60));
        var lateMsg = new LendingMessage(
                8002, req.id(), stationR.uid(), memberR.id(), "Remote late", false, now.plusSeconds(60));
        when(httpClient.getList(
                        eq("https://remote-sort.example.com"),
                        pathIs("/remote/lending/requests/" + req.uid() + "/messages"),
                        any(),
                        eq(stationA.id()),
                        eq(LendingMessage.class)))
                .thenReturn(List.of(lateMsg, earlyMsg));

        when(httpClient.canSign(stationA.id())).thenReturn(true);

        var messages = service.getMessages(req.id(), stationA.id());
        assertFalse(messages.isEmpty());
        for (int i = 1; i < messages.size(); i++) {
            assertFalse(
                    messages.get(i).createdAt().isBefore(messages.get(i - 1).createdAt()),
                    "Messages should be sorted by createdAt");
        }
        assertTrue(messages.stream().anyMatch(m -> m.message().equals("Local msg 1")));
        assertTrue(messages.stream().anyMatch(m -> m.message().equals("Remote early")));
        assertTrue(messages.stream().anyMatch(m -> m.message().equals("Remote late")));

        federationService.endFederation(partnerR.id());
        stationRepo.delete(stationR.id());
    }

    @Test
    @Order(209)
    void fetchRemoteMessagesNoPrivateKey() {
        var stationNoPk = stationRepo.create("LendNoPK");
        var memberNoPk = stationMemberRepo.create(stationNoPk.id(), account.id());
        var keyPair = federationService.generateKeyPair();
        var partner = federationService.acceptInvite(
                stationNoPk.id(),
                stationA.id(),
                federationService.encodePublicKey(keyPair),
                null,
                "https://remote-nopk.example.com");

        when(httpClient.canSign(stationNoPk.id())).thenReturn(false);

        var req = lendingRepo.createRequest(
                stationNoPk.uid(),
                stationA.uid(),
                LocalDate.now(),
                LocalDate.now().plusDays(1),
                memberNoPk.id(),
                null,
                null,
                "");
        lendingRepo.createMessage(req.id(), stationNoPk.uid(), memberNoPk.id(), "local only", false);

        var messages = service.getMessages(req.id(), stationNoPk.id());
        assertNotNull(messages);
        assertTrue(messages.stream().anyMatch(m -> m.message().equals("local only")));

        federationService.endFederation(partner.id());
        stationRepo.delete(stationNoPk.id());
    }

    @Test
    @Order(60)
    void getMessagesWithNoPartner() {
        var stationE = stationRepo.create("LendNoPartnerE");
        var stationF = stationRepo.create("LendNoPartnerF");
        var memberE = stationMemberRepo.create(stationE.id(), account.id());

        var req = lendingRepo.createRequest(
                stationE.uid(),
                stationF.uid(),
                LocalDate.now(),
                LocalDate.now().plusDays(2),
                memberE.id(),
                null,
                null,
                "");
        lendingRepo.createMessage(req.id(), stationE.uid(), memberE.id(), "hello", false);

        var messages = service.getMessages(req.id(), stationE.id());
        assertNotNull(messages);
        assertFalse(messages.isEmpty());

        stationRepo.delete(stationE.id());
        stationRepo.delete(stationF.id());
    }

    /**
     * A station holding the body's jacket is not its owner and may not pass it on. The manual path
     * is the one a person drives, so it refuses out loud.
     */
    @Test
    @Order(300)
    void assignItemRefusesGearTheStationOnlyHolds() {
        var inv = inventoryRepo.create(stationA.id(), "LendSvcHeldGear", InventoryType.INTERNAL, false);
        var held =
                inventoryRepo.createItem(inv.id(), "HELD-001", "Kreis-Jacke", null, null, ItemOwner.CLUSTER, clusterId);
        var line = lineOn(stationA, inv.id(), null);

        var refused = assertThrows(
                RefusalResponse.class, () -> service.assignItem(requestOf(line), line, held.id(), stationA.id()));
        assertEquals(FederationRefusal.LENDING_GEAR_NOT_THE_STATIONS, refused.refusal());
    }

    /**
     * The body lending its own gear is the owner acting, and that gear sits as ordinary inventory on
     * the station shell it owns. The blunt refusal of everything cluster-owned was never the rule.
     */
    @Test
    @Order(301)
    void assignItemAllowsTheOwningBodyOnItsOwnShell() {
        var inv = inventoryRepo.create(clusterHome.id(), "LendSvcClusterGear", InventoryType.INTERNAL, false);
        var own = inventoryRepo.createItem(inv.id(), "CLU-001", "Kreis-Zelt", null, null, ItemOwner.CLUSTER, clusterId);
        var line = lineOn(clusterHome, inv.id(), null);

        assertTrue(service.assignItem(requestOf(line), line, own.id(), clusterHome.id()));
    }

    /** Gear in another station's inventory is never this station's to lend, whoever owns it. */
    @Test
    @Order(302)
    void assignItemRefusesGearFromAnotherStationsInventory() {
        var inv = inventoryRepo.create(stationB.id(), "LendSvcForeignInv", InventoryType.INTERNAL, false);
        var foreign = inventoryRepo.createItem(inv.id(), "FOR-001", "Fremde Leiter", null, null);
        var line = lineOn(stationA, inv.id(), null);

        var refused = assertThrows(
                RefusalResponse.class, () -> service.assignItem(requestOf(line), line, foreign.id(), stationA.id()));
        assertEquals(FederationRefusal.LENDING_GEAR_NOT_THE_STATIONS, refused.refusal());
    }

    /**
     * The automatic path filters rather than refusing. The status change is already committed when
     * it runs, so a refusal would reject a call for an approval that has already happened.
     */
    @Test
    @Order(303)
    void approveLeavesGearTheStationOnlyHoldsUnassigned() {
        var inv = inventoryRepo.create(stationA.id(), "LendSvcHeldOnlyInv", InventoryType.INTERNAL, false);
        inventoryRepo.createItem(inv.id(), "HO-001", "Kreis-Pumpe", null, null, ItemOwner.CLUSTER, clusterId);
        var request = requestOn(stationA);
        var line = lendingRepo
                .addRequestItem(request, inv.id(), null, null, 1, null)
                .id();

        assertTrue(service.approveRequest(request, stationA.id()));
        assertEquals(
                LendingStatus.APPROVED,
                service.findRequest(request).orElseThrow().status());
        assertNull(assignedItemOf(request, line));
    }

    /** The branch that writes a piece the requesting side named leaks the same way. */
    @Test
    @Order(304)
    void approveLeavesANamedPieceTheStationOnlyHoldsUnassigned() {
        var inv = inventoryRepo.create(stationA.id(), "LendSvcNamedHeld", InventoryType.INTERNAL, false);
        var held = inventoryRepo.createItem(
                inv.id(), "NH-001", "Kreis-Schlauch", null, null, ItemOwner.CLUSTER, clusterId);
        var request = requestOn(stationA);
        var line = lendingRepo
                .addRequestItem(request, inv.id(), held.id(), null, 1, null)
                .id();

        assertTrue(service.approveRequest(request, stationA.id()));
        assertNull(assignedItemOf(request, line));
    }

    /** The requesting side names the inventory too, and nothing checked whose inventory it was. */
    @Test
    @Order(305)
    void approveIgnoresAnInventoryThatIsNotTheOwningStations() {
        var inv = inventoryRepo.create(stationB.id(), "LendSvcAskersOwnInv", InventoryType.INTERNAL, false);
        inventoryRepo.createItem(inv.id(), "AO-001", "Eigene Leiter", null, null);
        var request = requestOn(stationA);
        var line = lendingRepo
                .addRequestItem(request, inv.id(), null, null, 1, null)
                .id();

        assertTrue(service.approveRequest(request, stationA.id()));
        assertNull(assignedItemOf(request, line));
    }

    /** The station's own gear is still filled in, which is what the filter must not break. */
    @Test
    @Order(306)
    void approveStillAssignsTheStationsOwnGear() {
        var inv = inventoryRepo.create(stationA.id(), "LendSvcOwnedInv", InventoryType.INTERNAL, false);
        var own = inventoryRepo.createItem(inv.id(), "OW-001", "Wachen-Leiter", null, null);
        var request = requestOn(stationA);
        var line = lendingRepo
                .addRequestItem(request, inv.id(), null, null, 1, null)
                .id();

        assertTrue(service.approveRequest(request, stationA.id()));
        assertEquals(own.id(), assignedItemOf(request, line));
    }

    /** A piece reported missing cannot be set aside for a loan by hand. */
    @Test
    @Order(307)
    void assignItemRefusesAMissingPiece() {
        var inv = inventoryRepo.create(stationA.id(), "LendSvcMissingInv", InventoryType.INTERNAL, false);
        var missing = inventoryRepo.createItem(inv.id(), "MI-001", "Verschwundene Leiter", null, null);
        itemCustodyService.markLost(missing.id(), null, null);
        var line = lineOn(stationA, inv.id(), null);

        var refused = assertThrows(
                RefusalResponse.class, () -> service.assignItem(requestOf(line), line, missing.id(), stationA.id()));
        assertEquals(InventoryRefusal.CUSTODY_PIECE_LOST, refused.refusal());
    }

    /** Filling a loan by itself passes over a piece reported missing, the way it passes over held gear. */
    @Test
    @Order(308)
    void approveLeavesAMissingPieceUnassigned() {
        var inv = inventoryRepo.create(stationA.id(), "LendSvcMissingOnlyInv", InventoryType.INTERNAL, false);
        var missing = inventoryRepo.createItem(inv.id(), "MO-001", "Verschwundene Pumpe", null, null);
        itemCustodyService.markLost(missing.id(), null, null);
        var request = requestOn(stationA);
        var line = lendingRepo
                .addRequestItem(request, inv.id(), null, null, 1, null)
                .id();

        assertTrue(service.approveRequest(request, stationA.id()));
        assertNull(assignedItemOf(request, line));
    }

    /**
     * A piece that is no longer on the shelf when the loan is handed over stops the hand-over, and the
     * loan stays agreed rather than writing the partner as having what somebody else holds.
     */
    @Test
    @Order(309)
    void markLentRefusesAPieceThatLeftTheShelfSinceApproval() {
        var inv = inventoryRepo.create(stationA.id(), "LendSvcLeftShelfInv", InventoryType.INTERNAL, false);
        var piece = inventoryRepo.createItem(inv.id(), "LS-001", "Wachen-Pumpe", null, null);
        var request = requestOn(stationA);
        var line = lendingRepo
                .addRequestItem(request, inv.id(), null, null, 1, null)
                .id();
        assertTrue(service.approveRequest(request, stationA.id()));
        assertEquals(piece.id(), assignedItemOf(request, line));
        inventoryRepo.updateCustody(piece.id(), ItemCustody.WITH_MEMBER, stationA.id(), memberA.id(), null);

        var refused = assertThrows(RefusalResponse.class, () -> service.markLent(request, stationA.id()));
        assertEquals(InventoryRefusal.CUSTODY_NOT_HANDED_OUT_FROM_HERE, refused.refusal());
        assertEquals(
                LendingStatus.APPROVED,
                service.findRequest(request).orElseThrow().status());
    }

    /** The picker leaves out a piece another loan already holds, as filling a loan by itself does. */
    @Test
    @Order(312)
    void findAssignableItemsLeavesOutAPieceAnotherLoanHolds() {
        var inv = inventoryRepo.create(stationA.id(), "LendSvcHeldByLoanInv", InventoryType.INTERNAL, false);
        var piece = inventoryRepo.createItem(inv.id(), "HL-001", "Wachen-Zelt", null, null);
        var first = requestOn(stationA);
        lendingRepo.addRequestItem(first, inv.id(), null, null, 1, null);
        assertTrue(service.approveRequest(first, stationA.id()));

        assertTrue(service.findAssignableItems(stationA.id(), wholeInventory(inv.id())).stream()
                .noneMatch(item -> item.id() == piece.id()));
    }

    /**
     * An approved loan holds its radio on its own days only: a loan overlapping them cannot take it, by
     * itself or by hand, while a loan for a later week can; the loan that holds it may still act on it.
     */
    @Test
    @Order(313)
    void aLoanCannotTakeARadioAnotherLoanHoldsOnItsDays() {
        var inv = inventoryRepo.create(stationA.id(), "LendSvcHeldRadioInv", InventoryType.INTERNAL, false);
        var radio = inventoryRepo.createItem(inv.id(), "HR-001", "Funkgerät", null, null);
        var first = requestOn(stationA);
        var firstLine =
                lendingRepo.addRequestItem(first, inv.id(), null, null, 1, null).id();
        assertTrue(service.approveRequest(first, stationA.id()));
        assertEquals(radio.id(), assignedItemOf(first, firstLine));

        var overlapping =
                requestBetween(LocalDate.now().plusDays(1), LocalDate.now().plusDays(3));
        var overlappingLine = lendingRepo
                .addRequestItem(overlapping, inv.id(), null, null, 1, null)
                .id();
        assertTrue(service.approveRequest(overlapping, stationA.id()));
        assertNull(assignedItemOf(overlapping, overlappingLine), "filling it by itself passes the held radio over");
        var refused = assertThrows(
                RefusalResponse.class,
                () -> service.assignItem(overlapping, overlappingLine, radio.id(), stationA.id()));
        assertEquals(InventoryRefusal.CUSTODY_PIECE_SET_ASIDE_FOR_A_LOAN, refused.refusal());

        var later = requestBetween(LocalDate.now().plusDays(10), LocalDate.now().plusDays(12));
        var laterLine =
                lendingRepo.addRequestItem(later, inv.id(), null, null, 1, null).id();
        assertTrue(service.approveRequest(later, stationA.id()));
        assertEquals(radio.id(), assignedItemOf(later, laterLine), "a later week finds the radio back by then");

        assertTrue(
                service.assignItem(requestOf(firstLine), firstLine, radio.id(), stationA.id()),
                "the loan holding it may act on it");
        for (int request : List.of(first, overlapping, later)) {
            lendingRepo.updateRequestStatus(request, LendingStatus.CLOSED);
        }
    }

    private static int requestBetween(LocalDate from, LocalDate to) {
        return lendingRepo
                .createRequest(stationB.uid(), stationA.uid(), from, to, memberB.id(), null, null, "")
                .id();
    }

    /**
     * A line counting a kind is offered pieces of that kind only, a line naming a piece only that piece,
     * and a piece of another kind is refused by hand as well.
     */
    @Test
    @Order(314)
    void thePickerAndTheAssignmentKeepToTheLinesKind() {
        var inv = inventoryRepo.create(stationA.id(), "LendSvcKindPicker", InventoryType.INTERNAL, false);
        var radio = inventoryRepo.createItem(inv.id(), "KP-001", "FuG 8b", null, null);
        var charger = inventoryRepo.createItem(inv.id(), "KP-002", "Ladestation", null, null);
        var radios = artRepo.create(inv.id(), "Funkgerät", "", 0);
        var chargers = artRepo.create(inv.id(), "Ladegerät", "", 0);
        artRepo.setArt(radios.id(), List.of(radio.id()));
        artRepo.setArt(chargers.id(), List.of(charger.id()));
        int request = requestOn(stationA);
        var kindLine = lendingRepo.addRequestItem(request, inv.id(), null, radios.id(), 1, null);
        var pieceLine = lendingRepo.addRequestItem(request, inv.id(), charger.id(), null, 1, null);
        lendingRepo.updateRequestStatus(request, LendingStatus.APPROVED);

        assertEquals(
                List.of(radio.id()),
                service.findAssignableItems(stationA.id(), kindLine).stream()
                        .map(InventoryItem::id)
                        .toList());
        assertEquals(
                List.of(charger.id()),
                service.findAssignableItems(stationA.id(), pieceLine).stream()
                        .map(InventoryItem::id)
                        .toList());
        var refused = assertThrows(
                RefusalResponse.class, () -> service.assignItem(request, kindLine.id(), charger.id(), stationA.id()));
        assertEquals(FederationRefusal.LENDING_PIECE_NOT_FOR_LINE, refused.refusal());
        assertEquals(
                FederationRefusal.LENDING_PIECE_NOT_FOR_LINE,
                assertThrows(
                                RefusalResponse.class,
                                () -> service.assignItem(request, pieceLine.id(), radio.id(), stationA.id()))
                        .refusal());
    }

    /** A line of another request, or one that does not exist, is not filled through this request. */
    @Test
    @Order(315)
    void aLineOfAnotherRequestIsNotFilledThroughThisOne() {
        var inv = inventoryRepo.create(stationA.id(), "LendSvcForeignLine", InventoryType.INTERNAL, false);
        var piece = inventoryRepo.createItem(inv.id(), "FL-001", "Zelt", null, null);
        int mine = requestOn(stationA);
        int other = requestOn(stationA);
        var otherLine = lendingRepo.addRequestItem(other, inv.id(), null, null, 1, null);

        assertEquals(
                FederationRefusal.LENDING_REQUEST_NOT_HERE_OR_NOT_YOURS,
                assertThrows(
                                RefusalResponse.class,
                                () -> service.assignItem(mine, otherLine.id(), piece.id(), stationA.id()))
                        .refusal());
        assertEquals(
                FederationRefusal.LENDING_REQUEST_NOT_HERE_OR_NOT_YOURS,
                assertThrows(RefusalResponse.class, () -> service.assignItem(mine, -1, piece.id(), stationA.id()))
                        .refusal());
    }

    @Test
    @Order(310)
    void findAvailableInventoryLeavesOutGearTheStationOnlyHolds() {
        var inv = inventoryRepo.create(stationA.id(), "LendSvcOfferHeld", InventoryType.INTERNAL, false);
        inventoryRepo.createItem(inv.id(), "OH-001", "Kreis-Zelt", null, null, ItemOwner.CLUSTER, clusterId);
        shareService.setInventoryShare(stationA.id(), inv.id(), ShareScope.ALL_PARTNERS, ShareGrant.GRANT, List.of());

        assertFalse(offeredToB(null).contains(inv.id()));

        var own = inventoryRepo.createItem(inv.id(), "OH-002", "Wachen-Zelt", null, null);
        assertEquals(List.of(own.id()), offeredPiecesToB(inv.id()));
    }

    @Test
    @Order(311)
    void findAssignableItemsLeavesOutGearTheStationOnlyHolds() {
        var inv = inventoryRepo.create(stationA.id(), "LendSvcPicker", InventoryType.INTERNAL, false);
        var own = inventoryRepo.createItem(inv.id(), "PK-001", "Wachen-Pumpe", null, null);
        inventoryRepo.createItem(inv.id(), "PK-002", "Kreis-Pumpe", null, null, ItemOwner.CLUSTER, clusterId);

        var offered = service.findAssignableItems(stationA.id(), wholeInventory(inv.id()));
        assertEquals(List.of(own.id()), offered.stream().map(InventoryItem::id).toList());

        assertTrue(service.findAssignableItems(stationB.id(), wholeInventory(inv.id()))
                .isEmpty());
    }

    @Test
    @Order(320)
    void lendingSwitchedOffHidesThePartnerAndRefusesTheRequest() {
        federationService.setCapability(partnerIdBtoA, CapabilityType.INVENTORY_LEND, Direction.IMPORT, false);
        try {
            assertNull(federated.lendingPartnerOf(stationB.id(), stationA.uid()), "the catalog does not ask A");
            assertThrows(
                    RefusalResponse.class,
                    () -> federated.createRequest(
                            stationB.id(),
                            stationA.id(),
                            LocalDate.now(),
                            LocalDate.now().plusDays(1),
                            memberB.id(),
                            null,
                            null,
                            ""));
        } finally {
            federationService.setCapability(partnerIdBtoA, CapabilityType.INVENTORY_LEND, Direction.IMPORT, true);
        }
        assertNotNull(federated.lendingPartnerOf(stationB.id(), stationA.uid()));
    }

    @Test
    @Order(321)
    void createRequestRefusesAStationThatIsNoPartner() {
        var stranger = stationRepo.create("LendSvcStranger");

        assertThrows(
                RefusalResponse.class,
                () -> federated.createRequest(
                        stationB.id(),
                        stranger.id(),
                        LocalDate.now(),
                        LocalDate.now().plusDays(1),
                        memberB.id(),
                        null,
                        null,
                        ""));

        stationRepo.delete(stranger.id());
    }

    /** A request from stationB to the given owner, written straight to the repository. */
    private static int requestOn(Station owner) {
        int id = lendingRepo
                .createRequest(
                        stationB.uid(),
                        owner.uid(),
                        LocalDate.now(),
                        LocalDate.now().plusDays(2),
                        memberB.id(),
                        null,
                        null,
                        "")
                .id();
        return id;
    }

    /** One line of an agreed request, for tests that only need something to assign against. */
    private static int lineOn(Station owner, Integer inventoryId, Integer itemId) {
        int request = requestOn(owner);
        lendingRepo.updateRequestStatus(request, LendingStatus.APPROVED);
        return lendingRepo
                .addRequestItem(request, inventoryId, itemId, null, 1, null)
                .id();
    }

    /** Station A's side of its partnership with B, asked by the given station. */
    private static ServingPartner servingAForB(UUID asking) {
        var row = federationRepo
                .findPartnerByStationAndRemoteUid(stationA.id(), stationB.uid())
                .orElseThrow();
        return new ServingPartner(row, asking);
    }

    private static Integer assignedItemOf(int requestId, int requestItemId) {
        return lendingRepo.findAssignedItems(requestItemId).stream().findFirst().orElse(null);
    }

    /**
     * Gear nobody has said anything about is not on offer, and the answer shows that rather than
     * reading as a fault to whoever is looking at an empty screen.
     */
    @Test
    @Order(400)
    void nothingIsOfferedUntilAShareSaysSo() {
        var inventory = inventoryRepo.create(stationA.id(), "LendSvcOptIn", InventoryType.INTERNAL, false);
        inventoryRepo.createItem(inventory.id(), "OPT-001", "Opt In Item", null, null);

        assertFalse(offeredToB(null).contains(inventory.id()));

        shareService.setInventoryShare(
                stationA.id(), inventory.id(), ShareScope.ALL_PARTNERS, ShareGrant.GRANT, List.of());
        assertTrue(offeredToB(null).contains(inventory.id()));
    }

    /** The drawer goes out, the one good radio stays: the narrower row wins over the wider one. */
    @Test
    @Order(401)
    void anItemIsWithheldFromASharedInventory() {
        var inventory = inventoryRepo.create(stationA.id(), "LendSvcWithheld", InventoryType.INTERNAL, false);
        var kept = inventoryRepo.createItem(inventory.id(), "WH-001", "Gutes Funkgerät", null, null);
        shareService.setInventoryShare(
                stationA.id(), inventory.id(), ShareScope.ALL_PARTNERS, ShareGrant.GRANT, List.of());
        assertTrue(offeredToB(null).contains(inventory.id()));

        shareService.setItemShare(stationA.id(), kept.id(), ShareScope.ALL_PARTNERS, ShareGrant.WITHHOLD, List.of());
        assertFalse(offeredToB(null).contains(inventory.id()));

        shareService.removeItemShare(stationA.id(), kept.id());
        assertTrue(offeredToB(null).contains(inventory.id()));
    }

    /**
     * A station of this instance asks only for what its partner offers it: lines for an inventory
     * nobody shared are refused before anything is written, and the same lines go through once it is
     * shared.
     */
    @Test
    @Order(405)
    void aRequestHereForGearNotOfferedIsRefused() {
        var inventory = inventoryRepo.create(stationA.id(), "LendSvcAskUnshared", InventoryType.INTERNAL, false);
        inventoryRepo.createItem(inventory.id(), "AU-001", "Nicht geteilt", null, null);
        var lines = List.of(new LoanService.RequestLine(inventory.id(), null, null, 1, null));
        int before = lendingRepo.findRequestsByStation(stationB.uid()).size();

        var refused = assertThrows(
                RefusalResponse.class,
                () -> federated.createRequest(
                        stationB.id(),
                        stationA.uid(),
                        LocalDate.now(),
                        LocalDate.now(),
                        memberB.id(),
                        null,
                        null,
                        "",
                        lines));
        assertEquals(FederationRefusal.LENDING_LINE_NAMES_FOREIGN_GEAR, refused.refusal());
        assertEquals(before, lendingRepo.findRequestsByStation(stationB.uid()).size());

        shareService.setInventoryShare(
                stationA.id(), inventory.id(), ShareScope.ALL_PARTNERS, ShareGrant.GRANT, List.of());
        var asked = federated.createRequest(
                stationB.id(), stationA.uid(), LocalDate.now(), LocalDate.now(), memberB.id(), null, null, "", lines);
        lendingRepo.deleteRequest(asked.uid());
        shareService.removeInventoryShare(stationA.id(), inventory.id());
    }

    /**
     * Kind and piece lines go by the narrowest share, and every id a line carries has to agree with
     * what it names: a kind granted inside an unshared inventory can be asked for, its unshared
     * neighbour and its pieces of another kind cannot, and a line that pairs a piece or a kind with an
     * inventory or kind it is not part of is refused like gear that is not offered.
     */
    @Test
    @Order(406)
    void kindAndPieceLinesHereFollowTheNarrowestShare() {
        var inventory = inventoryRepo.create(stationA.id(), "LendSvcAskKinds", InventoryType.INTERNAL, false);
        var radio = inventoryRepo.createItem(inventory.id(), "AK-001", "FuG 8b", null, null);
        var charger = inventoryRepo.createItem(inventory.id(), "AK-002", "Ladestation", null, null);
        var radios = artRepo.create(inventory.id(), "Funkgerät", "", 0);
        var chargers = artRepo.create(inventory.id(), "Ladegerät", "", 0);
        artRepo.setArt(radios.id(), List.of(radio.id()));
        artRepo.setArt(chargers.id(), List.of(charger.id()));
        shareService.setArtShare(stationA.id(), radios.id(), ShareScope.ALL_PARTNERS, ShareGrant.GRANT, List.of());

        for (var line : List.of(
                new LoanService.RequestLine(inventory.id(), null, radios.id(), 1, null),
                new LoanService.RequestLine(null, radio.id(), null, 1, null),
                new LoanService.RequestLine(inventory.id(), radio.id(), radios.id(), 1, null))) {
            var asked = federated.createRequest(
                    stationB.id(),
                    stationA.uid(),
                    LocalDate.now(),
                    LocalDate.now(),
                    memberB.id(),
                    null,
                    null,
                    "",
                    List.of(line));
            lendingRepo.deleteRequest(asked.uid());
        }
        for (var line : List.of(
                new LoanService.RequestLine(inventory.id(), null, chargers.id(), 1, null),
                new LoanService.RequestLine(null, charger.id(), null, 1, null),
                new LoanService.RequestLine(null, radio.id(), chargers.id(), 1, null),
                new LoanService.RequestLine(inventoryIdA, radio.id(), null, 1, null),
                new LoanService.RequestLine(inventoryIdA, null, radios.id(), 1, null))) {
            var refused = assertThrows(
                    RefusalResponse.class,
                    () -> federated.createRequest(
                            stationB.id(),
                            stationA.uid(),
                            LocalDate.now(),
                            LocalDate.now(),
                            memberB.id(),
                            null,
                            null,
                            "",
                            List.of(line)));
            assertEquals(FederationRefusal.LENDING_LINE_NAMES_FOREIGN_GEAR, refused.refusal(), line.toString());
        }

        shareService.removeArtShare(stationA.id(), radios.id());
    }

    /** Turning lending off for a partner takes the whole offer away from that partner. */
    @Test
    @Order(402)
    void aPartnerWithoutLendingSeesNothing() {
        federationService.setCapability(partnerIdAtoB, CapabilityType.INVENTORY_LEND, Direction.EXPORT, false);
        assertTrue(offeredToB(null).isEmpty());

        federationService.setCapability(partnerIdAtoB, CapabilityType.INVENTORY_LEND, Direction.EXPORT, true);
        assertFalse(offeredToB(null).isEmpty());
    }

    /**
     * A share the station has since withdrawn does not reach back into a request that was already
     * approved: the partner was given a yes and has planned around it.
     */
    @Test
    @Order(403)
    void anApprovedRequestRunsToCompletionAfterTheShareIsWithdrawn() {
        var inventory = inventoryRepo.create(stationA.id(), "LendSvcRunsToEnd", InventoryType.INTERNAL, false);
        inventoryRepo.createItem(inventory.id(), "LSVC-303", "Runs To End", null, null);
        shareService.setInventoryShare(
                stationA.id(), inventory.id(), ShareScope.ALL_PARTNERS, ShareGrant.GRANT, List.of());

        var request = federated.createRequest(
                stationB.id(),
                stationA.id(),
                LocalDate.now(),
                LocalDate.now().plusDays(3),
                memberB.id(),
                null,
                null,
                "");
        service.addRequestItem(request.id(), inventory.id(), null, null, 1, null);
        assertTrue(service.approveRequest(request.id(), stationA.id()));
        assertFalse(lendingRepo
                .findAssignedItems(
                        service.findRequestItems(request.id()).getFirst().id())
                .isEmpty());

        shareService.removeInventoryShare(stationA.id(), inventory.id());
        assertFalse(offeredToB(null).contains(inventory.id()));
        assertTrue(service.markLent(request.id(), stationA.id()));
        assertTrue(service.markReturned(request.id(), stationA.id()));
        lendingRepo.updateRequestStatus(request.id(), LendingStatus.CLOSED);
    }

    /** A share aimed at named partners reaches only those, and the row still beats the one above it. */
    @Test
    @Order(404)
    void aShareAimedAtNamedPartnersReachesOnlyThose() {
        var inventory = inventoryRepo.create(stationA.id(), "LendSvcNamed", InventoryType.INTERNAL, false);
        inventoryRepo.createItem(inventory.id(), "NM-001", "Genannte Leiter", null, null);

        shareService.setInventoryShare(
                stationA.id(), inventory.id(), ShareScope.SPECIFIC, ShareGrant.GRANT, List.of(partnerIdAtoB));
        assertTrue(offeredToB(null).contains(inventory.id()));

        shareService.setInventoryShare(stationA.id(), inventory.id(), ShareScope.SPECIFIC, ShareGrant.GRANT, List.of());
        assertFalse(offeredToB(null).contains(inventory.id()));
    }

    /** A request for one day is approved and filled like any other. */
    @Test
    @Order(500)
    void aOneDayRequestIsApproved() {
        var inventory = inventoryRepo.create(stationA.id(), "LendSvcOpenEnd", InventoryType.INTERNAL, false);
        inventoryRepo.createItem(inventory.id(), "OE-001", "Offenes Ende", null, null);
        shareService.setInventoryShare(
                stationA.id(), inventory.id(), ShareScope.ALL_PARTNERS, ShareGrant.GRANT, List.of());

        var request = federated.createRequest(
                stationB.id(), stationA.id(), LocalDate.now(), LocalDate.now(), memberB.id(), null, null, "");
        service.addRequestItem(request.id(), inventory.id(), null, null, 1, null);

        assertTrue(service.approveRequest(request.id(), stationA.id()));
        assertEquals(
                LendingStatus.APPROVED,
                service.findRequest(request.id()).orElseThrow().status());
        assertTrue(lendingRepo.findMessagesByRequest(request.id()).stream().anyMatch(LendingMessage::isSystem));
        assertFalse(lendingRepo
                .findAssignedItems(
                        service.findRequestItems(request.id()).getFirst().id())
                .isEmpty());
        lendingRepo.updateRequestStatus(request.id(), LendingStatus.CLOSED);
    }

    /**
     * What the station's own appointment needs is not on offer, even though no piece has been picked for
     * it: a loose claim takes a count out of the drawer all the same.
     */
    @Test
    @Order(501)
    void anOwnAppointmentKeepsBackWhatItNeeds() {
        var inventory = inventoryRepo.create(stationA.id(), "LendSvcOwnNeed", InventoryType.INTERNAL, false);
        for (int piece = 1; piece <= 3; piece++) {
            inventoryRepo.createItem(inventory.id(), "ON-00" + piece, "Funkgerät " + piece, null, null);
        }
        shareService.setInventoryShare(
                stationA.id(), inventory.id(), ShareScope.ALL_PARTNERS, ShareGrant.GRANT, List.of());

        var day = LocalDate.now().plusDays(20);
        var event = EquipmentTestSupport.oneOff(eventRepo, stationA.id(), "LendSvcOwnNeedEvent", day);
        equipmentNeedRepo.create(event.id(), null, null, null, inventory.id(), 2, 0, 0);

        var request = federated.createRequest(stationB.id(), stationA.id(), day, day, memberB.id(), null, null, "");
        var line = service.addRequestItem(request.id(), inventory.id(), null, null, 3, null);

        assertTrue(service.approveRequest(request.id(), stationA.id()));
        assertEquals(1, lendingRepo.findAssignedItems(line.id()).size());

        lendingRepo.updateRequestStatus(request.id(), LendingStatus.CLOSED);
        equipmentNeedRepo.deleteByEvent(event.id());
        eventRepo.delete(event.id());
    }

    /**
     * A piece that is already at a partner is owned by the station and is not there to be lent, so it
     * is not promised a second time.
     */
    @Test
    @Order(502)
    void aPieceAlreadyAtAPartnerIsNotPromisedAgain() {
        var inventory = inventoryRepo.create(stationA.id(), "LendSvcAway", InventoryType.INTERNAL, false);
        var away = inventoryRepo.createItem(inventory.id(), "AW-001", "Schon unterwegs", null, null);
        shareService.setInventoryShare(
                stationA.id(), inventory.id(), ShareScope.ALL_PARTNERS, ShareGrant.GRANT, List.of());
        inventoryRepo.updateCustody(away.id(), ItemCustody.WITH_PARTNER, stationA.id(), null, null, stationB.id());

        var request = federated.createRequest(
                stationB.id(),
                stationA.id(),
                LocalDate.now(),
                LocalDate.now().plusDays(2),
                memberB.id(),
                null,
                null,
                "");
        var line = service.addRequestItem(request.id(), inventory.id(), away.id(), null, 1, null);

        assertTrue(service.approveRequest(request.id(), stationA.id()));
        assertTrue(lendingRepo.findAssignedItems(line.id()).isEmpty());

        lendingRepo.updateRequestStatus(request.id(), LendingStatus.CLOSED);
    }

    /**
     * A search reaches an inventory through a kind or a piece on offer, but a piece held back does not
     * bring its inventory into the answer: the search would otherwise reveal to the partner that it exists.
     */
    @Test
    @Order(609)
    void aSearchFindsAnInventoryThroughWhatIsOfferedOnly() {
        var games = inventoryRepo.create(stationA.id(), "LendSvcSearchSchrank", InventoryType.INTERNAL, false);
        var catan = inventoryRepo.createItem(games.id(), "SR-001", "Siedler von Catan", null, null);
        var secret = inventoryRepo.createItem(games.id(), "SR-002", "Geheimspiel Zebrafant", null, null);
        shareService.setInventoryShare(stationA.id(), games.id(), ShareScope.ALL_PARTNERS, ShareGrant.GRANT, List.of());
        shareService.setItemShare(stationA.id(), secret.id(), ShareScope.ALL_PARTNERS, ShareGrant.WITHHOLD, List.of());
        inventoryRepo.setItemDescription(catan.id(), "Rohstoffe sammeln und handeln");
        UUID elsewhere = UUID.randomUUID();
        var asking = new ServingPartner(partnerElsewhere(elsewhere), elsewhere);

        assertTrue(offeredIds(asking, "catan").contains(games.id()), "by a piece's name");
        assertTrue(offeredIds(asking, "Rohstoff").contains(games.id()), "by a piece's description");
        assertTrue(offeredIds(asking, "schrank").contains(games.id()), "by part of the inventory's name");
        assertFalse(offeredIds(asking, "Zebrafant").contains(games.id()), "not by a piece held back");
    }

    private static Set<Integer> offeredIds(ServingPartner asking, @Nullable String search) {
        return service
                .offeredStock(
                        stationA.id(), shareService.policyFor(stationA.id(), asking.askingStationUid()), null, search)
                .stream()
                .map(stock -> stock.inventory().id())
                .collect(Collectors.toSet());
    }

    /** A partnership of station A with a station on another instance, with lending switched on. */
    private static FederationPartner partnerElsewhere(UUID elsewhere) {
        var keyPair = federationService.generateKeyPair();
        var created = federationRepo.createPartner(
                stationA.id(),
                elsewhere,
                "lend-elsewhere-" + elsewhere,
                federationService.encodePublicKey(keyPair),
                "https://lending-elsewhere.example.com");
        federationRepo.activatePartner(created.id(), federationService.encodePublicKey(keyPair));
        federationRepo.upsertCapability(created.id(), CapabilityType.INVENTORY_LEND, Direction.IMPORT, true);
        federationRepo.upsertCapability(created.id(), CapabilityType.INVENTORY_LEND, Direction.EXPORT, true);
        FederationTestContracts.storeCurrentContractOnRemotePartners(federationService, federationRepo, stationA.id());
        return federationRepo.findPartnerById(created.id()).orElseThrow();
    }

    /**
     * A partner on another instance sees what this station offers, asks for it, and the request
     * moves on at both ends: this station agrees here, the partner gives the gear back there.
     */
    @Test
    @Order(600)
    void aPartnerElsewhereBorrowsFromThisStation() {
        UUID elsewhere = UUID.randomUUID();
        var row = partnerElsewhere(elsewhere);
        var asking = new ServingPartner(row, elsewhere);

        assertTrue(offeredIds(asking, null).contains(inventoryIdA));

        UUID uid = UUID.randomUUID();
        var sent = new RemoteLendingRoutes.RemoteLendingRequest(
                uid,
                LocalDate.now(),
                LocalDate.now().plusDays(1),
                "Übung",
                List.of(new RemoteLendingRoutes.RemoteLendingLine(inventoryIdA, null, null, 1)));
        var tooLong = assertThrows(
                RefusalResponse.class,
                () -> federated.serveRequest(
                        asking,
                        new RemoteLendingRoutes.RemoteLendingRequest(
                                UUID.randomUUID(),
                                LocalDate.now(),
                                LocalDate.now().plusDays(14),
                                "Zeltlager",
                                List.of(new RemoteLendingRoutes.RemoteLendingLine(inventoryIdA, null, null, 1)))));
        assertEquals(FederationRefusal.LENDING_PERIOD_TOO_LONG, tooLong.refusal(), "fifteen days are one too many");

        var accepted = federated.serveRequest(asking, sent);
        assertEquals(List.of("LendSvcInventory"), accepted.labels());
        assertEquals(accepted, federated.serveRequest(asking, sent), "a request sent twice is written down once");

        var copy = lendingRepo.findRequestByUid(uid).orElseThrow();
        assertEquals(elsewhere, copy.requestingStationUid());
        assertEquals(stationA.uid(), copy.owningStationUid());
        assertEquals("Übung", copy.occasion());
        assertNull(copy.createdBy());

        assertTrue(service.approveRequest(copy.id(), stationA.id()));
        var early = assertThrows(
                RefusalResponse.class,
                () -> federated.serveStatus(
                        asking, uid, new RemoteLendingRoutes.RemoteLendingStatus(LendingStatus.LENT, null)));
        assertEquals(FederationRefusal.LENDING_NOT_THE_OWNING_STATION, early.refusal());

        var notReturned = assertThrows(
                RefusalResponse.class,
                () -> federated.serveStatus(
                        asking, uid, new RemoteLendingRoutes.RemoteLendingStatus(LendingStatus.RETURNED, null)));
        assertEquals(FederationRefusal.LENDING_NOT_THE_OWNING_STATION, notReturned.refusal());

        assertTrue(federated.serveMessages(asking, uid).stream().anyMatch(message -> message.isSystem()));
        assertDoesNotThrow(
                () -> federated.serveNotice(asking, uid, new RemoteLendingRoutes.RemoteLendingNotice("Fern Leser")));

        federationRepo.deletePartner(row.id());
    }

    /** A request from elsewhere naming gear this station does not hold is refused whole. */
    @Test
    @Order(601)
    void aRequestFromElsewhereForSomebodyElsesGearIsRefused() {
        UUID elsewhere = UUID.randomUUID();
        var row = partnerElsewhere(elsewhere);
        var foreign = inventoryRepo.create(stationB.id(), "LendSvcForeign", InventoryType.INTERNAL, false);
        var sent = new RemoteLendingRoutes.RemoteLendingRequest(
                UUID.randomUUID(),
                LocalDate.now(),
                null,
                "",
                List.of(new RemoteLendingRoutes.RemoteLendingLine(foreign.id(), null, null, 1)));

        var refused = assertThrows(
                RefusalResponse.class, () -> federated.serveRequest(new ServingPartner(row, elsewhere), sent));
        assertEquals(FederationRefusal.LENDING_LINE_NAMES_FOREIGN_GEAR, refused.refusal());
        assertTrue(lendingRepo.findRequestByUid(sent.uid()).isEmpty());

        var stranger = new ServingPartner(row, UUID.randomUUID());
        assertThrows(RefusalResponse.class, () -> federated.serveMessages(stranger, UUID.randomUUID()));

        federationRepo.deletePartner(row.id());
    }

    /**
     * A partner elsewhere asks only for what this station offers it: an inventory nobody shared, and a
     * piece withheld from a shared one, are refused like gear of another station, and nothing is kept.
     */
    @Test
    @Order(610)
    void aRequestFromElsewhereForGearNotOfferedIsRefused() {
        UUID elsewhere = UUID.randomUUID();
        var row = partnerElsewhere(elsewhere);
        var asking = new ServingPartner(row, elsewhere);
        var unshared = inventoryRepo.create(stationA.id(), "LendSvcUnshared", InventoryType.INTERNAL, false);
        inventoryRepo.createItem(unshared.id(), "US-1", "Nicht geteilt", null, null);
        var hiddenKind = artRepo.create(unshared.id(), "Verborgen", "", 0);
        var shared = inventoryRepo.createItem(inventoryIdA, "LendSvcSharedPiece", "Geteilt", null, null);
        var kept = inventoryRepo.createItem(inventoryIdA, "LendSvcKept", "Zurückgehalten", null, null);
        shareService.setItemShare(stationA.id(), kept.id(), ShareScope.ALL_PARTNERS, ShareGrant.WITHHOLD, List.of());

        for (var line : List.of(
                new RemoteLendingRoutes.RemoteLendingLine(unshared.id(), null, null, 1),
                new RemoteLendingRoutes.RemoteLendingLine(null, kept.id(), null, 1),
                new RemoteLendingRoutes.RemoteLendingLine(null, shared.id(), hiddenKind.id(), 1))) {
            var sent = new RemoteLendingRoutes.RemoteLendingRequest(
                    UUID.randomUUID(), LocalDate.now(), null, "", List.of(line));
            var refused = assertThrows(RefusalResponse.class, () -> federated.serveRequest(asking, sent));
            assertEquals(FederationRefusal.LENDING_LINE_NAMES_FOREIGN_GEAR, refused.refusal());
            assertTrue(lendingRepo.findRequestByUid(sent.uid()).isEmpty());
        }

        shareService.removeItemShare(stationA.id(), kept.id());
        inventoryRepo.deleteItem(kept.id());
        inventoryRepo.deleteItem(shared.id());
        federationRepo.deletePartner(row.id());
    }

    /**
     * This station borrows from a partner on another instance. The lines name the partner's gear,
     * which is not here, so they keep the names the partner gave them; a partner that cannot be
     * reached leaves nothing behind.
     */
    @Test
    @Order(602)
    void thisStationBorrowsFromAPartnerElsewhere() {
        UUID elsewhere = UUID.randomUUID();
        var row = partnerElsewhere(elsewhere);
        when(httpClient.canSign(stationA.id())).thenReturn(true);

        when(httpClient.post(
                        eq("https://lending-elsewhere.example.com"),
                        pathIs("/remote/lending/requests"),
                        any(),
                        eq(elsewhere),
                        eq(stationA.id()),
                        eq(RemoteLendingRoutes.RemoteLendingAccepted.class)))
                .thenReturn(new RemoteLendingRoutes.RemoteLendingAccepted(List.of("Funkgeräte")));
        var request = federated.createRequest(
                stationA.id(),
                elsewhere,
                LocalDate.now(),
                LocalDate.now(),
                memberA.id(),
                null,
                null,
                "Zeltlager",
                List.of(new LoanService.RequestLine(77, null, null, 2, null)));
        var lines = service.findRequestItems(request.id());
        assertEquals(1, lines.size());
        assertNull(lines.getFirst().inventoryId());
        assertEquals("2x Funkgeräte", service.buildItemSummary(request));
        assertEquals("Funkgeräte", service.lineLabel(lines.getFirst()));

        when(httpClient.post(
                        eq("https://lending-elsewhere.example.com"),
                        pathIs("/remote/lending/requests"),
                        any(),
                        eq(elsewhere),
                        eq(stationA.id()),
                        eq(RemoteLendingRoutes.RemoteLendingAccepted.class)))
                .thenReturn(null);
        int before = service.findRequestsByStation(stationA.id()).size();
        assertThrows(
                RefusalResponse.class,
                () -> federated.createRequest(
                        stationA.id(),
                        elsewhere,
                        LocalDate.now(),
                        LocalDate.now(),
                        memberA.id(),
                        null,
                        null,
                        "",
                        List.of(new LoanService.RequestLine(77, null, null, 1, null))));
        assertEquals(before, service.findRequestsByStation(stationA.id()).size());

        lendingRepo.updateRequestStatus(request.id(), LendingStatus.CLOSED);
        federationRepo.deletePartner(row.id());
    }

    /** A partner's name is the one a station knows it by, here or on another instance. */
    @Test
    @Order(603)
    void aStationIsNamedAsTheViewerKnowsIt() {
        assertEquals("LendSvcTestStationA", service.stationName(stationA.uid(), stationB.id()));
        assertEquals("Unknown", service.stationName(UUID.randomUUID(), stationB.id()));
    }

    /**
     * Gear lent to a partner on another instance is listed in the notice that it was handed over,
     * line by line, for the partner to write down; every line is labelled when it is asked for.
     */
    @Test
    @Order(604)
    void gearLentElsewhereIsListedForThePartnerToWriteDown() {
        UUID elsewhere = UUID.randomUUID();
        var row = partnerElsewhere(elsewhere);
        var inventory = inventoryRepo.create(stationA.id(), "LendSvcLadders", InventoryType.INTERNAL, false);
        var first = inventoryRepo.createItem(inventory.id(), "LD-1", "Leiter 1", null, null);
        var second = inventoryRepo.createItem(inventory.id(), "LD-2", "Leiter 2", null, null);
        shareService.setInventoryShare(
                stationA.id(), inventory.id(), ShareScope.ALL_PARTNERS, ShareGrant.GRANT, List.of());
        UUID uid = UUID.randomUUID();
        federated.serveRequest(
                new ServingPartner(row, elsewhere),
                new RemoteLendingRoutes.RemoteLendingRequest(
                        uid,
                        LocalDate.now(),
                        LocalDate.now().plusDays(1),
                        "Übung",
                        List.of(new RemoteLendingRoutes.RemoteLendingLine(inventory.id(), null, null, 2))));
        var copy = lendingRepo.findRequestByUid(uid).orElseThrow();
        var line = lendingRepo.findItemsByRequest(copy.id()).getFirst();
        assertEquals("LendSvcLadders", line.label(), "the line is labelled when it is asked for");
        lendingRepo.assignItem(line.id(), first.id());
        lendingRepo.assignItem(line.id(), second.id());
        when(httpClient.canSign(stationA.id())).thenReturn(true);
        when(httpClient.post(any(), any(), any(), any(), eq(stationA.id()))).thenReturn(true);
        lendingRepo.updateRequestStatus(copy.id(), LendingStatus.APPROVED);

        assertTrue(service.markLent(copy.id(), stationA.id()));

        var sent = ArgumentCaptor.forClass(Object.class);
        verify(httpClient)
                .post(
                        eq("https://lending-elsewhere.example.com"),
                        pathIs("/remote/lending/requests/" + uid + "/status"),
                        sent.capture(),
                        eq(elsewhere),
                        eq(stationA.id()));
        var status = (RemoteLendingRoutes.RemoteLendingStatus) sent.getValue();
        assertEquals(LendingStatus.LENT, status.status());
        assertEquals(
                List.of(
                        new RemoteLendingRoutes.RemoteLendingPiece(0, "LD-1", "Leiter 1"),
                        new RemoteLendingRoutes.RemoteLendingPiece(0, "LD-2", "Leiter 2")),
                status.handedOver());
        var lent = inventoryRepo.findItemById(first.id()).orElseThrow();
        assertEquals(ItemCustody.WITH_PARTNER, lent.custody());
        assertNull(lent.custodyPartnerStationId(), "the partner holding it has no row here");

        assertTrue(service.markReturned(copy.id(), stationA.id()));
        federationRepo.deletePartner(row.id());
    }

    /**
     * Gear borrowed from a partner on another instance is written down at the borrower from what the
     * partner listed, owned by the partner's uid, and goes again when it is handed back.
     */
    @Test
    @Order(605)
    void gearBorrowedFromElsewhereIsWrittenDownAndHandedBack() {
        UUID elsewhere = UUID.randomUUID();
        var row = partnerElsewhere(elsewhere);
        UUID uid = UUID.randomUUID();
        var request = lendingRepo.createRequest(
                uid,
                stationA.uid(),
                elsewhere,
                LocalDate.now(),
                LocalDate.now().plusDays(3),
                memberA.id(),
                null,
                null,
                "Übung");
        var ropes = lendingRepo.addRequestItem(request.id(), null, null, null, 2, null);
        var pump = lendingRepo.addRequestItem(request.id(), null, null, null, 1, null);
        lendingRepo.labelItems(request.id(), List.of("Seile", "Pumpe"));
        lendingRepo.updateRequestStatus(request.id(), LendingStatus.APPROVED);
        var asking = new ServingPartner(row, elsewhere);

        federated.serveStatus(
                asking,
                uid,
                new RemoteLendingRoutes.RemoteLendingStatus(
                        LendingStatus.LENT,
                        null,
                        List.of(
                                new RemoteLendingRoutes.RemoteLendingPiece(0, "S-1", "Seil 1"),
                                new RemoteLendingRoutes.RemoteLendingPiece(0, "S-2", "Seil 2"),
                                new RemoteLendingRoutes.RemoteLendingPiece(1, null, "Pumpe 1"),
                                new RemoteLendingRoutes.RemoteLendingPiece(7, "X-1", "Ohne Zeile"))));

        var borrowed = inventoryRepo.findBorrowedItems(stationA.id()).stream()
                .filter(piece -> piece.loanRequestId() == request.id())
                .toList();
        assertEquals(3, borrowed.size(), "a piece naming no line of the request is not written down");
        assertTrue(borrowed.stream().allMatch(piece -> elsewhere.equals(piece.ownerStationUid())));
        assertTrue(borrowed.stream().allMatch(piece -> piece.ownerStationId() == null));
        assertEquals(
                List.of(pump.id(), ropes.id(), ropes.id()),
                borrowed.stream()
                        .map(piece -> piece.item().loanRequestItemId())
                        .sorted((left, right) -> Integer.compare(right, left))
                        .toList());
        var notTheBorrowers =
                assertThrows(RefusalResponse.class, () -> service.markReturned(request.id(), stationA.id()));
        assertEquals(FederationRefusal.LENDING_NOT_THE_OWNING_STATION, notTheBorrowers.refusal());

        federated.serveStatus(asking, uid, new RemoteLendingRoutes.RemoteLendingStatus(LendingStatus.RETURNED, null));

        assertTrue(inventoryRepo.findBorrowedItems(stationA.id()).stream()
                .noneMatch(piece -> piece.loanRequestId() == request.id()));
        federationRepo.deletePartner(row.id());
    }

    /**
     * A piece the partner listed without a name is written down under the label of its line, so the
     * hand-over the request already moved to arrives with its gear.
     */
    @Test
    @Order(606)
    void gearHandedOverWithoutANameTakesTheLabelOfItsLine() {
        UUID elsewhere = UUID.randomUUID();
        var row = partnerElsewhere(elsewhere);
        UUID uid = UUID.randomUUID();
        var request = lendingRepo.createRequest(
                uid,
                stationA.uid(),
                elsewhere,
                LocalDate.now(),
                LocalDate.now().plusDays(3),
                memberA.id(),
                null,
                null,
                "Übung");
        lendingRepo.addRequestItem(request.id(), null, null, null, 1, null);
        lendingRepo.labelItems(request.id(), List.of("Leiter"));
        lendingRepo.updateRequestStatus(request.id(), LendingStatus.APPROVED);

        federated.serveStatus(
                new ServingPartner(row, elsewhere),
                uid,
                new RemoteLendingRoutes.RemoteLendingStatus(
                        LendingStatus.LENT, null, List.of(new RemoteLendingRoutes.RemoteLendingPiece(0, "L-9", null))));

        var borrowed = inventoryRepo.findBorrowedItems(stationA.id()).stream()
                .filter(piece -> piece.loanRequestId() == request.id())
                .toList();
        assertEquals(
                List.of("Leiter"),
                borrowed.stream().map(piece -> piece.item().name()).toList());
        assertEquals(
                LendingStatus.LENT,
                lendingRepo.findRequestById(request.id()).orElseThrow().status());
        federationRepo.deletePartner(row.id());
    }

    /** A line counting the whole of an inventory, as the picker is asked for. */
    private static LendingRequestItem wholeInventory(int inventoryId) {
        return lendingRepo.findRequestItem(lineOn(stationA, inventoryId, null)).orElseThrow();
    }

    /** The request a line belongs to. */
    private static int requestOf(int requestItemId) {
        return lendingRepo.findRequestItem(requestItemId).orElseThrow().requestId();
    }

    /**
     * The borrowing station withdraws an agreed request before the handover, but neither station can
     * close or call off gear that is out, and nothing is agreed twice.
     */
    @Test
    @Order(611)
    void aLoanMovesOnlyAlongItsSteps() {
        var withdrawn = federated.createRequest(
                stationB.id(),
                stationA.id(),
                LocalDate.now(),
                LocalDate.now().plusDays(1),
                memberB.id(),
                null,
                null,
                "");
        assertTrue(service.approveRequest(withdrawn.id(), stationA.id()));
        assertTrue(service.declineRequest(withdrawn.id(), stationB.id(), "Termin entfällt"));
        assertTrue(lendingRepo.findMessagesByRequest(withdrawn.id()).stream()
                .anyMatch(message -> message.message().equals("Anfrage zurückgezogen: Termin entfällt")));
        assertEquals(
                LendingStatus.DECLINED,
                service.findRequest(withdrawn.id()).orElseThrow().status());

        var lent = federated.createRequest(
                stationB.id(),
                stationA.id(),
                LocalDate.now(),
                LocalDate.now().plusDays(1),
                memberB.id(),
                null,
                null,
                "");
        assertTrue(service.approveRequest(lent.id(), stationA.id()));
        assertTrue(service.markLent(lent.id(), stationA.id()));
        assertEquals(
                FederationRefusal.LENDING_STEP_NOT_ALLOWED,
                assertThrows(RefusalResponse.class, () -> service.closeRequest(lent.id(), stationB.id()))
                        .refusal());
        assertEquals(
                FederationRefusal.LENDING_STEP_NOT_ALLOWED,
                assertThrows(RefusalResponse.class, () -> service.declineRequest(lent.id(), stationB.id(), null))
                        .refusal());
        assertEquals(
                FederationRefusal.LENDING_STEP_NOT_ALLOWED,
                assertThrows(RefusalResponse.class, () -> service.approveRequest(lent.id(), stationA.id()))
                        .refusal());
        assertEquals(
                LendingStatus.LENT, service.findRequest(lent.id()).orElseThrow().status());
        lendingRepo.updateRequestStatus(lent.id(), LendingStatus.CLOSED);

        int unagreed = lineOn(stationA, inventoryIdA, null);
        lendingRepo.updateRequestStatus(requestOf(unagreed), LendingStatus.REQUESTED);
        assertEquals(
                FederationRefusal.LENDING_REQUEST_NOT_APPROVED,
                assertThrows(
                                RefusalResponse.class,
                                () -> service.assignItem(requestOf(unagreed), unagreed, itemIdA, stationA.id()))
                        .refusal(),
                "gear is put against an agreed request only, whichever path asks");
    }

    /** A partner elsewhere cannot call off gear that is out, however the change arrives. */
    @Test
    @Order(612)
    void aPartnerElsewhereCannotCallOffGearThatIsOut() {
        UUID elsewhere = UUID.randomUUID();
        var row = partnerElsewhere(elsewhere);
        var request = lendingRepo.createRequest(
                UUID.randomUUID(),
                elsewhere,
                stationA.uid(),
                LocalDate.now(),
                LocalDate.now().plusDays(1),
                null,
                null,
                null,
                "");
        lendingRepo.updateRequestStatus(request.id(), LendingStatus.LENT);

        var refused = assertThrows(
                RefusalResponse.class,
                () -> federated.serveStatus(
                        new ServingPartner(row, elsewhere),
                        request.uid(),
                        new RemoteLendingRoutes.RemoteLendingStatus(LendingStatus.DECLINED, null)));

        assertEquals(FederationRefusal.LENDING_STEP_NOT_ALLOWED, refused.refusal());
        assertEquals(
                LendingStatus.LENT,
                service.findRequest(request.id()).orElseThrow().status());
        lendingRepo.updateRequestStatus(request.id(), LendingStatus.CLOSED);
        federationRepo.deletePartner(row.id());
    }

    /**
     * A step the lending station elsewhere reports catches the copy up over a step whose message never
     * arrived, and the gear handed over is written down all the same.
     */
    @Test
    @Order(613)
    void aCopyCatchesUpWithTheLendingStationElsewhere() {
        UUID elsewhere = UUID.randomUUID();
        var row = partnerElsewhere(elsewhere);
        UUID uid = UUID.randomUUID();
        var request = lendingRepo.createRequest(
                uid,
                stationA.uid(),
                elsewhere,
                LocalDate.now(),
                LocalDate.now().plusDays(1),
                memberA.id(),
                null,
                null,
                "");
        lendingRepo.addRequestItem(request.id(), null, null, null, 1, null);
        lendingRepo.labelItems(request.id(), List.of("Leiter"));

        federated.serveStatus(
                new ServingPartner(row, elsewhere),
                uid,
                new RemoteLendingRoutes.RemoteLendingStatus(
                        LendingStatus.LENT,
                        null,
                        List.of(new RemoteLendingRoutes.RemoteLendingPiece(0, "L-1", "Leiter 1"))));

        assertEquals(
                LendingStatus.LENT,
                service.findRequest(request.id()).orElseThrow().status());
        assertEquals(
                1,
                inventoryRepo.findBorrowedItems(stationA.id()).stream()
                        .filter(piece -> piece.loanRequestId() == request.id())
                        .count());
        federated.serveStatus(
                new ServingPartner(row, elsewhere),
                uid,
                new RemoteLendingRoutes.RemoteLendingStatus(LendingStatus.CLOSED, null));

        assertEquals(
                LendingStatus.CLOSED,
                service.findRequest(request.id()).orElseThrow().status(),
                "a close from the lending station passes over a return whose message never came");
        assertEquals(
                0,
                inventoryRepo.findBorrowedItems(stationA.id()).stream()
                        .filter(piece -> piece.loanRequestId() == request.id())
                        .count());
        federationRepo.deletePartner(row.id());
    }

    /**
     * Withdrawing from a lending station elsewhere asks it first: when it cannot be reached, nothing is
     * withdrawn here either.
     */
    @Test
    @Order(614)
    void aWithdrawElsewhereWaitsForTheLendingStation() {
        UUID elsewhere = UUID.randomUUID();
        var row = partnerElsewhere(elsewhere);
        var request = lendingRepo.createRequest(
                UUID.randomUUID(),
                stationA.uid(),
                elsewhere,
                LocalDate.now(),
                LocalDate.now().plusDays(1),
                memberA.id(),
                null,
                null,
                "");
        lendingRepo.updateRequestStatus(request.id(), LendingStatus.APPROVED);
        when(httpClient.canSign(stationA.id())).thenReturn(true);
        when(httpClient.post(any(), any(), any(), any(), eq(stationA.id()))).thenReturn(false);

        assertThrows(RefusalResponse.class, () -> service.declineRequest(request.id(), stationA.id(), null));
        assertEquals(
                LendingStatus.APPROVED,
                service.findRequest(request.id()).orElseThrow().status());

        when(httpClient.post(any(), any(), any(), any(), eq(stationA.id()))).thenReturn(true);
        assertTrue(service.declineRequest(request.id(), stationA.id(), null));
        assertEquals(
                LendingStatus.DECLINED,
                service.findRequest(request.id()).orElseThrow().status());
        federationRepo.deletePartner(row.id());
    }

    /**
     * A request from an older instance that names no last day is written down for its first day; one
     * naming no first day, or a last day before the first, is refused before anything is kept.
     */
    @Test
    @Order(615)
    void aRequestFromElsewhereAlwaysHasItsDaysInOrder() {
        UUID elsewhere = UUID.randomUUID();
        var row = partnerElsewhere(elsewhere);
        var asking = new ServingPartner(row, elsewhere);
        var line = List.of(new RemoteLendingRoutes.RemoteLendingLine(inventoryIdA, null, null, 1));
        LocalDate day = LocalDate.now().plusDays(3);

        UUID oneDay = UUID.randomUUID();
        federated.serveRequest(asking, new RemoteLendingRoutes.RemoteLendingRequest(oneDay, day, null, "", line));
        assertEquals(day, lendingRepo.findRequestByUid(oneDay).orElseThrow().requestedDateTo());

        UUID noFirstDay = UUID.randomUUID();
        assertEquals(
                FederationRefusal.LENDING_FIRST_DAY_MISSING,
                assertThrows(
                                RefusalResponse.class,
                                () -> federated.serveRequest(
                                        asking,
                                        new RemoteLendingRoutes.RemoteLendingRequest(noFirstDay, null, day, "", line)))
                        .refusal());
        UUID backwards = UUID.randomUUID();
        assertEquals(
                FederationRefusal.LENDING_WINDOW_BACKWARDS,
                assertThrows(
                                RefusalResponse.class,
                                () -> federated.serveRequest(
                                        asking,
                                        new RemoteLendingRoutes.RemoteLendingRequest(
                                                backwards, day, day.minusDays(1), "", line)))
                        .refusal());
        assertTrue(lendingRepo.findRequestByUid(noFirstDay).isEmpty());
        assertTrue(lendingRepo.findRequestByUid(backwards).isEmpty());

        assertEquals(
                FederationRefusal.LENDING_WINDOW_BACKWARDS,
                assertThrows(
                                RefusalResponse.class,
                                () -> federated.createRequest(
                                        stationB.id(),
                                        stationA.id(),
                                        day,
                                        day.minusDays(1),
                                        memberB.id(),
                                        null,
                                        null,
                                        ""))
                        .refusal(),
                "a station here cannot ask backwards either");
        lendingRepo.deleteRequest(oneDay);
        federationRepo.deletePartner(row.id());
    }

    /**
     * A request asking for one chosen piece of a kind and a number of the same kind beside it gets
     * exactly that piece on the one line and another piece of the kind on the other.
     */
    @Test
    @Order(616)
    void aChosenPieceOfAKindIsFilledWithItselfBesideACountOfTheKind() {
        var inv = inventoryRepo.create(stationA.id(), "LendSvcChosenOfKind", InventoryType.INTERNAL, false, false);
        int kind = artRepo.create(inv.id(), "Steckleiter", "", 0).id();
        var first = inventoryRepo.createItem(inv.id(), "CK-001", "Leiter 1", null, null);
        var chosen = inventoryRepo.createItem(inv.id(), "CK-002", "Leiter 2", null, null);
        artRepo.setArt(kind, List.of(first.id(), chosen.id()));
        int request =
                requestBetween(LocalDate.now().plusDays(50), LocalDate.now().plusDays(51));
        int counted = lendingRepo
                .addRequestItem(request, inv.id(), null, kind, 1, null)
                .id();
        int named = lendingRepo
                .addRequestItem(request, inv.id(), chosen.id(), null, 1, null)
                .id();

        assertTrue(service.approveRequest(request, stationA.id()));

        assertEquals(chosen.id(), assignedItemOf(request, named));
        assertEquals(first.id(), assignedItemOf(request, counted));
        lendingRepo.updateRequestStatus(request, LendingStatus.CLOSED);
    }

    /**
     * Two requests over the same days, one for every piece of a kind and one for a chosen piece of it,
     * never get the same piece: whichever is approved second is left short.
     */
    @Test
    @Order(616)
    void aChosenPieceAndAWholeKindOverTheSameDaysNeverShareAPiece() {
        for (boolean kindFirst : List.of(true, false)) {
            var inv = inventoryRepo.create(
                    stationA.id(), "LendSvcKindAgainstPiece" + kindFirst, InventoryType.INTERNAL, false, false);
            int kind = artRepo.create(inv.id(), "Steckleiter", "", 0).id();
            var pieces = new ArrayList<Integer>();
            for (int index = 1; index <= 3; index++) {
                pieces.add(inventoryRepo
                        .createItem(inv.id(), "KP-" + kindFirst + index, "Leiter " + index, null, null)
                        .id());
            }
            artRepo.setArt(kind, pieces);
            LocalDate first = LocalDate.now().plusDays(kindFirst ? 60 : 70);
            int whole = requestBetween(first, first.plusDays(1));
            int wholeLine = lendingRepo
                    .addRequestItem(whole, inv.id(), null, kind, 3, null)
                    .id();
            int chosen = requestBetween(first, first.plusDays(1));
            int chosenLine = lendingRepo
                    .addRequestItem(chosen, inv.id(), pieces.get(1), null, 1, null)
                    .id();

            for (int request : kindFirst ? List.of(whole, chosen) : List.of(chosen, whole)) {
                service.approveRequest(request, stationA.id());
            }

            var wholeAssigned = lendingRepo.findAssignedItems(wholeLine);
            var chosenAssigned = lendingRepo.findAssignedItems(chosenLine);
            var all = new ArrayList<>(wholeAssigned);
            all.addAll(chosenAssigned);
            assertEquals(all.size(), new HashSet<>(all).size(), "no piece is assigned twice");
            if (kindFirst) {
                assertEquals(3, wholeAssigned.size());
                assertTrue(chosenAssigned.isEmpty(), "the chosen piece is already spoken for");
            } else {
                assertEquals(List.of(pieces.get(1)), chosenAssigned);
                assertEquals(2, wholeAssigned.size(), "the whole kind is left one short");
            }
            for (int request : List.of(whole, chosen)) {
                lendingRepo.updateRequestStatus(request, LendingStatus.CLOSED);
            }
        }
    }

    /** A line naming one free piece is filled with it when the request is approved. */
    @Test
    @Order(616)
    void aNamedPieceIsFilledOnApproval() {
        var inv = inventoryRepo.create(stationA.id(), "LendSvcNamedFill", InventoryType.INTERNAL, false);
        var ladder = inventoryRepo.createItem(inv.id(), "NF-001", "Leiter", null, null);
        int request =
                requestBetween(LocalDate.now().plusDays(30), LocalDate.now().plusDays(31));
        int line = lendingRepo
                .addRequestItem(request, inv.id(), ladder.id(), null, 1, null)
                .id();

        assertTrue(service.approveRequest(request, stationA.id()));

        assertEquals(ladder.id(), assignedItemOf(request, line));
        lendingRepo.updateRequestStatus(request, LendingStatus.CLOSED);
    }

    /**
     * The picker of a request offers what is free on that request's days: not a piece another loan
     * holds then, not a piece blocked then; and a blocked piece is refused by hand as well.
     */
    @Test
    @Order(617)
    void thePickerReadsTheRequestsOwnDays() {
        var inv = inventoryRepo.create(stationA.id(), "LendSvcPickerDays", InventoryType.INTERNAL, false);
        var held = inventoryRepo.createItem(inv.id(), "PD-001", "Gehalten", null, null);
        var blocked = inventoryRepo.createItem(inv.id(), "PD-002", "Gesperrt", null, null);
        var free = inventoryRepo.createItem(inv.id(), "PD-003", "Frei", null, null);
        LocalDate first = LocalDate.now().plusDays(40);
        int other = requestBetween(first, first.plusDays(2));
        lendingRepo.assignItem(
                lendingRepo.addRequestItem(other, inv.id(), null, null, 1, null).id(), held.id());
        lendingRepo.updateRequestStatus(other, LendingStatus.APPROVED);
        var block = service.createBlock(
                stationA.id(),
                new LoanService.BlockTarget(null, null, List.of(blocked.id()), null),
                first,
                first,
                "Prüfung");
        int request = requestBetween(first, first.plusDays(1));
        lendingRepo.updateRequestStatus(request, LendingStatus.APPROVED);
        var line = lendingRepo.addRequestItem(request, inv.id(), null, null, 2, null);

        var offered = service.findAssignableItems(stationA.id(), line).stream()
                .map(InventoryItem::id)
                .toList();

        assertEquals(List.of(free.id()), offered);
        assertEquals(
                FederationRefusal.LENDING_PIECE_BLOCKED,
                assertThrows(
                                RefusalResponse.class,
                                () -> service.assignItem(request, line.id(), blocked.id(), stationA.id()))
                        .refusal());
        service.deleteBlock(block.id(), stationA.id());
        for (int loan : List.of(other, request)) lendingRepo.updateRequestStatus(loan, LendingStatus.CLOSED);
    }

    /** The inventories station A offers station B by its share policy, which is what the catalog starts from. */
    private static List<Integer> offeredToB(@Nullable String query) {
        return service
                .offeredStock(stationA.id(), shareService.policyFor(stationA.id(), stationB.uid()), null, query)
                .stream()
                .map(stock -> stock.inventory().id())
                .toList();
    }

    /** The pieces of one inventory station A offers station B. */
    private static List<Integer> offeredPiecesToB(int inventoryId) {
        return service
                .offeredStock(stationA.id(), shareService.policyFor(stationA.id(), stationB.uid()), inventoryId, null)
                .stream()
                .flatMap(stock -> stock.pieces().stream())
                .map(InventoryItem::id)
                .toList();
    }

    /**
     * A kind brings its inventory along, chosen pieces bring theirs, and a block of a number of pieces is
     * listed with how many there are to hold back now.
     */
    @Test
    @Order(620)
    void aBlockTakesItsInventoryFromAKindOrItsPieces() {
        var inv = inventoryRepo.create(stationA.id(), "LendSvcBlockScope", InventoryType.INTERNAL, false, false);
        var kind = artRepo.create(inv.id(), "LendSvcBlockKind", "", 0);
        var first = inventoryRepo.createItem(inv.id(), "BS-001", "Catan", null, kind.id(), null, null, null);
        var second = inventoryRepo.createItem(inv.id(), "BS-002", "Uno", null, null);
        LocalDate day = LocalDate.now().plusDays(60);

        var kindBlock = service.createBlock(
                stationA.id(), new LoanService.BlockTarget(null, kind.id(), List.of(), 3), day, day, "Turnier");
        assertEquals(inv.id(), kindBlock.inventoryId());
        assertEquals(BlockScope.KIND, kindBlock.scope());
        var pieceBlock = service.createBlock(
                stationA.id(),
                new LoanService.BlockTarget(null, null, List.of(first.id(), second.id(), first.id()), null),
                day,
                day,
                "Lager");
        assertEquals(inv.id(), pieceBlock.inventoryId());
        assertEquals(List.of(first.id(), second.id()), pieceBlock.itemIds());
        assertEquals(BlockScope.PIECES, pieceBlock.scope());

        var listing = service.findBlocks(stationA.id()).stream()
                .filter(entry -> entry.block().id() == kindBlock.id())
                .findFirst()
                .orElseThrow();
        assertEquals(1, listing.stock());
        assertEquals(List.of(), listing.pieces());
        assertEquals(
                List.of("Catan", "Uno"),
                service.findBlocks(stationA.id()).stream()
                        .filter(entry -> entry.block().id() == pieceBlock.id())
                        .findFirst()
                        .orElseThrow()
                        .pieces()
                        .stream()
                        .map(piece -> piece.name())
                        .toList());
        assertNull(service.findBlocks(stationA.id()).stream()
                .filter(entry -> entry.block().id() == pieceBlock.id())
                .findFirst()
                .orElseThrow()
                .stock());

        inventoryRepo.deleteItem(first.id());
        assertEquals(
                List.of(second.id()),
                lendingRepo.findBlock(pieceBlock.id()).orElseThrow().itemIds());
        inventoryRepo.deleteItem(second.id());
        assertTrue(lendingRepo.findBlock(pieceBlock.id()).isEmpty());
        service.deleteBlock(kindBlock.id(), stationA.id());
        inventoryRepo.delete(inv.id());
    }

    /** A block naming what does not fit together, or another station's gear, is refused and nothing is written. */
    @Test
    @Order(621)
    void aBlockThatDoesNotFitIsRefused() {
        var inv = inventoryRepo.create(stationA.id(), "LendSvcBlockRefused", InventoryType.INTERNAL, false, false);
        var other = inventoryRepo.create(stationA.id(), "LendSvcBlockOther", InventoryType.INTERNAL, false, false);
        var foreign = inventoryRepo.create(stationB.id(), "LendSvcBlockForeign", InventoryType.INTERNAL, false);
        var kind = artRepo.create(inv.id(), "LendSvcRefusedKind", "", 0);
        var piece = inventoryRepo.createItem(inv.id(), "BR-001", "Catan", null, null);
        var otherPiece = inventoryRepo.createItem(other.id(), "BR-002", "Uno", null, null);
        var foreignKind = artRepo.create(foreign.id(), "LendSvcForeignKind", "", 0);
        var foreignPiece = inventoryRepo.createItem(foreign.id(), "BR-003", "Twister", null, null);
        var secondForeign =
                inventoryRepo.create(stationB.id(), "LendSvcBlockForeignTwo", InventoryType.INTERNAL, false, false);
        var secondForeignPiece = inventoryRepo.createItem(secondForeign.id(), "BR-004", "Memory", null, null);
        int before = service.findBlocks(stationA.id()).size();

        assertRefused(
                FederationRefusal.LENDING_BLOCK_COUNT_NOT_HERE, new LoanService.BlockTarget(null, null, List.of(), 2));
        assertRefused(
                FederationRefusal.LENDING_BLOCK_COUNT_NOT_HERE,
                new LoanService.BlockTarget(null, null, List.of(piece.id()), 1));
        assertRefused(
                FederationRefusal.LENDING_BLOCK_COUNT_TOO_SMALL,
                new LoanService.BlockTarget(inv.id(), null, List.of(), 0));
        assertRefused(
                FederationRefusal.LENDING_BLOCK_TARGET_NOT_HERE,
                new LoanService.BlockTarget(foreign.id(), null, List.of(), null));
        assertRefused(
                FederationRefusal.LENDING_BLOCK_TARGET_NOT_HERE,
                new LoanService.BlockTarget(other.id(), kind.id(), List.of(), null));
        assertRefused(
                FederationRefusal.LENDING_BLOCK_TARGET_NOT_HERE,
                new LoanService.BlockTarget(other.id(), null, List.of(piece.id()), null));
        assertRefused(
                FederationRefusal.LENDING_BLOCK_SCOPE_MIXED,
                new LoanService.BlockTarget(null, kind.id(), List.of(piece.id()), null));
        assertRefused(
                FederationRefusal.LENDING_BLOCK_SCOPE_MIXED,
                new LoanService.BlockTarget(null, null, List.of(piece.id(), otherPiece.id()), null));
        assertRefused(
                FederationRefusal.LENDING_BLOCK_TARGET_NOT_HERE,
                new LoanService.BlockTarget(null, foreignKind.id(), List.of(), null));
        assertRefused(
                FederationRefusal.LENDING_BLOCK_TARGET_NOT_HERE,
                new LoanService.BlockTarget(null, null, List.of(foreignPiece.id()), null));
        assertRefused(
                FederationRefusal.LENDING_BLOCK_TARGET_NOT_HERE,
                new LoanService.BlockTarget(null, Integer.MAX_VALUE, List.of(), null));
        assertRefused(
                FederationRefusal.LENDING_BLOCK_TARGET_NOT_HERE,
                new LoanService.BlockTarget(null, null, List.of(Integer.MAX_VALUE), null));
        assertRefused(
                FederationRefusal.LENDING_BLOCK_TARGET_NOT_HERE,
                new LoanService.BlockTarget(null, null, List.of(foreignPiece.id(), secondForeignPiece.id()), null));
        assertEquals(before, service.findBlocks(stationA.id()).size());
        inventoryRepo.delete(secondForeign.id());

        inventoryRepo.delete(inv.id());
        inventoryRepo.delete(other.id());
        inventoryRepo.delete(foreign.id());
    }

    private static void assertRefused(FederationRefusal expected, LoanService.BlockTarget target) {
        LocalDate day = LocalDate.now().plusDays(61);
        var refused =
                assertThrows(RefusalResponse.class, () -> service.createBlock(stationA.id(), target, day, day, "Nein"));
        assertEquals(expected, refused.refusal());
    }
}
