/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federationgroup.transport;

import dev.chojo.ember.feature.federationgroup.entity.FederationGroup;
import dev.chojo.ember.feature.federationgroup.entity.GroupJoinPolicy;
import dev.chojo.ember.feature.federationgroup.entity.GroupMember;
import dev.chojo.ember.feature.federationgroup.entity.GroupRole;
import dev.chojo.ember.feature.federationgroup.repository.FederationGroupRepository;
import dev.chojo.ember.feature.federationgroup.repository.GroupJoinRepository;
import dev.chojo.ember.feature.federationgroup.repository.GroupMembershipRepository;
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

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static dev.chojo.ember.feature.federationgroup.transport.GroupTransportTestKit.HOST_URL;
import static dev.chojo.ember.feature.federationgroup.transport.GroupTransportTestKit.MEMBER_URL;
import static dev.chojo.ember.feature.federationgroup.transport.GroupTransportTestKit.SIGNING;
import static dev.chojo.ember.feature.federationgroup.transport.GroupTransportTestKit.api;
import static dev.chojo.ember.feature.federationgroup.transport.GroupTransportTestKit.signatures;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;

/**
 * What the stations of a member instance learn from the rosters of a group hosted elsewhere: that they got in,
 * were removed, that the group was dissolved or moved to another host; and that nobody learns of what it did in
 * the very call the roster answers, whether that call's answer or the host's push of the same change comes
 * first.
 */
class GroupRosterNoticesTest extends RepositoryTestBase {
    private final FederationGroupRepository groups = new FederationGroupRepository();
    private final RosterSeal hostSeal = new RosterSeal(TestStationKeys.signer(), SIGNING, stationRepo, api(HOST_URL));
    private final RosterSeal memberSeal =
            new RosterSeal(TestStationKeys.signer(), SIGNING, stationRepo, api(MEMBER_URL));
    private final GroupJoinRepository joins = new GroupJoinRepository();
    private final GroupNotices notices = mock(GroupNotices.class);
    private final GroupActingStations acting = new GroupActingStations();
    private final GroupRosterInbox inbox = new GroupRosterInbox(
            memberSeal,
            groups,
            new GroupMembershipRepository(),
            joins,
            GroupPairingFixture.over(stationRepo),
            mock(GroupPairConfirmer.class),
            signatures(),
            stationRepo,
            TestStationKeys.signer(),
            notices,
            acting);

    private Station host;
    private Station nextHost;
    private Station here;
    private Station alsoHere;
    private UUID groupUid;

    @BeforeEach
    void setup() {
        host = stationRepo.create("Gastgeber " + UUID.randomUUID());
        nextHost = stationRepo.create("Nachfolger " + UUID.randomUUID());
        here = stationRepo.create("Hier " + UUID.randomUUID());
        alsoHere = stationRepo.create("Auch hier " + UUID.randomUUID());
        groupUid = UUID.randomUUID();
        joins.open(here.id(), groupUid, HOST_URL);
    }

    @AfterEach
    void cleanup() {
        groups.findByUid(groupUid).ifPresent(group -> groups.delete(group.id()));
        List.of(host, nextHost, here, alsoHere).forEach(station -> stationRepo.delete(station.id()));
    }

    private GroupMember signed(Station station, String remoteHost, GroupRole role, Instant joinedAt) {
        var membership = signatures().signMembership(station.id(), station.uid(), groupUid);
        return new GroupMember(
                0,
                station.uid(),
                remoteHost,
                station.name(),
                membership.publicKey(),
                role,
                joinedAt.truncatedTo(ChronoUnit.MILLIS),
                membership.signature(),
                Instant.now());
    }

    private GroupMember signed(Station station, String remoteHost, GroupRole role) {
        return signed(station, remoteHost, role, Instant.now());
    }

    private Roster roster(long version, List<GroupMember> members) {
        var group = new FederationGroup(
                0,
                groupUid,
                "Verbund",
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
        return new Roster(group, members, List.of());
    }

    private List<GroupMember> both() {
        return List.of(
                signed(host, null, GroupRole.MANAGER),
                signed(nextHost, null, GroupRole.MANAGER),
                signed(here, MEMBER_URL, GroupRole.MEMBER),
                signed(alsoHere, MEMBER_URL, GroupRole.MEMBER));
    }

    @Test
    void aStationThatAskedLearnsItGotIn() {
        inbox.receive(hostSeal.seal(roster(1, both()), false));

        verify(notices).requestAnswered(here.uid(), groupUid, "Verbund", true);
        verify(notices, never()).requestAnswered(alsoHere.uid(), groupUid, "Verbund", true);
    }

    @Test
    void aStationThatJoinedInTheCallItselfOrLongBeforeLearnsNothing() {
        acting.during(groupUid, here.uid(), () -> inbox.receive(hostSeal.seal(roster(1, both()), false)));
        verify(notices, never()).requestAnswered(any(), any(), anyString(), anyBoolean());

        joins.open(alsoHere.id(), groupUid, HOST_URL);
        var earlier = List.of(
                signed(host, null, GroupRole.MANAGER),
                signed(nextHost, null, GroupRole.MANAGER),
                signed(here, MEMBER_URL, GroupRole.MEMBER),
                signed(alsoHere, MEMBER_URL, GroupRole.MEMBER, Instant.now().minus(Duration.ofDays(3))));
        inbox.receive(hostSeal.seal(roster(2, earlier), false));
        verify(notices, never()).requestAnswered(any(), any(), anyString(), anyBoolean());
    }

    @Test
    void aStationDroppedFromTheRosterLearnsItWasRemovedUnlessItLeft() {
        inbox.receive(hostSeal.seal(roster(1, both()), false));
        reset(notices);

        var withoutAlsoHere = List.of(
                signed(host, null, GroupRole.MANAGER),
                signed(nextHost, null, GroupRole.MANAGER),
                signed(here, MEMBER_URL, GroupRole.MEMBER));
        inbox.receive(hostSeal.seal(roster(2, withoutAlsoHere), false));
        verify(notices).removed(alsoHere.uid(), "Verbund");

        var withoutAnyone = List.of(signed(host, null, GroupRole.MANAGER), signed(nextHost, null, GroupRole.MANAGER));
        acting.during(groupUid, here.uid(), () -> inbox.receive(hostSeal.seal(roster(3, withoutAnyone), false)));
        verify(notices, never()).removed(here.uid(), "Verbund");
    }

    @Test
    void theMembersHereLearnTheGroupWasDissolved() {
        inbox.receive(hostSeal.seal(roster(1, both()), false));
        reset(notices);

        acting.during(groupUid, here.uid(), () -> inbox.receive(hostSeal.seal(roster(2, both()), true)));

        verify(notices).dissolved(List.of(alsoHere.uid()), "Verbund");
        verify(notices, never()).removed(any(), anyString());
    }

    @Test
    void theMembersHereLearnWhichStationHostsTheGroupNow() {
        inbox.receive(hostSeal.seal(roster(1, both()), false));
        reset(notices);

        inbox.receive(hostSeal.sealHandover(
                roster(1, both()),
                2,
                nextHost.uid(),
                TestStationKeys.signer().ensurePublicKey(nextHost.id()),
                HOST_URL));

        @SuppressWarnings("unchecked")
        ArgumentCaptor<Collection<UUID>> told = ArgumentCaptor.forClass(Collection.class);
        verify(notices).hostChanged(told.capture(), eq(groupUid), eq("Verbund"), eq(nextHost.name()));
        assertEquals(Set.of(here.uid(), alsoHere.uid()), Set.copyOf(told.getValue()));
    }

    @Test
    void aPushArrivingBeforeTheAnswerToTheStationsOwnLeaveIsNoRemoval() {
        inbox.receive(hostSeal.seal(roster(1, both()), false));
        reset(notices);
        var withoutHere = List.of(
                signed(host, null, GroupRole.MANAGER),
                signed(nextHost, null, GroupRole.MANAGER),
                signed(alsoHere, MEMBER_URL, GroupRole.MEMBER));

        acting.during(groupUid, here.uid(), () -> {
            inbox.receive(hostSeal.seal(roster(2, withoutHere), false));
            return inbox.receive(hostSeal.seal(roster(2, withoutHere), false));
        });

        verify(notices, never()).removed(any(), anyString());
    }

    @Test
    void aSecondRosterOfTheSameVersionNotifiesNobodyAgain() {
        inbox.receive(hostSeal.seal(roster(1, both()), false));
        inbox.receive(hostSeal.seal(roster(1, both()), false));

        verify(notices).requestAnswered(here.uid(), groupUid, "Verbund", true);
    }
}
