/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federationgroup.transport;

import dev.chojo.ember.api.refusal.FederationRefusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.auth.signing.DatabaseReplayStore;
import dev.chojo.ember.auth.signing.repository.SignedRequestNonceRepository;
import dev.chojo.ember.conf.file.elements.Demo;
import dev.chojo.ember.conf.file.elements.Federation;
import dev.chojo.ember.feature.discovery.entity.PeerSource;
import dev.chojo.ember.feature.discovery.repository.DiscoveryBlocklistRepository;
import dev.chojo.ember.feature.discovery.repository.DiscoveryPeerRepository;
import dev.chojo.ember.feature.discovery.service.DiscoveryKeyService;
import dev.chojo.ember.feature.discovery.service.DiscoverySigningService;
import dev.chojo.ember.feature.federation.contract.FederationContractVersions;
import dev.chojo.ember.feature.federation.service.PairRequestPeers;
import dev.chojo.ember.feature.federation.service.PairRequestRateLimiter;
import dev.chojo.ember.feature.federation.service.RemoteUrlValidator;
import dev.chojo.ember.feature.federationgroup.entity.FederationGroup;
import dev.chojo.ember.feature.federationgroup.entity.GroupJoinPolicy;
import dev.chojo.ember.feature.federationgroup.entity.GroupMember;
import dev.chojo.ember.feature.federationgroup.entity.GroupRole;
import dev.chojo.ember.feature.federationgroup.repository.FederationGroupRepository;
import dev.chojo.ember.feature.federationgroup.repository.GroupAdmissionRepository;
import dev.chojo.ember.feature.federationgroup.repository.GroupHandoverRepository;
import dev.chojo.ember.feature.federationgroup.repository.GroupMembershipRepository;
import dev.chojo.ember.feature.federationgroup.service.FederationGroupService;
import dev.chojo.ember.feature.federationgroup.service.GroupCodes;
import dev.chojo.ember.feature.federationgroup.service.GroupLogoService;
import dev.chojo.ember.feature.federationgroup.service.GroupNotices;
import dev.chojo.ember.feature.federationgroup.service.GroupPairingFixture;
import dev.chojo.ember.feature.federationgroup.service.Roster;
import dev.chojo.ember.feature.station.entity.DiscoveryVisibility;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.repository.RepositoryTestBase;
import dev.chojo.ember.util.Json;
import dev.chojo.ember.util.TestStationKeys;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;

import static dev.chojo.ember.feature.federationgroup.transport.GroupTransportTestKit.HOST_URL;
import static dev.chojo.ember.feature.federationgroup.transport.GroupTransportTestKit.MEMBER_URL;
import static dev.chojo.ember.feature.federationgroup.transport.GroupTransportTestKit.SIGNING;
import static dev.chojo.ember.feature.federationgroup.transport.GroupTransportTestKit.api;
import static dev.chojo.ember.feature.federationgroup.transport.GroupTransportTestKit.signatures;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * A host taking the calls of a station of another instance: asking to join from a known instance, joining
 * with an invite, fetching the roster, managing and leaving as a member, and every way a call is turned away.
 */
class GroupCallDeskTest extends RepositoryTestBase {
    @TempDir
    Path hostKeys;

    @TempDir
    Path memberKeys;

    @TempDir
    Path strangerKeys;

    private final DiscoveryPeerRepository peerRepo = new DiscoveryPeerRepository();
    private final FederationGroupRepository groups = new FederationGroupRepository();
    private final GroupMembershipRepository memberships = new GroupMembershipRepository();

    private FederationGroupService service;
    private GroupCallDesk desk;
    private final GroupHandovers handovers = mock(GroupHandovers.class);
    private RosterSeal hostSeal;
    private GroupCallSigner memberSigner;
    private DiscoverySigningService memberDiscovery;
    private DiscoverySigningService hostDiscovery;
    private Station founder;
    private Station joiner;
    private Station other;
    private UUID groupUid;

    @BeforeEach
    void setup() {
        hostDiscovery = new DiscoverySigningService(new DiscoveryKeyService(hostKeys));
        memberDiscovery = new DiscoverySigningService(new DiscoveryKeyService(memberKeys));
        hostSeal = new RosterSeal(TestStationKeys.signer(), SIGNING, stationRepo, api(HOST_URL));
        service = new FederationGroupService(
                groups,
                memberships,
                new GroupAdmissionRepository(),
                stationRepo,
                clusterRepo,
                signatures(),
                mock(GroupRosterPush.class),
                GroupPairingFixture.over(stationRepo),
                mock(GroupPairConfirmer.class),
                new GroupHandoverRepository(),
                mock(GroupNotices.class),
                mock(GroupLogoService.class),
                api(HOST_URL));
        desk = desk(new PairRequestRateLimiter(Clock.systemUTC()));
        memberSigner = new GroupCallSigner(TestStationKeys.signer(), SIGNING, memberDiscovery);
        peerRepo.upsert(memberDiscovery.publicKeyBase64(), MEMBER_URL, "member", PeerSource.MANUAL, null);
        founder = stationRepo.create("Gründer " + UUID.randomUUID());
        joiner = stationRepo.create("Fern " + UUID.randomUUID());
        other = stationRepo.create("Andere " + UUID.randomUUID());
        groupUid = service.create(
                        founder.id(),
                        new FederationGroupRepository.Settings(
                                "Kreis", "", GroupJoinPolicy.REQUEST, DiscoveryVisibility.NONE, Set.of()))
                .group()
                .uid();
    }

    private GroupCallDesk desk(PairRequestRateLimiter limiter) {
        return new GroupCallDesk(
                service,
                groups,
                memberships,
                new GroupCallSigner(TestStationKeys.signer(), SIGNING, hostDiscovery),
                hostSeal,
                new DatabaseReplayStore(new SignedRequestNonceRepository()),
                new PairRequestPeers(peerRepo, new DiscoveryBlocklistRepository()),
                limiter,
                new RemoteUrlValidator(new Federation(), new Demo()),
                handovers);
    }

    @AfterEach
    void cleanup() {
        groups.findByUid(groupUid).ifPresent(group -> groups.delete(group.id()));
        peerRepo.delete(memberDiscovery.publicKeyBase64());
        List.of(founder, joiner, other).forEach(station -> stationRepo.delete(station.id()));
    }

    private GroupCall joinCall(Station station, GroupCallSigner signer, String token) {
        var membership = signatures().signMembership(station.id(), station.uid(), groupUid);
        var payload = new JoinPayload(
                MEMBER_URL,
                station.name(),
                membership.publicKey(),
                FederationContractVersions.current(),
                "Hallo",
                membership.signature(),
                token);
        return signer.sign(
                station.id(),
                station.uid(),
                groupUid,
                token == null ? GroupAction.REQUEST : GroupAction.JOIN,
                Json.MAPPER.writeValueAsString(payload));
    }

    private GroupCall memberCall(Station station, GroupAction action, String payload) {
        return memberSigner.sign(station.id(), station.uid(), groupUid, action, payload);
    }

    private void letIn(Station station) {
        var answer = desk.handle(joinCall(station, memberSigner, null));
        int requestId = Json.MAPPER.readTree(answer.data()).path("requestId").asInt();
        service.accept(groupUid, founder.uid(), requestId);
    }

    private RosterDocument opened(GroupAnswer answer) {
        assertNotNull(answer.roster());
        String hostKey = groups.findByUid(groupUid).orElseThrow().hostPublicKey();
        assertTrue(hostSeal.sealedBy(answer.roster(), hostKey));
        return hostSeal.open(answer.roster()).orElseThrow();
    }

    private static void refused(FederationRefusal refusal, Runnable call) {
        assertEquals(refusal, assertThrows(RefusalResponse.class, call::run).refusal());
    }

    @Test
    void aStationOfAKnownInstanceAsksIsLetInAndFetchesTheRoster() {
        var answer = desk.handle(joinCall(joiner, memberSigner, null));
        assertNull(answer.roster(), "nobody is a member yet, so it sees no roster");
        int requestId = Json.MAPPER.readTree(answer.data()).path("requestId").asInt();

        service.accept(groupUid, founder.uid(), requestId);
        var roster = opened(desk.handle(memberCall(joiner, GroupAction.PULL, "")));

        var member = roster.members().stream()
                .filter(found -> found.stationUid().equals(joiner.uid()))
                .findFirst()
                .orElseThrow();
        assertEquals(MEMBER_URL, member.baseUrl());
        assertEquals(HOST_URL, roster.hostBaseUrl());
        assertEquals(2, roster.members().size());
    }

    @Test
    void anInviteLetsTheStationInAtOnce() {
        var code =
                GroupCodes.parse(service.issueInvite(groupUid, founder.uid())).orElseThrow();

        var roster = opened(desk.handle(joinCall(joiner, memberSigner, code.token())));

        assertTrue(
                roster.members().stream().anyMatch(found -> found.stationUid().equals(joiner.uid())));
    }

    @Test
    void anUnknownOrBlockedInstanceIsTurnedAway() {
        var stranger = new GroupCallSigner(
                TestStationKeys.signer(), SIGNING, new DiscoverySigningService(new DiscoveryKeyService(strangerKeys)));
        refused(FederationRefusal.GROUP_INSTANCE_NOT_KNOWN, () -> desk.handle(joinCall(joiner, stranger, null)));

        peerRepo.setBlocked(memberDiscovery.publicKeyBase64(), true);
        refused(FederationRefusal.GROUP_INSTANCE_NOT_KNOWN, () -> desk.handle(joinCall(joiner, memberSigner, null)));
    }

    @Test
    void anInstanceAskingTooOftenIsSlowedDown() {
        var limiter = mock(PairRequestRateLimiter.class);
        when(limiter.tryInstance(memberDiscovery.publicKeyBase64())).thenReturn(Optional.of(60L));

        refused(FederationRefusal.GROUP_CALLS_TOO_MANY, () -> desk(limiter)
                .handle(joinCall(joiner, memberSigner, null)));
    }

    @Test
    void aCallIsCountedOnceAndOnlyFromItsStation() {
        var call = joinCall(joiner, memberSigner, null);
        desk.handle(call);
        refused(FederationRefusal.GROUP_CALL_OUT_OF_TIME, () -> desk.handle(call));

        var stale = memberCall(joiner, GroupAction.PULL, "");
        var late = new GroupCall(
                stale.groupUid(),
                stale.stationUid(),
                stale.action(),
                stale.payload(),
                stale.issuedAt().minus(Duration.ofMinutes(10)),
                stale.nonce(),
                stale.instanceKey(),
                stale.stationSignature(),
                stale.instanceSignature());
        refused(FederationRefusal.GROUP_CALL_OUT_OF_TIME, () -> desk.handle(late));

        refused(FederationRefusal.GROUP_NOT_A_MEMBER, () -> desk.handle(memberCall(joiner, GroupAction.PULL, "")));
    }

    @Test
    void aMemberCallSignedByAnotherStationIsTurnedAway() {
        letIn(joiner);
        var genuine = memberCall(joiner, GroupAction.PULL, "");
        var forged = memberSigner.sign(other.id(), joiner.uid(), groupUid, GroupAction.PULL, "");

        refused(FederationRefusal.GROUP_CALL_SIGNATURE_NOT_GOOD, () -> desk.handle(forged));
        assertNotNull(desk.handle(genuine).roster());
        refused(
                FederationRefusal.GROUP_CALL_INCOMPLETE,
                () -> desk.handle(memberCall(joiner, GroupAction.EXCLUDE, "not json")));
    }

    @Test
    void aMemberMarksLeavesAndIsSeen() {
        letIn(joiner);
        var group = groups.findByUid(groupUid).orElseThrow();
        var before =
                memberships.findMember(group.id(), joiner.uid()).orElseThrow().lastSeenAt();

        var marked = opened(desk.handle(memberCall(
                joiner, GroupAction.EXCLUDE, Json.MAPPER.writeValueAsString(new ExcludePayload(founder.uid(), true)))));
        assertEquals(1, marked.exclusions().size());
        assertTrue(memberships
                .findMember(group.id(), joiner.uid())
                .orElseThrow()
                .lastSeenAt()
                .isAfter(before));

        var left = opened(desk.handle(memberCall(joiner, GroupAction.LEAVE, "")));
        assertTrue(left.members().stream().noneMatch(found -> found.stationUid().equals(joiner.uid())));
        assertTrue(left.exclusions().isEmpty());
    }

    @Test
    void aMemberThatMovedTellsTheHostItsNewAddress() {
        letIn(joiner);

        var roster = opened(desk.handle(memberCall(
                joiner, GroupAction.ANNOUNCE, Json.MAPPER.writeValueAsString(new AnnouncePayload("https://8.8.4.4")))));

        assertEquals(
                "https://8.8.4.4",
                roster.members().stream()
                        .filter(member -> member.stationUid().equals(joiner.uid()))
                        .findFirst()
                        .orElseThrow()
                        .baseUrl());
        refused(
                FederationRefusal.GROUP_CALL_INCOMPLETE,
                () -> desk.handle(memberCall(
                        joiner,
                        GroupAction.ANNOUNCE,
                        Json.MAPPER.writeValueAsString(new AnnouncePayload("http://127.0.0.1")))));
    }

    @Test
    void aGroupHandedAwayPointsItsMembersToTheNewHostAndTellsNobodyElse() {
        var moved = UUID.randomUUID();
        var joinerKey = TestStationKeys.signer().ensurePublicKey(joiner.id());
        var handedAway = new FederationGroup(
                0,
                moved,
                "Kreis",
                "",
                null,
                founder.uid(),
                null,
                TestStationKeys.signer().ensurePublicKey(founder.id()),
                3,
                GroupJoinPolicy.REQUEST,
                DiscoveryVisibility.NONE,
                Set.of(),
                null,
                Instant.now());
        var pointer = hostSeal.seal(
                new Roster(
                        handedAway,
                        List.of(new GroupMember(
                                0,
                                joiner.uid(),
                                MEMBER_URL,
                                joiner.name(),
                                joinerKey,
                                GroupRole.MEMBER,
                                Instant.now(),
                                "sig",
                                Instant.now())),
                        List.of()),
                false);
        when(handovers.movedTo(moved)).thenReturn(Optional.of("https://new.example"));
        when(handovers.redirect(moved)).thenReturn(Optional.of(pointer));

        var answer = desk.handle(memberSigner.sign(joiner.id(), joiner.uid(), moved, GroupAction.PULL, ""));
        assertEquals(pointer, answer.handover());
        assertNull(answer.roster());
        var leaving = assertThrows(
                RefusalResponse.class,
                () -> desk.handle(memberSigner.sign(joiner.id(), joiner.uid(), moved, GroupAction.LEAVE, "")));
        assertEquals(FederationRefusal.GROUP_MOVED, leaving.refusal());
        assertTrue(leaving.getMessage().contains("https://new.example"));
        refused(
                FederationRefusal.GROUP_NOT_HERE,
                () -> desk.handle(memberSigner.sign(other.id(), other.uid(), moved, GroupAction.PULL, "")));
        refused(
                FederationRefusal.GROUP_NOT_HERE,
                () -> desk.handle(memberSigner.sign(other.id(), joiner.uid(), moved, GroupAction.PULL, "")));
        var original = groupUid;
        groupUid = moved;
        try {
            refused(FederationRefusal.GROUP_MOVED, () -> desk.handle(joinCall(other, memberSigner, null)));
        } finally {
            groupUid = original;
        }
    }

    @Test
    void aFetchCarriesTheLastHandoverRosterAlong() {
        letIn(joiner);
        var pointer = new SignedRoster("{}", "sealed by the previous host");
        when(handovers.redirect(groupUid)).thenReturn(Optional.of(pointer));

        var answer = desk.handle(memberCall(joiner, GroupAction.PULL, ""));

        assertEquals(pointer, answer.handover());
        assertNotNull(answer.roster());
    }

    @Test
    void aMemberCannotAnnounceThisInstancesOwnAddressAndAManagerHandsOverThroughTheDesk() {
        letIn(joiner);
        refused(
                FederationRefusal.GROUP_CALL_INCOMPLETE,
                () -> desk.handle(memberCall(
                        joiner, GroupAction.ANNOUNCE, Json.MAPPER.writeValueAsString(new AnnouncePayload(HOST_URL)))));

        service.setRole(groupUid, founder.uid(), joiner.uid(), GroupRole.MANAGER);
        desk.handle(memberCall(
                joiner,
                GroupAction.MANAGE,
                Json.MAPPER.writeValueAsString(new ManageCommand(
                        ManageCommand.Operation.HAND_OVER,
                        null,
                        founder.uid(),
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        null))));
        verify(handovers).handOver(groupUid, joiner.uid(), founder.uid());
    }

    @Test
    void aManagerOfAnotherInstanceManagesTheGroup() {
        letIn(joiner);
        service.setRole(groupUid, founder.uid(), joiner.uid(), GroupRole.MANAGER);
        Function<ManageCommand, GroupAnswer> manage =
                command -> desk.handle(memberCall(joiner, GroupAction.MANAGE, Json.MAPPER.writeValueAsString(command)));

        var invite = manage.apply(ManageCommand.of(ManageCommand.Operation.ISSUE_INVITE));
        assertTrue(Json.MAPPER.readTree(invite.data()).path("code").asString().startsWith("ember-group-"));
        assertEquals(
                1,
                Json.MAPPER
                        .readTree(manage.apply(ManageCommand.of(ManageCommand.Operation.LIST_INVITES))
                                .data())
                        .size());

        var renamed = opened(manage.apply(new ManageCommand(
                ManageCommand.Operation.SETTINGS,
                null,
                null,
                null,
                null,
                "Neuer Kreis",
                null,
                GroupJoinPolicy.INVITE,
                DiscoveryVisibility.NONE,
                Set.of())));
        assertEquals("Neuer Kreis", renamed.name());

        refused(
                FederationRefusal.GROUP_CALL_INCOMPLETE,
                () -> manage.apply(ManageCommand.of(ManageCommand.Operation.ACCEPT)));
        refused(
                FederationRefusal.GROUP_HOST_HANDS_OVER,
                () -> manage.apply(new ManageCommand(
                        ManageCommand.Operation.REMOVE,
                        null,
                        founder.uid(),
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        null)));
    }
}
