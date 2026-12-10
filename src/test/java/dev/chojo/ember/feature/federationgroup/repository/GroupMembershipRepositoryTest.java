/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federationgroup.repository;

import dev.chojo.ember.feature.federationgroup.entity.FederationGroup;
import dev.chojo.ember.feature.federationgroup.entity.GroupExclusion;
import dev.chojo.ember.feature.federationgroup.entity.GroupJoinPolicy;
import dev.chojo.ember.feature.federationgroup.entity.GroupMember;
import dev.chojo.ember.feature.federationgroup.entity.GroupRole;
import dev.chojo.ember.feature.station.entity.DiscoveryVisibility;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Who belongs to a federation group as it is stored: members written and replaced from a roster, roles, when
 * an instance was last heard from, the "not paired" marks and the bans.
 */
class GroupMembershipRepositoryTest extends RepositoryTestBase {
    private final FederationGroupRepository groups = new FederationGroupRepository();
    private final GroupMembershipRepository repository = new GroupMembershipRepository();
    private FederationGroup group;

    @BeforeEach
    void setup() {
        group = groups.create(
                UUID.randomUUID(),
                new FederationGroupRepository.Host(UUID.randomUUID(), null, "host-key"),
                new FederationGroupRepository.Settings(
                        "Verband", "", GroupJoinPolicy.REQUEST, DiscoveryVisibility.NONE, Set.of()));
    }

    @AfterEach
    void cleanup() {
        groups.delete(group.id());
    }

    private static GroupMembershipRepository.NewMember member(
            UUID uid, String name, GroupRole role, String remoteHost) {
        return new GroupMembershipRepository.NewMember(
                uid,
                remoteHost,
                name,
                "key-" + name,
                role,
                Instant.now().truncatedTo(ChronoUnit.MILLIS),
                "sig-" + name);
    }

    @Test
    void membersAreListedManagersFirstThenByName() {
        var zulu = member(UUID.randomUUID(), "Zulu", GroupRole.MANAGER, null);
        var alpha = member(UUID.randomUUID(), "alpha", GroupRole.MEMBER, "https://a.example");
        var bravo = member(UUID.randomUUID(), "Bravo", GroupRole.MEMBER, null);
        repository.saveMember(group.id(), alpha);
        repository.saveMember(group.id(), zulu);
        repository.saveMember(group.id(), bravo);

        var members = repository.findMembers(group.id());

        assertEquals(
                List.of("Zulu", "alpha", "Bravo"),
                members.stream().map(GroupMember::stationName).toList());
        var found = repository.findMember(group.id(), alpha.stationUid()).orElseThrow();
        assertEquals("https://a.example", found.remoteHost());
        assertEquals("key-alpha", found.stationPublicKey());
        assertEquals("sig-alpha", found.membershipSignature());
        assertFalse(found.local());
        assertTrue(members.getFirst().manager());
        assertEquals(3, repository.countMembers(group.id()));
        assertEquals(1, repository.countGroupsOf(alpha.stationUid()));
    }

    @Test
    void aRosterReplacesTheMembers() {
        var kept = member(UUID.randomUUID(), "Bleibt", GroupRole.MEMBER, null);
        var gone = member(UUID.randomUUID(), "Geht", GroupRole.MEMBER, null);
        repository.saveMember(group.id(), kept);
        repository.saveMember(group.id(), gone);
        var renamed = member(kept.stationUid(), "Umbenannt", GroupRole.MANAGER, "https://moved.example");
        var added = member(UUID.randomUUID(), "Neu", GroupRole.MEMBER, null);

        repository.replaceMembers(group.id(), List.of(renamed, added));

        var members = repository.findMembers(group.id());
        assertEquals(
                List.of("Umbenannt", "Neu"),
                members.stream().map(GroupMember::stationName).toList());
        assertEquals("https://moved.example", members.getFirst().remoteHost());
        assertTrue(repository.findMember(group.id(), gone.stationUid()).isEmpty());

        repository.replaceMembers(group.id(), List.of());
        assertEquals(0, repository.countMembers(group.id()));
    }

    @Test
    void rolesChangeAndMembersLeave() {
        var station = member(UUID.randomUUID(), "Wache", GroupRole.MEMBER, null);
        repository.saveMember(group.id(), station);

        assertTrue(repository.setRole(group.id(), station.stationUid(), GroupRole.MANAGER));
        assertTrue(repository
                .findMember(group.id(), station.stationUid())
                .orElseThrow()
                .manager());
        assertFalse(repository.setRole(group.id(), UUID.randomUUID(), GroupRole.MANAGER));
        assertTrue(repository.removeMember(group.id(), station.stationUid()));
        assertFalse(repository.removeMember(group.id(), station.stationUid()));
    }

    @Test
    void membersOfAnInstanceUnheardOfForLongAreFound() {
        var remote = member(UUID.randomUUID(), "Fern", GroupRole.MEMBER, "https://far.example");
        var local = member(UUID.randomUUID(), "Nah", GroupRole.MEMBER, null);
        repository.saveMember(group.id(), remote);
        repository.saveMember(group.id(), local);
        var later = Instant.now().plus(1, ChronoUnit.MINUTES);

        assertEquals(
                List.of(remote.stationUid()),
                repository.findUnseenSince(group.id(), later).stream()
                        .map(GroupMember::stationUid)
                        .toList());

        repository.markSeen(group.id(), "https://far.example");
        var seen = repository
                .findMember(group.id(), remote.stationUid())
                .orElseThrow()
                .lastSeenAt();
        assertTrue(repository.findUnseenSince(group.id(), seen.minusMillis(1)).isEmpty());
    }

    @Test
    void exclusionsAreSetTakenBackAndReplaced() {
        var one = UUID.randomUUID();
        var two = UUID.randomUUID();
        var three = UUID.randomUUID();

        assertTrue(repository.addExclusion(group.id(), one, two));
        assertFalse(repository.addExclusion(group.id(), one, two));
        assertTrue(repository.addExclusion(group.id(), three, one));
        var marks = repository.findExclusions(group.id());
        assertEquals(2, marks.size());
        assertTrue(marks.getFirst().separates(two, one));
        assertFalse(marks.getFirst().separates(two, three));

        assertTrue(repository.removeExclusion(group.id(), one, two));
        assertFalse(repository.removeExclusion(group.id(), one, two));

        repository.removeExclusionsOf(group.id(), one);
        assertTrue(repository.findExclusions(group.id()).isEmpty());

        repository.replaceExclusions(group.id(), List.of(new GroupExclusion(group.id(), two, three, Instant.now())));
        assertEquals(
                List.of(three),
                repository.findExclusions(group.id()).stream()
                        .map(GroupExclusion::excludedStationUid)
                        .toList());
    }

    @Test
    void aBanHoldsUntilLifted() {
        var removed = UUID.randomUUID();
        var manager = UUID.randomUUID();

        repository.ban(group.id(), removed, "Entfernt", manager);
        repository.ban(group.id(), removed, "Entfernt", manager);

        assertTrue(repository.isBanned(group.id(), removed));
        var bans = repository.findBans(group.id());
        assertEquals(1, bans.size());
        assertEquals("Entfernt", bans.getFirst().stationName());
        assertEquals(manager, bans.getFirst().bannedBy());
        assertTrue(repository.liftBan(group.id(), removed));
        assertFalse(repository.liftBan(group.id(), removed));
        assertFalse(repository.isBanned(group.id(), removed));
    }
}
