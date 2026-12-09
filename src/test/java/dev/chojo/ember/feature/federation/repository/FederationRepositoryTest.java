/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federation.repository;

import dev.chojo.ember.feature.account.entity.Account;
import dev.chojo.ember.feature.federation.entity.CapabilityType;
import dev.chojo.ember.feature.federation.entity.ChangeType;
import dev.chojo.ember.feature.federation.entity.ContentType;
import dev.chojo.ember.feature.federation.entity.Direction;
import dev.chojo.ember.feature.federation.entity.FederationContract;
import dev.chojo.ember.feature.federation.entity.FederationPartner;
import dev.chojo.ember.feature.federation.entity.ShareScope;
import dev.chojo.ember.feature.knowledgebase.entity.KbFileType;
import dev.chojo.ember.feature.knowledgebase.repository.KnowledgeBaseRepository;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.protocol.repository.TestProtocolRepository;
import dev.chojo.ember.feature.quiz.entity.CatalogMetadata;
import dev.chojo.ember.feature.quiz.repository.QuizCatalogRepository;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class FederationRepositoryTest extends RepositoryTestBase {

    private static FederationRepository federationRepo;

    private static Station stationA;
    private static Station stationB;
    private static Station stationC;
    private static Account account;
    private static int partnerId;
    private static int kbFileId;
    private static int quizCatalogId;
    private static int protocolId;
    private static int kbShareId;
    private static int quizShareId;
    private static int protocolShareId;

    @BeforeAll
    static void setup() {
        federationRepo = new FederationRepository();
        KnowledgeBaseRepository kbRepo = new KnowledgeBaseRepository();
        QuizCatalogRepository quizCatalogRepo = new QuizCatalogRepository();
        TestProtocolRepository protocolRepo = new TestProtocolRepository();

        stationA = stationRepo.create("FedRepoTestStationA");
        stationB = stationRepo.create("FedRepoTestStationB");
        stationC = stationRepo.create("FedRepoTestStationC");

        account = accountRepo.create("fedrepo@test.com", "Fed", "Tester");
        StationMember member = stationMemberRepo.create(stationA.id(), account.id());

        var folder = kbRepo.createFolder(stationA.id(), null, "FedFolder", "Test folder", member.id());
        var file = kbRepo.createFile(
                stationA.id(), folder.id(), "FedFile", "Test file", KbFileType.MARKDOWN, null, 0, null, member.id());
        kbFileId = file.id();

        var catalog = quizCatalogRepo.create(
                stationA.id(), "FedCatalog", "Test catalog", false, CatalogMetadata.none(), null);
        quizCatalogId = catalog.id();

        var protocol = protocolRepo.createProtocol(stationA.id(), "FedProtocol", "Test protocol", 70);
        protocolId = protocol.id();
    }

    @AfterAll
    static void cleanup() {
        stationRepo.delete(stationA.id());
        stationRepo.delete(stationB.id());
        stationRepo.delete(stationC.id());
        accountRepo.delete(account.id());
    }

    @Test
    @Order(1)
    void createPartner() {
        var partner =
                federationRepo.createPartner(stationA.id(), stationB.uid(), "EMBER-TEST-CODE", "publicKeyA", null);
        assertNotNull(partner);
        assertTrue(partner.id() > 0);
        assertEquals(stationA.id(), partner.stationId());
        assertEquals(stationB.uid(), partner.partnerStationId());
        assertEquals("EMBER-TEST-CODE", partner.inviteCode());
        assertEquals("publicKeyA", partner.publicKey());
        assertEquals(FederationPartner.FederationStatus.PENDING, partner.status());
        assertNull(partner.remoteHost());
        assertFalse(partner.isRemote());
        assertTrue(partner.direct());
        partnerId = partner.id();
    }

    @Test
    @Order(2)
    void findPartnerById() {
        var found = federationRepo.findPartnerById(partnerId);
        assertTrue(found.isPresent());
        assertEquals(partnerId, found.get().id());
    }

    @Test
    @Order(3)
    void findPartnersByStation() {
        var partners = federationRepo.findPartners(stationA.id());
        assertFalse(partners.isEmpty());
        assertTrue(partners.stream().anyMatch(p -> p.id() == partnerId));
    }

    @Test
    @Order(4)
    void findByInviteCode() {
        var found = federationRepo.findByInviteCode("EMBER-TEST-CODE");
        assertTrue(found.isPresent());
        assertEquals(partnerId, found.get().id());
    }

    @Test
    @Order(5)
    void findByInviteCodeNotFound() {
        var found = federationRepo.findByInviteCode("EMBER-XXXX-ZZZZ");
        assertTrue(found.isEmpty());
    }

    @Test
    @Order(6)
    void activatePartnerSetsPublicKeyAndClearsInviteCode() {
        assertTrue(federationRepo.activatePartner(partnerId, "partnerPublicKeyB"));

        var activated = federationRepo.findPartnerById(partnerId).orElseThrow();
        assertEquals(FederationPartner.FederationStatus.ACTIVE, activated.status());
        assertEquals("partnerPublicKeyB", activated.partnerPublicKey());
        assertNull(activated.inviteCode());
    }

    @Test
    @Order(7)
    void updatePartnerStatus() {
        assertTrue(federationRepo.updatePartnerStatus(partnerId, FederationPartner.FederationStatus.SUSPENDED));
        var suspended = federationRepo.findPartnerById(partnerId).orElseThrow();
        assertEquals(FederationPartner.FederationStatus.SUSPENDED, suspended.status());

        assertTrue(federationRepo.updatePartnerStatus(partnerId, FederationPartner.FederationStatus.ACTIVE));
    }

    @Test
    @Order(8)
    void findPartnerByRemoteStationUid() {
        var found = federationRepo.findPartnerByRemoteStationUid(stationB.uid());
        assertTrue(found.isPresent());
        assertEquals(partnerId, found.get().id());
    }

    @Test
    @Order(10)
    void upsertAndFindCapabilities() {
        federationRepo.upsertCapability(partnerId, CapabilityType.KB_SHARE, Direction.IMPORT, true);
        federationRepo.upsertCapability(partnerId, CapabilityType.KB_SHARE, Direction.EXPORT, false);
        federationRepo.upsertCapability(partnerId, CapabilityType.QUIZ_SHARE, Direction.IMPORT, true);

        var caps = federationRepo.findCapabilities(partnerId);
        assertEquals(3, caps.size());
        assertTrue(caps.stream()
                .anyMatch(c -> c.capability().equals(CapabilityType.KB_SHARE)
                        && c.direction().equals(Direction.IMPORT)
                        && c.enabled()));
        assertTrue(caps.stream()
                .anyMatch(c -> c.capability().equals(CapabilityType.KB_SHARE)
                        && c.direction().equals(Direction.EXPORT)
                        && !c.enabled()));
    }

    @Test
    @Order(11)
    void upsertCapabilityUpdatesExisting() {
        federationRepo.upsertCapability(partnerId, CapabilityType.KB_SHARE, Direction.EXPORT, true);
        var caps = federationRepo.findCapabilities(partnerId);
        assertTrue(caps.stream()
                .anyMatch(c -> c.capability().equals(CapabilityType.KB_SHARE)
                        && c.direction().equals(Direction.EXPORT)
                        && c.enabled()));
    }

    @Test
    @Order(20)
    void createAndFindKbShare() {
        var share = federationRepo.createKbShare(stationA.id(), kbFileId, null, ShareScope.ALL_PARTNERS);
        assertNotNull(share);
        assertTrue(share.id() > 0);
        assertEquals(kbFileId, share.fileId());
        assertNull(share.folderId());
        kbShareId = share.id();

        var shares = federationRepo.findKbShares(stationA.id());
        assertFalse(shares.isEmpty());
        assertTrue(shares.stream().anyMatch(s -> s.id() == kbShareId));
    }

    @Test
    @Order(21)
    void deleteKbShare() {
        assertTrue(federationRepo.deleteKbShare(kbShareId, stationA.id()));
        var shares = federationRepo.findKbShares(stationA.id());
        assertTrue(shares.stream().noneMatch(s -> s.id() == kbShareId));
    }

    @Test
    @Order(30)
    void createAndFindQuizShare() {
        var share = federationRepo.createQuizShare(stationA.id(), quizCatalogId, ShareScope.ALL_PARTNERS);
        assertNotNull(share);
        assertTrue(share.id() > 0);
        assertEquals(quizCatalogId, share.catalogId());
        quizShareId = share.id();

        var shares = federationRepo.findQuizShares(stationA.id());
        assertFalse(shares.isEmpty());
        assertTrue(shares.stream().anyMatch(s -> s.id() == quizShareId));
    }

    @Test
    @Order(31)
    void deleteQuizShare() {
        assertTrue(federationRepo.deleteQuizShare(quizShareId, stationA.id()));
        var shares = federationRepo.findQuizShares(stationA.id());
        assertTrue(shares.stream().noneMatch(s -> s.id() == quizShareId));
    }

    @Test
    @Order(40)
    void createAndFindProtocolShare() {
        var share = federationRepo.createProtocolShare(stationA.id(), protocolId, ShareScope.ALL_PARTNERS);
        assertNotNull(share);
        assertTrue(share.id() > 0);
        assertEquals(protocolId, share.protocolId());
        protocolShareId = share.id();

        var shares = federationRepo.findProtocolShares(stationA.id());
        assertFalse(shares.isEmpty());
        assertTrue(shares.stream().anyMatch(s -> s.id() == protocolShareId));
    }

    @Test
    @Order(41)
    void deleteProtocolShare() {
        assertTrue(federationRepo.deleteProtocolShare(protocolShareId, stationA.id()));
        var shares = federationRepo.findProtocolShares(stationA.id());
        assertTrue(shares.stream().noneMatch(s -> s.id() == protocolShareId));
    }

    @Test
    @Order(50)
    void upsertAndFindMetadataCache() {
        federationRepo.upsertMetadataCache(partnerId, ContentType.KB, 100, "Test File", "A description");
        federationRepo.upsertMetadataCache(partnerId, ContentType.KB, 101, "Another File", "Another desc");

        var cached = federationRepo.findCachedMetadata(partnerId, ContentType.KB);
        assertEquals(2, cached.size());
        assertTrue(
                cached.stream().anyMatch(c -> c.remoteId() == 100 && c.title().equals("Test File")));
        assertTrue(
                cached.stream().anyMatch(c -> c.remoteId() == 101 && c.title().equals("Another File")));
    }

    @Test
    @Order(51)
    void upsertMetadataCacheUpdatesExisting() {
        federationRepo.upsertMetadataCache(partnerId, ContentType.KB, 100, "Updated Title", "Updated desc");
        var cached = federationRepo.findCachedMetadata(partnerId, ContentType.KB);
        assertTrue(
                cached.stream().anyMatch(c -> c.remoteId() == 100 && c.title().equals("Updated Title")));
    }

    @Test
    @Order(52)
    void clearMetadataCache() {
        federationRepo.clearMetadataCache(partnerId);
        var cached = federationRepo.findCachedMetadata(partnerId, ContentType.KB);
        assertTrue(cached.isEmpty());
    }

    @Test
    @Order(60)
    void logAndFindChanges() {
        Instant before = Instant.EPOCH;
        federationRepo.logChange(stationA.id(), ContentType.KB, 1, ChangeType.CREATED);
        federationRepo.logChange(stationA.id(), ContentType.QUIZ, 2, ChangeType.UPDATED);

        var changes = federationRepo.findChangesSince(stationA.id(), before);
        assertTrue(changes.size() >= 2, "Expected at least 2 changes, got " + changes.size() + ": " + changes);
        assertTrue(
                changes.stream()
                        .anyMatch(c -> c.contentType() == ContentType.KB && c.changeType() == ChangeType.CREATED),
                "No KB/CREATED entry found in: " + changes);
        assertTrue(
                changes.stream()
                        .anyMatch(c -> c.contentType() == ContentType.QUIZ && c.changeType() == ChangeType.UPDATED),
                "No QUIZ/UPDATED entry found in: " + changes);
    }

    @Test
    @Order(61)
    void findChangesSinceFiltersOldEntries() {
        Instant afterAll = Instant.now().plusSeconds(60);
        var changes = federationRepo.findChangesSince(stationA.id(), afterAll);
        assertTrue(changes.isEmpty());
    }

    @Test
    @Order(70)
    void setAndGetWebhookUrl() {
        federationRepo.setWebhookUrl(partnerId, "https://example.com/webhook");
        assertEquals("https://example.com/webhook", federationRepo.getWebhookUrl(partnerId));
    }

    @Test
    @Order(71)
    void createPartnerWithRemoteHost() {
        var remote = federationRepo.createPartner(
                stationA.id(), stationC.uid(), "EMBER-REMOTE-CODE", "publicKeyRemote", "https://remote.example.com");
        assertNotNull(remote);
        assertEquals("https://remote.example.com", remote.remoteHost());
        assertTrue(remote.isRemote());
        federationRepo.deletePartner(remote.id());
    }

    /**
     * The row a cross-instance handshake produces is finished as it is written: active, both keys in
     * place, the partner's name carried over because that station is in another instance's database.
     */
    @Test
    @Order(715)
    void createRemotePartner() {
        var contract = new FederationContract("core-hash", Map.of("KB_SHARE", "kb-hash"));

        var remote = federationRepo.createRemotePartner(
                stationA.id(),
                stationC.uid(),
                "ourKey",
                "theirKey",
                "https://elsewhere.example.com",
                "Wache Anderswo",
                contract);

        assertEquals(FederationPartner.FederationStatus.ACTIVE, remote.status());
        assertEquals("ourKey", remote.publicKey());
        assertEquals("theirKey", remote.partnerPublicKey());
        assertEquals("https://elsewhere.example.com", remote.remoteHost());
        assertEquals("Wache Anderswo", remote.partnerStationName());
        assertEquals("core-hash", remote.federationContract().core());
        federationRepo.deletePartner(remote.id());
    }

    /**
     * A pair made a second time overwrites the first: one side ending the connection leaves the other
     * side's row behind, and a fresh code is the two of them starting over.
     */
    @Test
    @Order(716)
    void createRemotePartnerReplacesAnEarlierOne() {
        var first = federationRepo.createRemotePartner(
                stationA.id(), stationC.uid(), "oldKey", "oldTheirs", "https://old.example.com", "Alt", null);

        var second = federationRepo.createRemotePartner(
                stationA.id(),
                stationC.uid(),
                "newKey",
                "newTheirs",
                "https://new.example.com",
                "Neu",
                new FederationContract("fresh", Map.of()));

        assertEquals(first.id(), second.id());
        assertEquals("newKey", second.publicKey());
        assertEquals("https://new.example.com", second.remoteHost());
        assertEquals("Neu", second.partnerStationName());
        assertEquals("fresh", second.federationContract().core());
        federationRepo.deletePartner(second.id());
    }

    /**
     * A pair a group made is no pair the station made itself: with a station here it starts active, with a
     * station elsewhere it waits until that station answers under the key the roster carried.
     */
    @Test
    @Order(717)
    void createGroupPartner() {
        var local = federationRepo
                .createGroupPartner(stationA.id(), stationC.uid(), null, null, null, "Wache C")
                .orElseThrow();
        var remoteUid = UUID.randomUUID();
        var remote = federationRepo
                .createGroupPartner(
                        stationA.id(), remoteUid, "ourKey", "theirKey", "https://elsewhere.example.com", "Fern")
                .orElseThrow();

        assertEquals(FederationPartner.FederationStatus.ACTIVE, local.status());
        assertFalse(local.direct());
        assertFalse(local.clusterManaged());
        assertEquals(FederationPartner.FederationStatus.PENDING, remote.status());
        assertFalse(remote.direct());
        assertEquals("theirKey", remote.partnerPublicKey());
        assertTrue(federationRepo
                .createGroupPartner(stationA.id(), stationC.uid(), null, null, null, "Wache C")
                .isEmpty());
        federationRepo.deletePartner(local.id());
        federationRepo.deletePartner(remote.id());
    }

    /**
     * A station that pairs with a member of its group by its own code makes the pair its own, so it outlives
     * the group.
     */
    @Test
    @Order(718)
    void aHandshakeOverAGroupPairMakesItDirect() {
        var remoteUid = UUID.randomUUID();
        var group = federationRepo
                .createGroupPartner(
                        stationA.id(), remoteUid, "ourKey", "theirKey", "https://elsewhere.example.com", "Fern")
                .orElseThrow();

        var paired = federationRepo.createRemotePartner(
                stationA.id(), remoteUid, "ourKey", "theirKey", "https://elsewhere.example.com", "Fern", null);

        assertEquals(group.id(), paired.id());
        assertTrue(paired.direct());
        assertEquals(FederationPartner.FederationStatus.ACTIVE, paired.status());
        federationRepo.deletePartner(paired.id());
    }

    /**
     * A cluster taking over a pair a group made marks it as the cluster's, and lets go of it again for the
     * group to keep.
     */
    @Test
    @Order(719)
    void aClusterTakesOverAGroupPairAndLetsGo() {
        var group = federationRepo
                .createGroupPartner(stationA.id(), stationC.uid(), null, null, null, "Wache C")
                .orElseThrow();
        federationRepo.updatePartnerStatus(group.id(), FederationPartner.FederationStatus.SUSPENDED);

        assertTrue(federationRepo
                .createClusterPartner(stationA.id(), stationC.uid(), false)
                .isEmpty());
        var mesh = federationRepo.findPartnerById(group.id()).orElseThrow();
        assertTrue(mesh.clusterManaged());
        assertEquals(FederationPartner.FederationStatus.SUSPENDED, mesh.status());

        federationRepo.releaseClusterHold(group.id());
        var home = federationRepo
                .createClusterPartner(stationA.id(), stationC.uid(), true)
                .orElseThrow();
        assertTrue(home.clusterHome());
        assertEquals(FederationPartner.FederationStatus.ACTIVE, home.status());
        assertFalse(federationRepo.groupHeld(group.id()));

        federationRepo.releaseClusterHold(group.id());
        var released = federationRepo.findPartnerById(group.id()).orElseThrow();
        assertFalse(released.clusterManaged());
        assertFalse(released.clusterHome());
        federationRepo.deletePartner(group.id());
    }

    @Test
    @Order(72)
    void updateRemoteHost() {
        assertTrue(federationRepo.updateRemoteHost(partnerId, "https://new-host.example.com"));
        var updated = federationRepo.findPartnerById(partnerId).orElseThrow();
        assertEquals("https://new-host.example.com", updated.remoteHost());
        assertTrue(updated.isRemote());

        assertTrue(federationRepo.updateRemoteHost(partnerId, null));
        var reset = federationRepo.findPartnerById(partnerId).orElseThrow();
        assertNull(reset.remoteHost());
        assertFalse(reset.isRemote());
    }

    @Test
    @Order(73)
    void updateRemoteHostForPartnerStation() {
        var extra =
                federationRepo.createPartner(stationC.id(), stationB.uid(), "EMBER-EXTRA-CODE", "pubKeyExtra", null);

        federationRepo.updateRemoteHostForPartnerStation(stationB.uid(), "https://moved.example.com");

        var main = federationRepo.findPartnerById(partnerId).orElseThrow();
        assertEquals("https://moved.example.com", main.remoteHost());

        var extraUpdated = federationRepo.findPartnerById(extra.id()).orElseThrow();
        assertEquals("https://moved.example.com", extraUpdated.remoteHost());

        federationRepo.updateRemoteHostForPartnerStation(stationB.uid(), null);
        federationRepo.deletePartner(extra.id());
    }

    @Test
    @Order(80)
    void countPendingRequestsNone() {
        int count = federationRepo.countPendingRequests(stationA.uid());
        assertEquals(0, count);
    }

    @Test
    @Order(81)
    void countPendingRequestsWithPending() {
        var pending =
                federationRepo.createPartner(stationC.id(), stationA.uid(), "EMBER-PEND-CODE", "pubKeyPending", null);
        int count = federationRepo.countPendingRequests(stationA.uid());
        assertEquals(1, count);
        federationRepo.deletePartner(pending.id());
    }

    @Test
    @Order(50)
    void findAllActiveRemotePartnersEmpty() {
        var remote = federationRepo.findAllActiveRemotePartners();
        assertTrue(remote.isEmpty());
    }

    @Test
    @Order(51)
    void newPartnerHasNoContractVector() {
        assertNull(federationRepo.findPartnerById(partnerId).orElseThrow().federationContract());
    }

    @Test
    @Order(60)
    void findActivePartnerSummaries() {
        var summaries = federationRepo.findActivePartnerSummaries(stationA.id());
        assertFalse(summaries.isEmpty());
        var summary = summaries.stream()
                .filter(s -> s.uid().equals(stationB.uid()))
                .findFirst()
                .orElseThrow();
        assertNotNull(summary.name());
        assertNull(summary.distanceKm(), "Stations without coordinates should report null distance");
    }

    @Test
    @Order(61)
    void findPartnerByStationAndRemoteUid() {
        var found = federationRepo.findPartnerByStationAndRemoteUid(stationA.id(), stationB.uid());
        assertTrue(found.isPresent());
        assertEquals(partnerId, found.get().id());
        assertTrue(federationRepo
                .findPartnerByStationAndRemoteUid(stationA.id(), UUID.randomUUID())
                .isEmpty());
    }

    @Test
    @Order(62)
    void updateFederationContractAndLastSync() {
        var contract = new FederationContract("aaaabbbbccccdddd", Map.of("KB_SHARE", "1111222233334444"));
        federationRepo.updateFederationContract(partnerId, contract);
        assertEquals(
                contract,
                federationRepo.findPartnerById(partnerId).orElseThrow().federationContract());
        federationRepo.updateLastSyncAt(partnerId);
    }

    @Test
    @Order(99)
    void deletePartner() {
        assertTrue(federationRepo.deletePartner(partnerId));
        assertTrue(federationRepo.findPartnerById(partnerId).isEmpty());
    }
}
