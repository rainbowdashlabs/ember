/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federationgroup.service;

import dev.chojo.ember.api.refusal.FederationRefusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.conf.file.elements.Api;
import dev.chojo.ember.feature.discovery.entity.BlocklistKind;
import dev.chojo.ember.feature.discovery.entity.PeerSource;
import dev.chojo.ember.feature.discovery.repository.DiscoveryBlocklistRepository;
import dev.chojo.ember.feature.discovery.repository.DiscoveryPeerRepository;
import dev.chojo.ember.feature.federation.entity.CapabilityType;
import dev.chojo.ember.feature.federation.entity.Direction;
import dev.chojo.ember.feature.federation.entity.FederationCapability;
import dev.chojo.ember.feature.federation.entity.FederationPartner;
import dev.chojo.ember.feature.federation.repository.FederationRepository;
import dev.chojo.ember.feature.federation.service.FederationService;
import dev.chojo.ember.feature.federation.service.FederationSigningService;
import dev.chojo.ember.feature.federationgroup.entity.GroupJoinPolicy;
import dev.chojo.ember.feature.federationgroup.repository.FederationGroupRepository;
import dev.chojo.ember.feature.federationgroup.repository.GroupAdmissionRepository;
import dev.chojo.ember.feature.federationgroup.repository.GroupHandoverRepository;
import dev.chojo.ember.feature.federationgroup.repository.GroupMembershipRepository;
import dev.chojo.ember.feature.federationgroup.transport.GroupPairConfirmer;
import dev.chojo.ember.feature.federationgroup.transport.GroupRosterPush;
import dev.chojo.ember.feature.station.entity.DiscoveryVisibility;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.repository.RepositoryTestBase;
import dev.chojo.ember.util.TestFederationServices;
import dev.chojo.ember.util.TestStationKeys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import org.mockito.ArgumentCaptor;

import java.security.KeyPairGenerator;
import java.security.NoSuchAlgorithmException;
import java.util.Base64;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

/**
 * The pairs a group makes between its members' stations on this instance, and the rules they follow: made
 * with the group's features, kept where they stood before, gone across a "not paired" mark, to a blocked
 * instance or when a member leaves, never ended by a station while the group holds them, and kept when the
 * stations made them their own.
 */
class GroupPairingTest extends RepositoryTestBase {
    private static final AtomicInteger NAMES = new AtomicInteger();
    private static final FederationGroupRepository.Settings SETTINGS = new FederationGroupRepository.Settings(
            "Kreis", "", GroupJoinPolicy.REQUEST, DiscoveryVisibility.NONE, Set.of(CapabilityType.EVENT_SHARE));

    private final FederationRepository partners = new FederationRepository();
    private final FederationGroupRepository groups = new FederationGroupRepository();
    private final DiscoveryBlocklistRepository blocklist = new DiscoveryBlocklistRepository();
    private final GroupPairConfirmer confirmer = mock(GroupPairConfirmer.class);
    private FederationGroupService service;
    private FederationService federation;

    @BeforeEach
    void setup() {
        var signing = new FederationSigningService();
        service = new FederationGroupService(
                groups,
                new GroupMembershipRepository(),
                new GroupAdmissionRepository(),
                stationRepo,
                clusterRepo,
                new GroupSignatures(TestStationKeys.signer(), signing),
                mock(GroupRosterPush.class),
                GroupPairingFixture.over(stationRepo),
                confirmer,
                new GroupHandoverRepository(),
                mock(GroupNotices.class),
                mock(GroupLogoService.class),
                new Api());
        federation = TestFederationServices.of(partners, stationRepo);
    }

    private static Station station() {
        return stationRepo.create("Wache Paar " + NAMES.incrementAndGet());
    }

    private UUID groupOf(Station founder, Station... others) {
        var group = service.create(founder.id(), SETTINGS).group();
        for (Station other : others) join(group.uid(), founder, other);
        return group.uid();
    }

    private void join(UUID groupUid, Station manager, Station station) {
        var code =
                GroupCodes.parse(service.issueInvite(groupUid, manager.uid())).orElseThrow();
        service.joinByInvite(groupUid, code.token(), service.applicantHere(station.id(), groupUid, ""));
    }

    private Optional<FederationPartner> pair(Station from, Station to) {
        return partners.findPartnerByStationAndRemoteUid(from.id(), to.uid());
    }

    private boolean paired(Station one, Station other) {
        return pair(one, other).isPresent() && pair(other, one).isPresent();
    }

    private static void refused(FederationRefusal refusal, Executable call) {
        assertEquals(refusal, assertThrows(RefusalResponse.class, call).refusal());
    }

    @Test
    void everyTwoMembersHerePairWithTheGroupsFeatures() {
        var a = station();
        var b = station();
        var c = station();
        var groupUid = groupOf(a, b, c);

        assertTrue(paired(a, b) && paired(a, c) && paired(b, c));
        var ab = pair(a, b).orElseThrow();
        assertEquals(FederationPartner.FederationStatus.ACTIVE, ab.status());
        assertFalse(ab.direct());
        assertEquals(
                List.of(groupUid),
                groups.findHolding(ab.id()).stream().map(g -> g.uid()).toList());
        var on = partners.findCapabilities(ab.id()).stream()
                .filter(FederationCapability::enabled)
                .map(capability -> capability.capability() + "/" + capability.direction())
                .sorted()
                .toList();
        assertEquals(List.of("EVENT_SHARE/EXPORT", "EVENT_SHARE/IMPORT"), on);
    }

    @Test
    void aPairThatWasThereKeepsWhatItHadAndOutlivesTheGroup() {
        var a = station();
        var b = station();
        var c = station();
        var own = federation.acceptInvite(b.id(), a.id(), federation.ensureStationKey(a.id()), null, null);
        partners.upsertCapability(own.id(), CapabilityType.KB_SHARE, Direction.EXPORT, false);
        var groupUid = groupOf(a, b, c);

        var held = pair(a, b).orElseThrow();
        assertEquals(own.id(), held.id());
        assertTrue(held.direct());
        assertEquals(1, groups.findHolding(held.id()).size());
        assertFalse(partners.findCapabilities(held.id()).stream()
                .filter(capability -> capability.capability() == CapabilityType.KB_SHARE
                        && capability.direction() == Direction.EXPORT)
                .findFirst()
                .orElseThrow()
                .enabled());

        service.leave(groupUid, b.uid());

        assertTrue(paired(a, b), "the stations made it themselves");
        assertTrue(groups.findHolding(held.id()).isEmpty());
        assertFalse(paired(b, c), "only the group held these");
        assertTrue(paired(a, c));
    }

    @Test
    void aNotPairedMarkEndsThePairBothWaysAndTakingItBackMakesItAgain() {
        var a = station();
        var b = station();
        var groupUid = groupOf(a, b);

        service.setExcluded(groupUid, b.uid(), a.uid(), true);
        assertTrue(pair(a, b).isEmpty() && pair(b, a).isEmpty());

        service.setExcluded(groupUid, b.uid(), a.uid(), false);
        assertTrue(paired(a, b));
    }

    @Test
    void dissolvingEndsOnlyWhatTheGroupAloneHeld() {
        var a = station();
        var b = station();
        var c = station();
        var first = groupOf(a, b, c);
        var second = groupOf(a, b);
        var ab = pair(a, b).orElseThrow();
        assertEquals(2, groups.findHolding(ab.id()).size());

        service.dissolve(first, a.uid());

        assertTrue(paired(a, b), "the second group still holds it");
        assertFalse(paired(a, c));
        assertFalse(paired(b, c));
        service.dissolve(second, a.uid());
        assertFalse(paired(a, b));
    }

    @Test
    void aStationCannotEndAGroupPairButMayPauseItOrMakeItItsOwn() {
        var a = station();
        var b = station();
        var groupUid = groupOf(a, b);
        var ab = pair(a, b).orElseThrow();

        refused(FederationRefusal.FEDERATION_GROUP_PARTNER_NOT_DELETABLE, () -> federation.endFederation(ab.id()));
        assertTrue(federation.suspendPartner(ab.id()));
        assertEquals(
                FederationPartner.FederationStatus.SUSPENDED,
                pair(a, b).orElseThrow().status());

        federation.acceptInvite(b.id(), a.id(), federation.ensureStationKey(a.id()), null, null);
        assertTrue(pair(a, b).orElseThrow().direct());
        assertTrue(pair(b, a).orElseThrow().direct());

        service.leave(groupUid, b.uid());
        assertTrue(paired(a, b));
    }

    @Test
    void aRequestStillWaitingBetweenTwoMembersBecomesTheirActiveGroupPair() {
        var a = station();
        var b = station();
        var request = federation.createPairRequest(a.id(), b.id());
        assertEquals(FederationPartner.FederationStatus.PENDING, request.status());

        groupOf(a, b);

        var ab = pair(a, b).orElseThrow();
        assertEquals(request.id(), ab.id());
        assertEquals(FederationPartner.FederationStatus.ACTIVE, ab.status());
        assertTrue(partners.findCapabilities(ab.id()).stream()
                .anyMatch(capability -> capability.capability() == CapabilityType.EVENT_SHARE && capability.enabled()));
        assertTrue(federation.findPendingRequests(b.id()).isEmpty());
    }

    @Test
    void anInviteBetweenTwoMembersMakesTheGroupPairTheirOwn() {
        var a = station();
        var b = station();
        var groupUid = groupOf(a, b);

        var outcome = federation.enterPairingCode(a.id(), federation.generateStationInvite(b.id(), b.uid()));

        assertTrue(outcome instanceof FederationService.CodeOutcome.Partnered, "was " + outcome);
        assertTrue(pair(a, b).orElseThrow().direct());
        service.leave(groupUid, b.uid());
        assertTrue(paired(a, b));
    }

    @Test
    void anInstanceBlockedByItsKeyGetsNoPair() throws NoSuchAlgorithmException {
        var peers = new DiscoveryPeerRepository();
        var a = station();
        var group = service.create(a.id(), SETTINGS).group();
        var generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        var key = generator.generateKeyPair();
        var remoteUid = UUID.randomUUID();
        String publicKey = Base64.getEncoder().encodeToString(key.getPublic().getEncoded());
        peers.upsert("blocked-instance-key", "https://blocked.example", "blocked", PeerSource.MANUAL, null);
        blocklist.add(BlocklistKind.PUBLIC_KEY, "blocked-instance-key", "test");
        try {
            service.accept(
                    group.uid(),
                    a.uid(),
                    service.request(
                                    group.uid(),
                                    new FederationGroupService.Applicant(
                                            remoteUid,
                                            "https://blocked.example",
                                            "Gesperrt",
                                            publicKey,
                                            "blocked-instance-key",
                                            null,
                                            "",
                                            new FederationSigningService()
                                                    .signStatement(
                                                            GroupSignatures.statement(
                                                                    group.uid(), remoteUid, publicKey),
                                                            key.getPrivate())))
                            .id());

            assertTrue(
                    partners.findPartnerByStationAndRemoteUid(a.id(), remoteUid).isEmpty());
        } finally {
            blocklist.remove("blocked-instance-key");
            peers.delete("blocked-instance-key");
        }
    }

    @Test
    void aMemberElsewhereWaitsForConfirmationAndABlockedInstanceGetsNoPair() throws NoSuchAlgorithmException {
        var a = station();
        var group = service.create(a.id(), SETTINGS).group();
        var generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        var key = generator.generateKeyPair();
        var remoteUid = UUID.randomUUID();
        String publicKey = Base64.getEncoder().encodeToString(key.getPublic().getEncoded());
        var applicant = new FederationGroupService.Applicant(
                remoteUid,
                "https://far.example",
                "Fern",
                publicKey,
                "instance",
                null,
                "",
                new FederationSigningService()
                        .signStatement(GroupSignatures.statement(group.uid(), remoteUid, publicKey), key.getPrivate()));
        clearInvocations(confirmer);

        service.accept(
                group.uid(), a.uid(), service.request(group.uid(), applicant).id());

        var waiting =
                partners.findPartnerByStationAndRemoteUid(a.id(), remoteUid).orElseThrow();
        assertEquals(FederationPartner.FederationStatus.PENDING, waiting.status());
        assertEquals(publicKey, waiting.partnerPublicKey());
        assertEquals("https://far.example", waiting.remoteHost());
        @SuppressWarnings("unchecked")
        ArgumentCaptor<Collection<FederationPartner>> asked = ArgumentCaptor.forClass(Collection.class);
        verify(confirmer, atLeastOnce()).confirmLater(asked.capture());
        assertTrue(asked.getAllValues().stream().flatMap(Collection::stream).anyMatch(p -> p.id() == waiting.id()));

        blocklist.add(BlocklistKind.BASE_URL, "https://far.example", "test");
        try {
            service.updateSettings(group.uid(), a.uid(), SETTINGS);
            assertTrue(
                    partners.findPartnerByStationAndRemoteUid(a.id(), remoteUid).isEmpty());
        } finally {
            blocklist.remove("https://far.example");
        }
        service.updateSettings(group.uid(), a.uid(), SETTINGS);
        assertTrue(partners.findPartnerByStationAndRemoteUid(a.id(), remoteUid).isPresent());
        verify(confirmer, atLeastOnce()).confirmLater(any());
    }
}
