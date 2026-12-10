/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federationgroup.transport;

import dev.chojo.ember.api.refusal.FederationRefusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.conf.file.elements.Demo;
import dev.chojo.ember.conf.file.elements.Federation;
import dev.chojo.ember.feature.discovery.service.DiscoveryKeyService;
import dev.chojo.ember.feature.discovery.service.DiscoverySigningService;
import dev.chojo.ember.feature.federation.service.RemoteUrlValidator;
import dev.chojo.ember.feature.federationgroup.entity.FederationGroup;
import dev.chojo.ember.feature.federationgroup.entity.GroupJoinPolicy;
import dev.chojo.ember.feature.federationgroup.entity.GroupMember;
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
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;

import java.nio.file.Path;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static dev.chojo.ember.feature.federationgroup.transport.GroupTransportTestKit.HOST_URL;
import static dev.chojo.ember.feature.federationgroup.transport.GroupTransportTestKit.MEMBER_URL;
import static dev.chojo.ember.feature.federationgroup.transport.GroupTransportTestKit.SIGNING;
import static dev.chojo.ember.feature.federationgroup.transport.GroupTransportTestKit.api;
import static dev.chojo.ember.feature.federationgroup.transport.GroupTransportTestKit.signatures;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * A station here in a group hosted elsewhere: asking and joining with the request recorded, followed up and
 * closed, leaving, and fetching the roster with every station here in turn.
 *
 * <p>The host is played by a stubbed client that answers with rosters sealed under the host's address.
 */
class RemoteGroupMembershipTest extends RepositoryTestBase {
    private static final String HOST = "93.184.216.34";

    @TempDir
    Path memberKeys;

    private final FederationGroupRepository groups = new FederationGroupRepository();
    private final GroupMembershipRepository memberships = new GroupMembershipRepository();
    private final GroupJoinRepository joins = new GroupJoinRepository();
    private final RosterSeal hostSeal = new RosterSeal(TestStationKeys.signer(), SIGNING, stationRepo, api(HOST_URL));
    private final RosterSeal memberSeal =
            new RosterSeal(TestStationKeys.signer(), SIGNING, stationRepo, api(MEMBER_URL));
    private final GroupHostClient client = mock(GroupHostClient.class);

    private RemoteGroupMembership remote;
    private Station host;
    private Station here;
    private Station second;
    private UUID groupUid;

    @BeforeEach
    void setup() {
        var inbox = new GroupRosterInbox(
                memberSeal,
                groups,
                memberships,
                joins,
                GroupPairingFixture.over(stationRepo),
                mock(GroupPairConfirmer.class),
                signatures(),
                stationRepo,
                TestStationKeys.signer(),
                mock(GroupNotices.class),
                new GroupActingStations());
        var service = new FederationGroupService(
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
                api(MEMBER_URL));
        remote = new RemoteGroupMembership(
                client,
                new GroupCallSigner(
                        TestStationKeys.signer(),
                        SIGNING,
                        new DiscoverySigningService(new DiscoveryKeyService(memberKeys))),
                inbox,
                signatures(),
                memberships,
                joins,
                service,
                stationRepo,
                new RemoteUrlValidator(new Federation(), new Demo()),
                memberSeal,
                mock(GroupNotices.class),
                new GroupActingStations(),
                new Federation());
        host = stationRepo.create("Gastgeber " + UUID.randomUUID());
        here = stationRepo.create("Hier " + UUID.randomUUID());
        second = stationRepo.create("Auch hier " + UUID.randomUUID());
        groupUid = UUID.randomUUID();
    }

    @AfterEach
    void cleanup() {
        groups.findByUid(groupUid).ifPresent(group -> groups.delete(group.id()));
        List.of(host, here, second).forEach(station -> stationRepo.delete(station.id()));
    }

    private GroupMember signed(Station station, String remoteHost, GroupRole role) {
        var membership = signatures().signMembership(station.id(), station.uid(), groupUid);
        return new GroupMember(
                0,
                station.uid(),
                remoteHost,
                station.name(),
                membership.publicKey(),
                role,
                Instant.now().truncatedTo(ChronoUnit.MILLIS),
                membership.signature(),
                Instant.now());
    }

    private SignedRoster roster(long version, Station... localMembers) {
        var group = new FederationGroup(
                0,
                groupUid,
                "Kreis",
                "",
                null,
                host.uid(),
                null,
                TestStationKeys.signer().ensurePublicKey(host.id()),
                version,
                GroupJoinPolicy.REQUEST,
                DiscoveryVisibility.NONE,
                Set.of(),
                null,
                Instant.now());
        var members = new ArrayList<GroupMember>();
        members.add(signed(host, null, GroupRole.MANAGER));
        for (Station station : localMembers) members.add(signed(station, MEMBER_URL, GroupRole.MEMBER));
        return hostSeal.seal(new Roster(group, members, List.of()), false);
    }

    private FederationGroup copyWith(Station... localMembers) {
        joins.open(here.id(), groupUid, HOST_URL);
        joins.open(second.id(), groupUid, HOST_URL);
        when(client.call(anyString(), any())).thenReturn(new GroupAnswer(roster(1, localMembers), null));
        remote.join(here.id(), new GroupCodes.Parts(groupUid, HOST, "token"), "");
        return groups.findByUid(groupUid).orElseThrow();
    }

    private static FederationRefusal refusalOf(Runnable call) {
        return (FederationRefusal)
                assertThrows(RefusalResponse.class, call::run).refusal();
    }

    @Test
    void joiningWithAnInviteTakesTheRosterAndClosesTheRequest() {
        when(client.call(anyString(), any())).thenReturn(new GroupAnswer(roster(1, here), null));

        assertTrue(remote.join(here.id(), new GroupCodes.Parts(groupUid, HOST, "token"), "")
                .isEmpty());

        var call = ArgumentCaptor.forClass(GroupCall.class);
        verify(client).call(eq(HOST_URL), call.capture());
        assertEquals(GroupAction.JOIN, call.getValue().action());
        assertNotNull(call.getValue().instanceSignature(), "a station asking to join comes with its instance");
        assertEquals(HOST_URL, groups.findByUid(groupUid).orElseThrow().hostRemoteHost());
        assertTrue(joins.findOpen(groupUid).isEmpty());
    }

    @Test
    void askingFromDiscoveryGoesToTheAddressTheInstanceIsKnownBy() {
        when(client.call(anyString(), any())).thenReturn(new GroupAnswer(null, "{\"requestId\":9}"));

        assertEquals(Optional.of(9), remote.join(here.id(), HOST_URL + "/", groupUid, "Hallo"));

        var call = ArgumentCaptor.forClass(GroupCall.class);
        verify(client).call(eq(HOST_URL), call.capture());
        assertEquals(GroupAction.REQUEST, call.getValue().action());
        assertEquals(HOST_URL, joins.findOpen(groupUid).getFirst().hostBaseUrl());
    }

    @Test
    void askingIsRecordedAndFollowedUpUntilTheStationIsIn() {
        when(client.call(anyString(), any())).thenReturn(new GroupAnswer(null, "{\"requestId\":7}"));
        assertEquals(Optional.of(7), remote.join(here.id(), new GroupCodes.Parts(groupUid, HOST, null), "Hallo"));
        var open = joins.findOpen(groupUid).getFirst();

        when(client.call(anyString(), any())).thenThrow(FederationRefusal.GROUP_NOT_A_MEMBER.raise());
        remote.followUp(open);
        assertNotNull(joins.findOpen(groupUid).getFirst().checkedAt(), "still waiting, asked again later");

        reset(client);
        when(client.call(anyString(), any())).thenReturn(new GroupAnswer(roster(2, here), null));
        remote.followUp(open);
        assertTrue(groups.findByUid(groupUid).isPresent());
        assertTrue(joins.findOpen(groupUid).isEmpty());
    }

    @Test
    void aRequestToAGroupThatIsGoneIsClosed() {
        when(client.call(anyString(), any())).thenReturn(new GroupAnswer(null, "{\"requestId\":7}"));
        remote.join(here.id(), new GroupCodes.Parts(groupUid, HOST, null), "");

        when(client.call(anyString(), any())).thenThrow(FederationRefusal.GROUP_NOT_HERE.raise());
        remote.followUp(joins.findOpen(groupUid).getFirst());

        assertTrue(joins.findOpen(groupUid).isEmpty());
    }

    @Test
    void aRefusedJoinLeavesNoRequestOpen() {
        when(client.call(anyString(), any())).thenThrow(FederationRefusal.GROUP_STATION_REMOVED.raise());

        assertEquals(
                FederationRefusal.GROUP_STATION_REMOVED,
                refusalOf(() -> remote.join(here.id(), new GroupCodes.Parts(groupUid, HOST, null), "")));
        assertTrue(joins.findOpen(groupUid).isEmpty());
    }

    @Test
    void aHostThatDidNotAnswerKeepsTheRequestOpenForTheFollowUp() {
        when(client.call(anyString(), any())).thenThrow(FederationRefusal.GROUP_HOST_UNREACHABLE.raise());

        assertEquals(
                FederationRefusal.GROUP_HOST_UNREACHABLE,
                refusalOf(() -> remote.join(here.id(), new GroupCodes.Parts(groupUid, HOST, null), "")));
        assertEquals(1, joins.findOpen(groupUid).size());
    }

    @Test
    void aClustersOwnStationDoesNotEvenAsk() {
        var cluster = clusterRepo.create("Verband " + UUID.randomUUID(), null, here.id());

        assertEquals(
                FederationRefusal.GROUP_CLUSTER_HOME,
                refusalOf(() -> remote.join(here.id(), new GroupCodes.Parts(groupUid, HOST, null), "")));
        verify(client, never()).call(anyString(), any());
        clusterRepo.delete(cluster.id());
    }

    @Test
    void leavingDropsTheCopy() {
        var copy = copyWith(here);
        when(client.call(anyString(), any())).thenReturn(new GroupAnswer(roster(2), null));

        remote.leave(here.id(), copy);

        assertTrue(groups.findByUid(groupUid).isEmpty());
    }

    @Test
    void aFetchAsksWithEveryStationHereBeforeTheCopyGoes() {
        var copy = copyWith(here, second);
        reset(client);
        when(client.call(anyString(), any())).thenThrow(FederationRefusal.GROUP_NOT_A_MEMBER.raise());

        assertEquals(GroupRosterInbox.RosterIntake.DROPPED, remote.pull(copy));

        verify(client, times(2)).call(anyString(), any());
        assertTrue(groups.findByUid(groupUid).isEmpty());
    }

    @Test
    void aFetchThatAStationHereStillCountsKeepsTheCopy() {
        var copy = copyWith(here, second);
        reset(client);
        when(client.call(anyString(), any()))
                .thenThrow(FederationRefusal.GROUP_NOT_A_MEMBER.raise())
                .thenReturn(new GroupAnswer(roster(2, here), null));

        var intake = remote.pull(copy);

        assertEquals(GroupRosterInbox.RosterIntake.TAKEN, intake);
        var kept = groups.findByUid(groupUid).orElseThrow();
        assertTrue(memberships.findMember(kept.id(), second.uid()).isEmpty());
        assertTrue(memberships.findMember(kept.id(), here.uid()).isPresent());
    }

    @Test
    void aFetchTakesTheHandoverRosterBeforeTheNewHostsRoster() {
        var next = stationRepo.create("Nachfolger " + UUID.randomUUID());
        try {
            var copy = copyWith(here);
            var nextKey = TestStationKeys.signer().ensurePublicKey(next.id());
            var before = new ArrayList<GroupMember>();
            before.add(signed(host, null, GroupRole.MANAGER));
            before.add(signed(here, MEMBER_URL, GroupRole.MEMBER));
            before.add(signed(next, null, GroupRole.MANAGER));
            var oldGroup = new FederationGroup(
                    0,
                    groupUid,
                    "Kreis",
                    "",
                    null,
                    host.uid(),
                    null,
                    TestStationKeys.signer().ensurePublicKey(host.id()),
                    1,
                    GroupJoinPolicy.REQUEST,
                    DiscoveryVisibility.NONE,
                    Set.of(),
                    null,
                    Instant.now());
            var handover =
                    hostSeal.sealHandover(new Roster(oldGroup, before, List.of()), 2, next.uid(), nextKey, HOST_URL);
            var newGroup = new FederationGroup(
                    0,
                    groupUid,
                    "Kreis",
                    "",
                    null,
                    next.uid(),
                    null,
                    nextKey,
                    3,
                    GroupJoinPolicy.REQUEST,
                    DiscoveryVisibility.NONE,
                    Set.of(),
                    null,
                    Instant.now());
            var current = hostSeal.seal(new Roster(newGroup, before, List.of()), false);
            reset(client);
            when(client.call(anyString(), any())).thenReturn(new GroupAnswer(current, null, handover));

            assertEquals(GroupRosterInbox.RosterIntake.TAKEN, remote.pull(copy));

            var now = groups.findByUid(groupUid).orElseThrow();
            assertEquals(next.uid(), now.hostStationUid());
            assertEquals(3, now.rosterVersion());
        } finally {
            groups.findByUid(groupUid).ifPresent(group -> groups.delete(group.id()));
            stationRepo.delete(next.id());
        }
    }

    @Test
    void aCodeForAGroupThatMovedIsFollowedToTheNewHostOnce() {
        when(client.call(eq(HOST_URL), any())).thenThrow(FederationRefusal.GROUP_MOVED.raise("https://8.8.8.8"));
        when(client.call(eq("https://8.8.8.8"), any())).thenReturn(new GroupAnswer(null, "{\"requestId\":3}"));

        assertEquals(Optional.of(3), remote.join(here.id(), new GroupCodes.Parts(groupUid, HOST, null), ""));
        assertEquals("https://8.8.8.8", joins.findOpen(groupUid).getFirst().hostBaseUrl());
    }

    @Test
    void aFetchOfAGroupThatIsGoneForgetsIt() {
        var copy = copyWith(here);
        reset(client);
        when(client.call(anyString(), any())).thenThrow(FederationRefusal.GROUP_NOT_HERE.raise());

        assertEquals(GroupRosterInbox.RosterIntake.DROPPED, remote.pull(copy));
        verify(client, times(1)).call(anyString(), any());
        assertTrue(groups.findByUid(groupUid).isEmpty());
    }
}
