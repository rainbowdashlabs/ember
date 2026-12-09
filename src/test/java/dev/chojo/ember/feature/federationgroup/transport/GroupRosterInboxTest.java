/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federationgroup.transport;

import dev.chojo.ember.api.refusal.FederationRefusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.feature.federationgroup.entity.FederationGroup;
import dev.chojo.ember.feature.federationgroup.entity.GroupExclusion;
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

import java.security.KeyPair;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static dev.chojo.ember.feature.federationgroup.transport.GroupTransportTestKit.HOST_URL;
import static dev.chojo.ember.feature.federationgroup.transport.GroupTransportTestKit.MEMBER_URL;
import static dev.chojo.ember.feature.federationgroup.transport.GroupTransportTestKit.SIGNING;
import static dev.chojo.ember.feature.federationgroup.transport.GroupTransportTestKit.api;
import static dev.chojo.ember.feature.federationgroup.transport.GroupTransportTestKit.signatures;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

/**
 * A member instance taking the rosters of a group hosted elsewhere: the first roster trusted on the membership
 * of a station here, later ones only under the host's key, every membership checked, older versions ignored,
 * and the copy dropped once no station here is a member.
 *
 * <p>Both instances share the test database, so the host is played by a station whose roster is sealed under
 * the host's address while this instance goes by the member's address.
 */
class GroupRosterInboxTest extends RepositoryTestBase {
    private final FederationGroupRepository groups = new FederationGroupRepository();
    private final GroupMembershipRepository memberships = new GroupMembershipRepository();
    private final RosterSeal hostSeal = new RosterSeal(TestStationKeys.signer(), SIGNING, stationRepo, api(HOST_URL));
    private final RosterSeal memberSeal =
            new RosterSeal(TestStationKeys.signer(), SIGNING, stationRepo, api(MEMBER_URL));
    private final GroupJoinRepository joins = new GroupJoinRepository();
    private final GroupRosterInbox inbox = new GroupRosterInbox(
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

    private Station host;
    private Station here;
    private Station impostor;
    private UUID groupUid;
    private final KeyPair farKey = GroupTransportTestKit.rsa();
    private final UUID farUid = UUID.randomUUID();

    @BeforeEach
    void setup() {
        host = stationRepo.create("Gastgeber " + UUID.randomUUID());
        here = stationRepo.create("Hier " + UUID.randomUUID());
        impostor = stationRepo.create("Fremd " + UUID.randomUUID());
        groupUid = UUID.randomUUID();
        joins.open(here.id(), groupUid, HOST_URL);
    }

    @AfterEach
    void cleanup() {
        groups.findByUid(groupUid).ifPresent(group -> groups.delete(group.id()));
        List.of(host, here, impostor).forEach(station -> stationRepo.delete(station.id()));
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

    private GroupMember far() {
        return new GroupMember(
                0,
                farUid,
                "https://far.example",
                "Fern",
                GroupTransportTestKit.encoded(farKey),
                GroupRole.MEMBER,
                Instant.now().truncatedTo(ChronoUnit.MILLIS),
                GroupTransportTestKit.membershipOf(groupUid, farUid, farKey),
                Instant.now());
    }

    private Roster roster(Station sealedBy, long version, List<GroupMember> members) {
        var group = new FederationGroup(
                0,
                groupUid,
                "Verbund " + version,
                "",
                null,
                sealedBy.uid(),
                null,
                TestStationKeys.signer().ensurePublicKey(sealedBy.id()),
                version,
                GroupJoinPolicy.REQUEST,
                DiscoveryVisibility.NONE,
                Set.of(),
                null,
                Instant.now());
        return new Roster(group, members, List.of(new GroupExclusion(0, farUid, here.uid(), Instant.now())));
    }

    private List<GroupMember> everyone() {
        return List.of(signed(host, null, GroupRole.MANAGER), signed(here, MEMBER_URL, GroupRole.MEMBER), far());
    }

    private static void refused(Runnable call) {
        assertEquals(
                FederationRefusal.GROUP_ROSTER_NOT_GOOD,
                assertThrows(RefusalResponse.class, call::run).refusal());
    }

    @Test
    void theFirstRosterNamingAStationHereIsTaken() {
        assertEquals(
                GroupRosterInbox.RosterIntake.TAKEN, inbox.receive(hostSeal.seal(roster(host, 3, everyone()), false)));
        assertTrue(joins.findOpen(groupUid).isEmpty(), "the station is in, so its request is closed");

        var copy = groups.findByUid(groupUid).orElseThrow();
        assertEquals(HOST_URL, copy.hostRemoteHost());
        assertEquals(3, copy.rosterVersion());
        var members = memberships.findMembers(copy.id());
        assertEquals(3, members.size());
        assertNull(memberships.findMember(copy.id(), here.uid()).orElseThrow().remoteHost());
        assertEquals(
                HOST_URL,
                memberships.findMember(copy.id(), host.uid()).orElseThrow().remoteHost());
        assertEquals(
                "https://far.example",
                memberships.findMember(copy.id(), farUid).orElseThrow().remoteHost());
        assertEquals(1, memberships.findExclusions(copy.id()).size());
    }

    @Test
    void anOlderOrTheSameVersionChangesNothing() {
        inbox.receive(hostSeal.seal(roster(host, 3, everyone()), false));

        assertEquals(
                GroupRosterInbox.RosterIntake.UNCHANGED,
                inbox.receive(hostSeal.seal(roster(host, 3, everyone()), false)));
        assertEquals(
                GroupRosterInbox.RosterIntake.UNCHANGED,
                inbox.receive(hostSeal.seal(roster(host, 2, everyone()), false)));
        assertEquals("Verbund 3", groups.findByUid(groupUid).orElseThrow().name());
        assertEquals(
                GroupRosterInbox.RosterIntake.TAKEN, inbox.receive(hostSeal.seal(roster(host, 4, everyone()), false)));
        assertEquals("Verbund 4", groups.findByUid(groupUid).orElseThrow().name());
    }

    @Test
    void aLaterRosterCountsOnlyUnderTheHostsKey() {
        inbox.receive(hostSeal.seal(roster(host, 1, everyone()), false));

        refused(() -> inbox.receive(hostSeal.seal(roster(impostor, 2, everyone()), false)));
        var genuine = hostSeal.seal(roster(host, 2, everyone()), false);
        refused(() -> inbox.receive(
                new SignedRoster(genuine.payload().replace("Verbund 2", "Verbund X"), genuine.signature())));
        refused(() -> inbox.receive(new SignedRoster("not json", genuine.signature())));
        assertEquals(1, groups.findByUid(groupUid).orElseThrow().rosterVersion());
    }

    @Test
    void aFirstRosterWithoutAStationHereIsRefused() {
        refused(() -> inbox.receive(
                hostSeal.seal(roster(host, 1, List.of(signed(host, null, GroupRole.MANAGER), far())), false)));

        var stolen = signed(here, MEMBER_URL, GroupRole.MEMBER);
        var otherGroup = groupUid;
        groupUid = UUID.randomUUID();
        var forged = new ArrayList<>(List.of(signed(host, null, GroupRole.MANAGER)));
        forged.add(stolen);
        refused(() -> inbox.receive(hostSeal.seal(roster(host, 1, forged), false)));
        assertTrue(groups.findByUid(groupUid).isEmpty());
        groupUid = otherGroup;
    }

    @Test
    void aFirstRosterIsTakenOnlyForAnOpenRequestToThatHost() {
        joins.close(here.id(), groupUid);
        refused(() -> inbox.receive(hostSeal.seal(roster(host, 1, everyone()), false)));

        joins.open(here.id(), groupUid, "https://elsewhere.example");
        refused(() -> inbox.receive(hostSeal.seal(roster(host, 1, everyone()), false)));
        assertTrue(groups.findByUid(groupUid).isEmpty());
    }

    @Test
    void aRosterSealedBeforeTheRequestDoesNotBringTheGroupBack() {
        var old =
                hostSeal.seal(roster(host, 1, everyone()), false, Instant.now().minus(Duration.ofMinutes(10)));
        refused(() -> inbox.receive(old));

        inbox.receive(hostSeal.seal(roster(host, 1, everyone()), false));
        inbox.receive(hostSeal.seal(roster(host, 2, List.of(signed(host, null, GroupRole.MANAGER), far())), false));
        assertTrue(groups.findByUid(groupUid).isEmpty());
        refused(() -> inbox.receive(old));

        joins.open(here.id(), groupUid, HOST_URL);
        refused(() -> inbox.receive(old));
        assertTrue(groups.findByUid(groupUid).isEmpty());
    }

    @Test
    void aMemberPlacedHereThatIsNoGenuineStationHereIsRefused() {
        var placed = new ArrayList<>(everyone());
        var key = GroupTransportTestKit.rsa();
        var invented = UUID.randomUUID();
        placed.add(new GroupMember(
                0,
                invented,
                MEMBER_URL,
                "Erfunden",
                GroupTransportTestKit.encoded(key),
                GroupRole.MEMBER,
                Instant.now(),
                GroupTransportTestKit.membershipOf(groupUid, invented, key),
                Instant.now()));
        var borrowed = new ArrayList<>(everyone());
        var impostorKey = GroupTransportTestKit.rsa();
        borrowed.add(new GroupMember(
                0,
                impostor.uid(),
                MEMBER_URL,
                impostor.name(),
                GroupTransportTestKit.encoded(impostorKey),
                GroupRole.MEMBER,
                Instant.now(),
                GroupTransportTestKit.membershipOf(groupUid, impostor.uid(), impostorKey),
                Instant.now()));

        refused(() -> inbox.receive(hostSeal.seal(roster(host, 1, placed), false)));
        refused(() -> inbox.receive(hostSeal.seal(roster(host, 1, borrowed), false)));
    }

    @Test
    void aRosterWithAnIncompleteMemberIsRefused() {
        var sealed = hostSeal.seal(roster(host, 1, everyone()), false);
        var broken = sealed.payload().replaceFirst("\"stationPublicKey\":\"[^\"]*\"", "\"stationPublicKey\":null");

        refused(() -> inbox.receive(new SignedRoster(broken, sealed.signature())));
    }

    @Test
    void aRosterTheCopyAlreadyHoldsStillClosesTheRequest() {
        inbox.receive(hostSeal.seal(roster(host, 1, everyone()), false));
        joins.open(here.id(), groupUid, HOST_URL);

        assertEquals(
                GroupRosterInbox.RosterIntake.UNCHANGED,
                inbox.receive(hostSeal.seal(roster(host, 1, everyone()), false)));
        assertTrue(joins.findOpen(groupUid).isEmpty());
    }

    @Test
    void aRosterTheKnownHostSealedMayNameAnotherManagingHost() {
        inbox.receive(hostSeal.seal(roster(host, 1, everyone()), false));
        var farManager = new GroupMember(
                0,
                farUid,
                "https://far.example",
                "Fern",
                GroupTransportTestKit.encoded(farKey),
                GroupRole.MANAGER,
                Instant.now().truncatedTo(ChronoUnit.MILLIS),
                GroupTransportTestKit.membershipOf(groupUid, farUid, farKey),
                Instant.now());
        var next =
                List.of(signed(host, null, GroupRole.MANAGER), signed(here, MEMBER_URL, GroupRole.MEMBER), farManager);

        assertEquals(
                GroupRosterInbox.RosterIntake.TAKEN,
                inbox.receive(hostSeal.sealHandover(
                        roster(host, 1, next),
                        2,
                        farUid,
                        GroupTransportTestKit.encoded(farKey),
                        "https://far.example")));

        var copy = groups.findByUid(groupUid).orElseThrow();
        assertEquals(farUid, copy.hostStationUid());
        assertEquals("https://far.example", copy.hostRemoteHost());
        assertEquals(GroupTransportTestKit.encoded(farKey), copy.hostPublicKey());
        refused(() -> inbox.receive(hostSeal.seal(roster(host, 3, next), false)));
    }

    @Test
    void aRosterNamingAHostThatDoesNotManageTheGroupIsRefused() {
        inbox.receive(hostSeal.seal(roster(host, 1, everyone()), false));

        refused(() -> inbox.receive(hostSeal.sealHandover(
                roster(host, 1, everyone()), 2, farUid, GroupTransportTestKit.encoded(farKey), "https://far.example")));
    }

    @Test
    void aRosterWithAForgedMembershipIsRefused() {
        var members = new ArrayList<>(everyone());
        var genuineFar = far();
        members.set(
                2,
                new GroupMember(
                        0,
                        farUid,
                        genuineFar.remoteHost(),
                        genuineFar.stationName(),
                        GroupTransportTestKit.encoded(GroupTransportTestKit.rsa()),
                        GroupRole.MEMBER,
                        genuineFar.joinedAt(),
                        genuineFar.membershipSignature(),
                        Instant.now()));

        refused(() -> inbox.receive(hostSeal.seal(roster(host, 1, members), false)));
    }

    @Test
    void theCopyGoesWhenNoStationHereIsLeftOrTheGroupEnds() {
        inbox.receive(hostSeal.seal(roster(host, 1, everyone()), false));
        assertEquals(
                GroupRosterInbox.RosterIntake.DROPPED,
                inbox.receive(
                        hostSeal.seal(roster(host, 2, List.of(signed(host, null, GroupRole.MANAGER), far())), false)));
        assertTrue(groups.findByUid(groupUid).isEmpty());

        joins.open(here.id(), groupUid, HOST_URL);
        inbox.receive(hostSeal.seal(roster(host, 3, everyone()), false));
        assertEquals(
                GroupRosterInbox.RosterIntake.DROPPED, inbox.receive(hostSeal.seal(roster(host, 4, everyone()), true)));
        assertTrue(groups.findByUid(groupUid).isEmpty());
    }

    @Test
    void aRosterOfAGroupThisInstanceHostsIsLeftAlone() {
        assertEquals(
                GroupRosterInbox.RosterIntake.HOSTED_HERE,
                inbox.receive(memberSeal.seal(roster(host, 1, everyone()), false)));
        assertTrue(groups.findByUid(groupUid).isEmpty());
    }
}
