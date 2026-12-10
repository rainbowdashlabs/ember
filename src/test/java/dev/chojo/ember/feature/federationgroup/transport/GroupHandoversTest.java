/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federationgroup.transport;

import dev.chojo.ember.api.refusal.FederationRefusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.feature.federation.contract.FederationContractVersions;
import dev.chojo.ember.feature.federationgroup.entity.FederationGroup;
import dev.chojo.ember.feature.federationgroup.entity.GroupBan;
import dev.chojo.ember.feature.federationgroup.entity.GroupInvite;
import dev.chojo.ember.feature.federationgroup.entity.GroupJoinPolicy;
import dev.chojo.ember.feature.federationgroup.entity.GroupJoinRequest;
import dev.chojo.ember.feature.federationgroup.entity.GroupMember;
import dev.chojo.ember.feature.federationgroup.entity.GroupRequestStatus;
import dev.chojo.ember.feature.federationgroup.entity.GroupRole;
import dev.chojo.ember.feature.federationgroup.repository.FederationGroupRepository;
import dev.chojo.ember.feature.federationgroup.repository.GroupAdmissionRepository;
import dev.chojo.ember.feature.federationgroup.repository.GroupHandoverRepository;
import dev.chojo.ember.feature.federationgroup.repository.GroupJoinRepository;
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
import dev.chojo.ember.util.TestStationKeys;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.security.KeyPair;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static dev.chojo.ember.feature.federationgroup.transport.GroupTransportTestKit.HOST_URL;
import static dev.chojo.ember.feature.federationgroup.transport.GroupTransportTestKit.MEMBER_URL;
import static dev.chojo.ember.feature.federationgroup.transport.GroupTransportTestKit.SIGNING;
import static dev.chojo.ember.feature.federationgroup.transport.GroupTransportTestKit.api;
import static dev.chojo.ember.feature.federationgroup.transport.GroupTransportTestKit.signatures;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * A group's host role moving between instances, from both ends: the old host handing everything over, keeping a
 * copy and the roster that points to the new host, and the new host taking the group over only from the host it
 * knows. Also the host role moving to another station of the same instance, and a host station moving away.
 *
 * <p>The two ends share one database, so each test plays one end, with the other end played by a key pair or a
 * station sealing under another address.
 */
class GroupHandoversTest extends RepositoryTestBase {
    private static final FederationGroupRepository.Settings SETTINGS = new FederationGroupRepository.Settings(
            "Kreis", "", GroupJoinPolicy.REQUEST, DiscoveryVisibility.NONE, Set.of());

    private final FederationGroupRepository groups = new FederationGroupRepository();
    private final GroupMembershipRepository memberships = new GroupMembershipRepository();
    private final GroupAdmissionRepository admissions = new GroupAdmissionRepository();
    private final GroupHandoverRepository handoverRepo = new GroupHandoverRepository();
    private final GroupJoinRepository joins = new GroupJoinRepository();
    private final GroupRosterPush push = mock(GroupRosterPush.class);
    private final GroupHostClient client = mock(GroupHostClient.class);
    private final List<UUID> made = new ArrayList<>();
    private final List<Station> stations = new ArrayList<>();

    /** One end: its address, service and handovers. */
    private record End(RosterSeal seal, FederationGroupService service, GroupHandovers handovers) {}

    private End end(String baseUrl) {
        var seal = new RosterSeal(TestStationKeys.signer(), SIGNING, stationRepo, api(baseUrl));
        var pairing = GroupPairingFixture.over(stationRepo);
        var confirmer = mock(GroupPairConfirmer.class);
        var service = new FederationGroupService(
                groups,
                memberships,
                admissions,
                stationRepo,
                clusterRepo,
                signatures(),
                push,
                pairing,
                confirmer,
                new GroupHandoverRepository(),
                mock(GroupNotices.class),
                mock(GroupLogoService.class),
                api(baseUrl));
        var inbox = new GroupRosterInbox(
                seal,
                groups,
                memberships,
                joins,
                pairing,
                confirmer,
                signatures(),
                stationRepo,
                TestStationKeys.signer(),
                mock(GroupNotices.class),
                new GroupActingStations());
        var handovers = new GroupHandovers(
                groups,
                memberships,
                admissions,
                handoverRepo,
                service,
                seal,
                inbox,
                push,
                pairing,
                confirmer,
                client,
                stationRepo,
                TestStationKeys.signer(),
                SIGNING,
                mock(GroupNotices.class),
                new GroupActingStations(),
                mock(GroupLogoService.class));
        return new End(seal, service, handovers);
    }

    private Station station(String name) {
        var station = stationRepo.create(name + " " + UUID.randomUUID());
        stations.add(station);
        return station;
    }

    @BeforeEach
    void setup() {
        made.clear();
    }

    @AfterEach
    void cleanup() {
        made.forEach(uid -> {
            groups.findByUid(uid).ifPresent(group -> groups.delete(group.id()));
            handoverRepo.forget(uid);
        });
        stations.forEach(station -> stationRepo.delete(station.id()));
        stations.clear();
    }

    private FederationGroupService.Applicant remote(UUID groupUid, UUID stationUid, KeyPair key) {
        return new FederationGroupService.Applicant(
                stationUid,
                MEMBER_URL,
                "Fern",
                GroupTransportTestKit.encoded(key),
                "instance",
                FederationContractVersions.current(),
                "",
                GroupTransportTestKit.membershipOf(groupUid, stationUid, key));
    }

    private static FederationRefusal refusalOf(Runnable call) {
        return (FederationRefusal)
                assertThrows(RefusalResponse.class, call::run).refusal();
    }

    @Test
    void theOldHostHandsEverythingOverKeepsACopyAndPointsToTheNewHost() {
        var here = end(HOST_URL);
        var founder = station("Gründer");
        var group = here.service().create(founder.id(), SETTINGS).group();
        made.add(group.uid());
        var nextKey = GroupTransportTestKit.rsa();
        var nextUid = UUID.randomUUID();
        here.service()
                .accept(
                        group.uid(),
                        founder.uid(),
                        here.service()
                                .request(group.uid(), remote(group.uid(), nextUid, nextKey))
                                .id());
        here.service().setRole(group.uid(), founder.uid(), nextUid, GroupRole.MANAGER);
        var waitingKey = GroupTransportTestKit.rsa();
        here.service().request(group.uid(), remote(group.uid(), UUID.randomUUID(), waitingKey));
        here.service().issueInvite(group.uid(), founder.uid());
        long before = here.service().roster(group.uid()).group().rosterVersion();
        var transfer = ArgumentCaptor.forClass(GroupTransfer.class);
        when(client.transfer(eq(MEMBER_URL), transfer.capture()))
                .thenAnswer(call -> new TransferTaken(SIGNING.signEnrollmentPayload(
                        GroupHandovers.takenText(group.uid(), before + 1), nextKey.getPrivate())));

        here.handovers().handOver(group.uid(), founder.uid(), nextUid);

        var state = transfer.getValue().state();
        assertEquals(2, state.members().size());
        assertEquals(2, state.requests().size(), "the answered one travels along");
        assertTrue(state.requests().stream().allMatch(request -> MEMBER_URL.equals(request.remoteHost())));
        assertEquals(1, state.invites().size());
        var copy = groups.findByUid(group.uid()).orElseThrow();
        assertFalse(copy.hostedHere());
        assertEquals(MEMBER_URL, copy.hostRemoteHost());
        assertEquals(GroupTransportTestKit.encoded(nextKey), copy.hostPublicKey());
        assertEquals(before + 1, copy.rosterVersion());
        assertTrue(admissions.findAllRequests(copy.id()).isEmpty());
        assertTrue(admissions.findAllInvites(copy.id()).isEmpty());
        assertTrue(here.handovers().redirect(group.uid()).isPresent());
        @SuppressWarnings("unchecked")
        ArgumentCaptor<Collection<String>> targets = ArgumentCaptor.forClass(Collection.class);
        verify(push).deliverSealed(any(), targets.capture());
        assertTrue(targets.getValue().stream().noneMatch(target -> target.equals(MEMBER_URL)));
    }

    @Test
    void aHandoverWaitsFrozenUntilTheNewHostAnswersAndARefusalReleasesTheGroup() {
        var here = end(HOST_URL);
        var founder = station("Gründer");
        var group = here.service().create(founder.id(), SETTINGS).group();
        made.add(group.uid());
        var nextKey = GroupTransportTestKit.rsa();
        var nextUid = UUID.randomUUID();
        here.service()
                .accept(
                        group.uid(),
                        founder.uid(),
                        here.service()
                                .request(group.uid(), remote(group.uid(), nextUid, nextKey))
                                .id());
        assertEquals(FederationRefusal.GROUP_NEW_HOST_NOT_MANAGER, refusalOf(() -> here.handovers()
                .handOver(group.uid(), founder.uid(), nextUid)));
        here.service().setRole(group.uid(), founder.uid(), nextUid, GroupRole.MANAGER);
        long before = here.service().roster(group.uid()).group().rosterVersion();
        when(client.transfer(anyString(), any())).thenThrow(FederationRefusal.GROUP_HOST_UNREACHABLE.raise());

        assertEquals(GroupHandovers.HandOver.PENDING, here.handovers().handOver(group.uid(), founder.uid(), nextUid));
        assertTrue(groups.findByUid(group.uid()).orElseThrow().hostedHere());
        assertTrue(here.handovers().redirect(group.uid()).isEmpty());
        assertEquals(FederationRefusal.GROUP_HANDOVER_RUNNING, refusalOf(() -> here.service()
                .updateSettings(group.uid(), founder.uid(), SETTINGS)));
        assertEquals(FederationRefusal.GROUP_HANDOVER_RUNNING, refusalOf(() -> here.handovers()
                .handOver(group.uid(), founder.uid(), nextUid)));

        reset(client);
        when(client.transfer(anyString(), any()))
                .thenAnswer(call -> new TransferTaken(SIGNING.signEnrollmentPayload(
                        GroupHandovers.takenText(group.uid(), before + 1), nextKey.getPrivate())));
        here.handovers().resendPending();

        assertFalse(groups.findByUid(group.uid()).orElseThrow().hostedHere());
        assertTrue(here.handovers().redirect(group.uid()).isPresent());
    }

    @Test
    void aHandoverNobodyAnswersForAWeekLeavesTheGroupHere() {
        var here = end(HOST_URL);
        var founder = station("Gründer");
        var group = here.service().create(founder.id(), SETTINGS).group();
        made.add(group.uid());
        var nextKey = GroupTransportTestKit.rsa();
        var nextUid = UUID.randomUUID();
        here.service()
                .accept(
                        group.uid(),
                        founder.uid(),
                        here.service()
                                .request(group.uid(), remote(group.uid(), nextUid, nextKey))
                                .id());
        here.service().setRole(group.uid(), founder.uid(), nextUid, GroupRole.MANAGER);
        when(client.transfer(anyString(), any())).thenThrow(FederationRefusal.GROUP_HOST_UNREACHABLE.raise());
        assertEquals(GroupHandovers.HandOver.PENDING, here.handovers().handOver(group.uid(), founder.uid(), nextUid));

        here.handovers()
                .resendPending(Instant.now().plus(GroupHandovers.UNANSWERED_FOR).minusSeconds(60));
        assertEquals(FederationRefusal.GROUP_HANDOVER_RUNNING, refusalOf(() -> here.service()
                .updateSettings(group.uid(), founder.uid(), SETTINGS)));

        here.handovers()
                .resendPending(Instant.now().plus(GroupHandovers.UNANSWERED_FOR).plusSeconds(60));
        here.service().updateSettings(group.uid(), founder.uid(), SETTINGS);
        assertTrue(groups.findByUid(group.uid()).orElseThrow().hostedHere());
    }

    @Test
    void aNewHostThatRefusesTheGroupLeavesItHere() {
        var here = end(HOST_URL);
        var founder = station("Gründer");
        var group = here.service().create(founder.id(), SETTINGS).group();
        made.add(group.uid());
        var nextKey = GroupTransportTestKit.rsa();
        var nextUid = UUID.randomUUID();
        here.service()
                .accept(
                        group.uid(),
                        founder.uid(),
                        here.service()
                                .request(group.uid(), remote(group.uid(), nextUid, nextKey))
                                .id());
        here.service().setRole(group.uid(), founder.uid(), nextUid, GroupRole.MANAGER);
        when(client.transfer(anyString(), any())).thenThrow(FederationRefusal.GROUP_HANDOVER_NOT_TAKEN.raise());

        assertEquals(FederationRefusal.GROUP_HANDOVER_NOT_TAKEN, refusalOf(() -> here.handovers()
                .handOver(group.uid(), founder.uid(), nextUid)));

        assertTrue(groups.findByUid(group.uid()).orElseThrow().hostedHere());
        here.service().updateSettings(group.uid(), founder.uid(), SETTINGS);
    }

    @Test
    void aStationOfTheSameInstanceTakesTheHostRoleSealedByTheHostItLeaves() {
        var here = end(HOST_URL);
        var founder = station("Gründer");
        var next = station("Nächste");
        var group = here.service().create(founder.id(), SETTINGS).group();
        made.add(group.uid());
        var code = GroupCodes.parse(here.service().issueInvite(group.uid(), founder.uid()))
                .orElseThrow();
        here.service()
                .joinByInvite(group.uid(), code.token(), here.service().applicantHere(next.id(), group.uid(), ""));
        here.service().setRole(group.uid(), founder.uid(), next.uid(), GroupRole.MANAGER);

        clearInvocations(push);
        here.handovers().handOver(group.uid(), founder.uid(), next.uid());

        var now = groups.findByUid(group.uid()).orElseThrow();
        assertTrue(now.hostedHere());
        assertEquals(next.uid(), now.hostStationUid());
        assertEquals(TestStationKeys.signer().ensurePublicKey(next.id()), now.hostPublicKey());
        verify(push).publish(any(Roster.class), eq(false), any(), eq(founder.uid()));
        var predecessor = here.seal()
                .open(here.handovers().redirect(group.uid()).orElseThrow())
                .orElseThrow();
        assertEquals(next.uid(), predecessor.hostStationUid());
        assertTrue(here.seal()
                .sealedBy(
                        here.handovers().redirect(group.uid()).orElseThrow(),
                        TestStationKeys.signer().ensurePublicKey(founder.id())));
        here.service().leave(group.uid(), founder.uid());
    }

    @Test
    void theNewHostTakesOverOnlyFromTheHostItKnows() {
        var here = end(MEMBER_URL);
        var oldHost = station("Alt");
        var newHost = station("Neu");
        var uid = UUID.randomUUID();
        made.add(uid);
        var oldKey = TestStationKeys.signer().ensurePublicKey(oldHost.id());
        var newKey = TestStationKeys.signer().ensurePublicKey(newHost.id());
        var copy = groups.saveMirror(
                        uid, new FederationGroupRepository.Host(oldHost.uid(), HOST_URL, oldKey), SETTINGS, null, 4)
                .orElseThrow();
        var oldMembership = signatures().signMembership(oldHost.id(), oldHost.uid(), uid);
        var newMembership = signatures().signMembership(newHost.id(), newHost.uid(), uid);
        var members = List.of(
                new GroupMember(
                        copy.id(),
                        oldHost.uid(),
                        null,
                        oldHost.name(),
                        oldKey,
                        GroupRole.MANAGER,
                        Instant.now().truncatedTo(ChronoUnit.MILLIS),
                        oldMembership.signature(),
                        Instant.now()),
                new GroupMember(
                        copy.id(),
                        newHost.uid(),
                        MEMBER_URL,
                        newHost.name(),
                        newKey,
                        GroupRole.MANAGER,
                        Instant.now().truncatedTo(ChronoUnit.MILLIS),
                        newMembership.signature(),
                        Instant.now()));
        var hostedThere = new FederationGroup(
                0,
                uid,
                "Kreis",
                "",
                null,
                oldHost.uid(),
                null,
                oldKey,
                4,
                GroupJoinPolicy.REQUEST,
                DiscoveryVisibility.NONE,
                Set.of(),
                null,
                Instant.now());
        var oldSeal = new RosterSeal(TestStationKeys.signer(), SIGNING, stationRepo, api(HOST_URL));
        var handover =
                oldSeal.sealHandover(new Roster(hostedThere, members, List.of()), 5, newHost.uid(), newKey, MEMBER_URL);
        var request = new GroupJoinRequest(
                0,
                0,
                UUID.randomUUID(),
                MEMBER_URL,
                "Wartet",
                "key",
                null,
                null,
                "",
                "sig",
                GroupRequestStatus.PENDING,
                null,
                Instant.now(),
                null);
        var state = new HostedGroupState(
                uid,
                "Kreis",
                "",
                null,
                GroupJoinPolicy.REQUEST,
                DiscoveryVisibility.NONE,
                Set.of(),
                4,
                List.of(
                        new RosterDocument.Member(
                                oldHost.uid(),
                                HOST_URL,
                                oldHost.name(),
                                oldKey,
                                GroupRole.MANAGER,
                                Instant.now(),
                                oldMembership.signature()),
                        new RosterDocument.Member(
                                newHost.uid(),
                                MEMBER_URL,
                                newHost.name(),
                                newKey,
                                GroupRole.MANAGER,
                                Instant.now(),
                                newMembership.signature())),
                List.of(),
                List.of(request),
                List.of(new GroupInvite(
                        0,
                        0,
                        "handover-" + uid,
                        oldHost.uid(),
                        Instant.now(),
                        Instant.now().plus(GroupInvite.LIFETIME),
                        null,
                        null)),
                List.of(new GroupBan(0, UUID.randomUUID(), "Gesperrt", oldHost.uid(), Instant.now())));

        var forged = new RosterSeal(TestStationKeys.signer(), SIGNING, stationRepo, api(HOST_URL))
                .sealHandover(
                        new Roster(
                                new FederationGroup(
                                        0,
                                        uid,
                                        "Kreis",
                                        "",
                                        null,
                                        newHost.uid(),
                                        null,
                                        newKey,
                                        4,
                                        GroupJoinPolicy.REQUEST,
                                        DiscoveryVisibility.NONE,
                                        Set.of(),
                                        null,
                                        Instant.now()),
                                members,
                                List.of()),
                        5,
                        newHost.uid(),
                        newKey,
                        MEMBER_URL);
        assertEquals(FederationRefusal.GROUP_ROSTER_NOT_GOOD, refusalOf(() -> here.handovers()
                .takeOver(new GroupTransfer(state, forged))));

        var taken = here.handovers().takeOver(new GroupTransfer(state, handover));
        assertEquals(
                taken,
                here.handovers().takeOver(new GroupTransfer(state, handover)),
                "a handover sent again after its answer went missing is answered again");
        here.service().updateSettings(uid, newHost.uid(), SETTINGS);
        assertEquals(
                taken,
                here.handovers().takeOver(new GroupTransfer(state, handover)),
                "also once the group moved on at the new host");
        assertTrue(here.handovers().redirect(uid).isPresent(), "the new host carries the handover roster along");

        assertTrue(SIGNING.enrollmentSignatureHolds(GroupHandovers.takenText(uid, 5), taken.signature(), newKey));
        var hosted = groups.findByUid(uid).orElseThrow();
        assertTrue(hosted.hostedHere());
        assertEquals(newHost.uid(), hosted.hostStationUid());
        assertEquals(6, hosted.rosterVersion(), "one change at the new host since");
        assertNull(
                memberships.findMember(hosted.id(), newHost.uid()).orElseThrow().remoteHost());
        assertEquals(
                HOST_URL,
                memberships.findMember(hosted.id(), oldHost.uid()).orElseThrow().remoteHost());
        assertNull(admissions.findAllRequests(hosted.id()).getFirst().remoteHost(), "it asked from this instance");
        assertEquals(1, admissions.findAllInvites(hosted.id()).size());
        assertEquals(1, memberships.findBans(hosted.id()).size());
    }

    @Test
    void aHostStationMovingAwayLeavesACopyThatPointsToItsNewInstance() {
        var here = end(HOST_URL);
        var host = station("Umziehend");
        var staying = station("Bleibt");
        var group = here.service().create(host.id(), SETTINGS).group();
        made.add(group.uid());
        var code = GroupCodes.parse(here.service().issueInvite(group.uid(), host.uid()))
                .orElseThrow();
        here.service()
                .joinByInvite(group.uid(), code.token(), here.service().applicantHere(staying.id(), group.uid(), ""));

        here.handovers().hostMovedAway(host, MEMBER_URL);

        var copy = groups.findByUid(group.uid()).orElseThrow();
        assertFalse(copy.hostedHere());
        assertEquals(MEMBER_URL, copy.hostRemoteHost());
        assertEquals(TestStationKeys.signer().ensurePublicKey(host.id()), copy.hostPublicKey(), "the key moved along");
        assertEquals(
                MEMBER_URL,
                memberships.findMember(copy.id(), host.uid()).orElseThrow().remoteHost());
        assertNull(
                memberships.findMember(copy.id(), staying.uid()).orElseThrow().remoteHost());
        assertTrue(here.handovers().redirect(group.uid()).isPresent());
    }

    @Test
    void aHostStationMovingAwayAloneStillPointsItsMembersToTheNewInstance() {
        var here = end(HOST_URL);
        var host = station("Allein");
        var group = here.service().create(host.id(), SETTINGS).group();
        made.add(group.uid());

        here.handovers().hostMovedAway(host, MEMBER_URL);

        assertTrue(groups.findByUid(group.uid()).isEmpty(), "no station here is a member any more");
        assertEquals(MEMBER_URL, here.handovers().movedTo(group.uid()).orElseThrow());
        assertTrue(here.handovers().redirect(group.uid()).isPresent());
    }

    @Test
    void aStationHostingAGroupWithOthersIsNotMergedIntoAnotherStation() {
        var member =
                new RosterDocument.Member(UUID.randomUUID(), HOST_URL, "A", "k", GroupRole.MANAGER, Instant.now(), "s");
        var alone = new HostedGroupState(
                UUID.randomUUID(),
                "A",
                "",
                null,
                GroupJoinPolicy.REQUEST,
                DiscoveryVisibility.NONE,
                Set.of(),
                1,
                List.of(member),
                List.of(),
                List.of(),
                List.of(),
                List.of());
        var shared = new HostedGroupState(
                UUID.randomUUID(),
                "B",
                "",
                null,
                GroupJoinPolicy.REQUEST,
                DiscoveryVisibility.NONE,
                Set.of(),
                1,
                List.of(member, member),
                List.of(),
                List.of(),
                List.of(),
                List.of());

        GroupsOnTheMove.requireMayMergeInto(new GroupsOnTheMove.Moving(List.of(alone), List.of()));
        assertEquals(
                FederationRefusal.GROUP_HOST_HANDS_OVER,
                refusalOf(() ->
                        GroupsOnTheMove.requireMayMergeInto(new GroupsOnTheMove.Moving(List.of(shared), List.of()))));
    }

    @Test
    void theInstanceAStationMovedToHostsItsGroupsAndTellsTheOtherHosts() {
        var here = end(MEMBER_URL);
        var arrived = station("Angekommen");
        var remote = mock(RemoteGroupMembership.class);
        var moving = new GroupsOnTheMove(groups, here.handovers(), remote, here.service(), stationRepo, here.seal());
        var hostedUid = UUID.randomUUID();
        made.add(hostedUid);
        var key = TestStationKeys.signer().ensurePublicKey(arrived.id());
        var membership = signatures().signMembership(arrived.id(), arrived.uid(), hostedUid);
        var state = new HostedGroupState(
                hostedUid,
                "Mitgenommen",
                "",
                null,
                GroupJoinPolicy.INVITE,
                DiscoveryVisibility.NONE,
                Set.of(),
                7,
                List.of(new RosterDocument.Member(
                        arrived.uid(),
                        HOST_URL,
                        arrived.name(),
                        key,
                        GroupRole.MANAGER,
                        Instant.now(),
                        membership.signature())),
                List.of(),
                List.of(),
                List.of(),
                List.of());
        var elsewhere = UUID.randomUUID();

        moving.arrive(
                arrived.id(),
                new GroupsOnTheMove.Moving(
                        List.of(state), List.of(new GroupsOnTheMove.Membership(elsewhere, "https://other.example"))));

        var hosted = groups.findByUid(hostedUid).orElseThrow();
        assertTrue(hosted.hostedHere());
        assertEquals(8, hosted.rosterVersion());
        assertNull(
                memberships.findMember(hosted.id(), arrived.uid()).orElseThrow().remoteHost());
        verify(push).publish(any(Roster.class), eq(false), any());
        verify(remote).announce(arrived.id(), elsewhere, "https://other.example");

        var page = GroupsOnTheMove.read(Map.of(GroupsOnTheMove.FIELD, moving.of(arrived.id())));
        assertEquals(
                List.of(hostedUid),
                page.hosted().stream().map(HostedGroupState::groupUid).toList());
    }
}
