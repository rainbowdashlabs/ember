/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federationgroup.repository;

import dev.chojo.ember.feature.federation.entity.CapabilityType;
import dev.chojo.ember.feature.federation.repository.FederationRepository;
import dev.chojo.ember.feature.federationgroup.entity.GroupJoinPolicy;
import dev.chojo.ember.feature.federationgroup.entity.GroupRole;
import dev.chojo.ember.feature.station.entity.DiscoveryVisibility;
import dev.chojo.ember.feature.station.entity.Station;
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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Federation groups as they are stored: created on their host, mirrored from a roster only when it is newer,
 * changed, moved, and holding pairs.
 */
class FederationGroupRepositoryTest extends RepositoryTestBase {
    private static final FederationGroupRepository.Settings SETTINGS = new FederationGroupRepository.Settings(
            "Kreisverband",
            "Alle Wehren im Kreis",
            GroupJoinPolicy.REQUEST,
            DiscoveryVisibility.PUBLIC,
            Set.of(CapabilityType.EVENT_SHARE, CapabilityType.NEWS_SHARE));

    private final FederationGroupRepository repository = new FederationGroupRepository();
    private final GroupMembershipRepository memberships = new GroupMembershipRepository();
    private final FederationRepository partners = new FederationRepository();
    private Station host;
    private Station other;

    @BeforeEach
    void setup() {
        host = stationRepo.create("GroupRepo Host " + UUID.randomUUID());
        other = stationRepo.create("GroupRepo Other " + UUID.randomUUID());
    }

    @AfterEach
    void cleanup() {
        stationRepo.delete(host.id());
        stationRepo.delete(other.id());
    }

    private FederationGroupRepository.Host hostHere() {
        return new FederationGroupRepository.Host(host.uid(), null, "host-key");
    }

    @Test
    void aCreatedGroupIsHostedHereAtItsFirstVersion() {
        var uid = UUID.randomUUID();

        var group = repository.create(uid, hostHere(), SETTINGS);

        assertEquals(uid, group.uid());
        assertTrue(group.hostedHere());
        assertEquals(1, group.rosterVersion());
        assertEquals(SETTINGS.intendedCapabilities(), group.intendedCapabilities());
        assertEquals(DiscoveryVisibility.PUBLIC, group.discoveryVisibility());
        assertNull(group.rosterFetchedAt());
        assertEquals(group, repository.findById(group.id()).orElseThrow());
        assertEquals(group, repository.findByUid(uid).orElseThrow());
        assertTrue(repository.findHostedHere().contains(group));
        repository.delete(group.id());
        assertTrue(repository.findByUid(uid).isEmpty());
    }

    @Test
    void aMirrorTakesOnlyANewerRoster() {
        var uid = UUID.randomUUID();
        var elsewhere = new FederationGroupRepository.Host(UUID.randomUUID(), "https://host.example", "their-key");

        var first = repository.saveMirror(uid, elsewhere, SETTINGS, null, 3).orElseThrow();
        var renamed = new FederationGroupRepository.Settings(
                "Umbenannt", "", GroupJoinPolicy.INVITE, DiscoveryVisibility.NONE, Set.of());
        var older = repository.saveMirror(uid, elsewhere, renamed, "logo", 2);
        var newer = repository.saveMirror(uid, elsewhere, renamed, "logo", 4).orElseThrow();

        assertFalse(first.hostedHere());
        assertEquals(3, first.rosterVersion());
        assertNotNull(first.rosterFetchedAt());
        assertTrue(older.isEmpty());
        assertEquals(first.id(), newer.id());
        assertEquals("Umbenannt", newer.name());
        assertEquals("logo", newer.logoKey());
        assertEquals(GroupJoinPolicy.INVITE, newer.joinPolicy());
        assertEquals(Set.of(), newer.intendedCapabilities());
        assertFalse(repository.findHostedHere().contains(newer));
        repository.delete(newer.id());
    }

    @Test
    void aRosterNeverReplacesAGroupHostedHere() {
        var hosted = repository.create(UUID.randomUUID(), hostHere(), SETTINGS);
        var elsewhere = new FederationGroupRepository.Host(UUID.randomUUID(), "https://host.example", "their-key");

        assertTrue(repository
                .saveMirror(hosted.uid(), elsewhere, SETTINGS, null, 99)
                .isEmpty());
        assertEquals(hosted, repository.findById(hosted.id()).orElseThrow());
        assertThrows(
                IllegalArgumentException.class,
                () -> repository.saveMirror(UUID.randomUUID(), hostHere(), SETTINGS, null, 1));
        repository.delete(hosted.id());
    }

    @Test
    void mirrorsAreDueOnceTheirRosterIsOld() {
        var elsewhere = new FederationGroupRepository.Host(UUID.randomUUID(), "https://host.example", "their-key");
        var mirror = repository
                .saveMirror(UUID.randomUUID(), elsewhere, SETTINGS, null, 1)
                .orElseThrow();
        var hosted = repository.create(UUID.randomUUID(), hostHere(), SETTINGS);
        repository.markFetched(mirror.id());

        var due = repository.findMirrorsFetchedBefore(Instant.now().plus(1, ChronoUnit.MINUTES));
        var notDue = repository.findMirrorsFetchedBefore(Instant.now().minus(1, ChronoUnit.HOURS));

        assertTrue(due.stream().anyMatch(group -> group.id() == mirror.id()));
        assertTrue(due.stream().noneMatch(group -> group.id() == hosted.id()));
        assertTrue(notDue.stream().noneMatch(group -> group.id() == mirror.id()));
        repository.delete(mirror.id());
        repository.delete(hosted.id());
    }

    @Test
    void settingsLogoVersionAndHostChange() {
        var group = repository.create(UUID.randomUUID(), hostHere(), SETTINGS);
        var changed = new FederationGroupRepository.Settings(
                "Neu", "Text", GroupJoinPolicy.INVITE, DiscoveryVisibility.INSTANCE, Set.of(CapabilityType.KB_SHARE));

        assertTrue(repository.updateSettings(group.id(), changed));
        repository.setLogo(group.id(), "groups/logo.png");
        assertEquals(2, repository.raiseVersion(group.id()).orElseThrow());
        assertEquals(3, repository.raiseVersion(group.id()).orElseThrow());
        assertTrue(repository.raiseVersion(-1).isEmpty());
        repository.moveHost(
                group.id(), new FederationGroupRepository.Host(other.uid(), "https://next.example", "next-key"));

        var now = repository.findById(group.id()).orElseThrow();
        assertEquals("Neu", now.name());
        assertEquals(DiscoveryVisibility.INSTANCE, now.discoveryVisibility());
        assertEquals(Set.of(CapabilityType.KB_SHARE), now.intendedCapabilities());
        assertEquals("groups/logo.png", now.logoKey());
        assertEquals(3, now.rosterVersion());
        assertEquals(other.uid(), now.hostStationUid());
        assertEquals("next-key", now.hostPublicKey());
        assertFalse(now.hostedHere());
        assertFalse(repository.updateSettings(-1, changed));
        repository.delete(group.id());
    }

    @Test
    void aStationListsTheGroupsItIsAMemberOf() {
        var first = repository.create(UUID.randomUUID(), hostHere(), SETTINGS);
        var second = repository.create(
                UUID.randomUUID(),
                hostHere(),
                new FederationGroupRepository.Settings(
                        "Anderer Verband", "", GroupJoinPolicy.REQUEST, DiscoveryVisibility.NONE, Set.of()));
        memberships.saveMember(first.id(), member(other.uid()));
        memberships.saveMember(second.id(), member(other.uid()));
        memberships.saveMember(first.id(), member(host.uid()));

        assertEquals(
                List.of(second.id(), first.id()),
                repository.findOfStation(other.uid()).stream()
                        .map(group -> group.id())
                        .toList());
        assertEquals(
                List.of(first.id()),
                repository.findOfStation(host.uid()).stream()
                        .map(group -> group.id())
                        .toList());
        repository.delete(first.id());
        repository.delete(second.id());
    }

    @Test
    void groupsHoldPairsUntilTheyLetGo() {
        var first = repository.create(UUID.randomUUID(), hostHere(), SETTINGS);
        var second = repository.create(UUID.randomUUID(), hostHere(), SETTINGS);
        var pair = partners.createGroupPartner(host.id(), other.uid(), null, null, null, other.name())
                .orElseThrow();

        repository.link(pair.id(), first.id());
        repository.link(pair.id(), first.id());
        repository.link(pair.id(), second.id());

        assertEquals(2, repository.findHolding(pair.id()).size());
        assertEquals(List.of(pair.id()), repository.findHeldPartnerIds(first.id()));
        assertTrue(repository.unlink(pair.id(), first.id()));
        assertFalse(repository.unlink(pair.id(), first.id()));
        assertEquals(
                List.of(second.id()),
                repository.findHolding(pair.id()).stream()
                        .map(group -> group.id())
                        .toList());

        repository.delete(second.id());
        assertTrue(repository.findHolding(pair.id()).isEmpty());
        assertTrue(partners.findPartnerById(pair.id()).isPresent());
        partners.deletePartner(pair.id());
        repository.delete(first.id());
    }

    @Test
    void theGroupsHoldingSeveralPairsAreFoundAtOnce() {
        var first = repository.create(UUID.randomUUID(), hostHere(), visible("Alpha", DiscoveryVisibility.NONE));
        var second = repository.create(UUID.randomUUID(), hostHere(), visible("beta", DiscoveryVisibility.NONE));
        var pair = partners.createGroupPartner(host.id(), other.uid(), null, null, null, other.name())
                .orElseThrow();
        var unheld = partners.createGroupPartner(other.id(), host.uid(), null, null, null, host.name())
                .orElseThrow();
        repository.link(pair.id(), second.id());
        repository.link(pair.id(), first.id());

        var holding = repository.findHolding(List.of(pair.id(), unheld.id()));

        assertEquals(
                List.of(first.uid(), second.uid()),
                holding.get(pair.id()).stream().map(group -> group.uid()).toList());
        assertFalse(holding.containsKey(unheld.id()));
        assertTrue(repository.findHolding(List.<Integer>of()).isEmpty());
        partners.deletePartner(pair.id());
        partners.deletePartner(unheld.id());
        repository.delete(first.id());
        repository.delete(second.id());
    }

    @Test
    void discoveryListsTheHostedGroupsOfTheVisibilitiesAskedForWithHostNameAndMemberCount() {
        var open = repository.create(UUID.randomUUID(), hostHere(), visible("Offen", DiscoveryVisibility.PUBLIC));
        var local = repository.create(UUID.randomUUID(), hostHere(), visible("Intern", DiscoveryVisibility.INSTANCE));
        var hidden = repository.create(UUID.randomUUID(), hostHere(), visible("Still", DiscoveryVisibility.NONE));
        var mirror = repository
                .saveMirror(
                        UUID.randomUUID(),
                        new FederationGroupRepository.Host(UUID.randomUUID(), "https://host.example", "their-key"),
                        visible("Fremd", DiscoveryVisibility.PUBLIC),
                        null,
                        1)
                .orElseThrow();
        memberships.saveMember(open.id(), member(host.uid()));
        memberships.saveMember(open.id(), member(other.uid()));
        var ours = Set.of(open.uid(), local.uid(), hidden.uid(), mirror.uid());

        var publicOnly = repository.findHostedListed(Set.of(DiscoveryVisibility.PUBLIC)).stream()
                .filter(listed -> ours.contains(listed.group().uid()))
                .toList();
        var onThisInstance =
                repository.findHostedListed(Set.of(DiscoveryVisibility.INSTANCE, DiscoveryVisibility.PUBLIC)).stream()
                        .filter(listed -> ours.contains(listed.group().uid()))
                        .map(listed -> listed.group().uid())
                        .toList();

        assertEquals(1, publicOnly.size());
        assertEquals(open.uid(), publicOnly.getFirst().group().uid());
        assertEquals(2, publicOnly.getFirst().memberCount());
        assertEquals(host.name(), publicOnly.getFirst().hostStationName());
        assertEquals(host.id(), publicOnly.getFirst().hostStationId());
        assertEquals(List.of(local.uid(), open.uid()), onThisInstance);
        for (var group : List.of(open, local, hidden, mirror)) {
            repository.delete(group.id());
        }
    }

    private static FederationGroupRepository.Settings visible(String name, DiscoveryVisibility visibility) {
        return new FederationGroupRepository.Settings(
                name, "", GroupJoinPolicy.REQUEST, visibility, Set.of(CapabilityType.EVENT_SHARE));
    }

    private static GroupMembershipRepository.NewMember member(UUID stationUid) {
        return new GroupMembershipRepository.NewMember(
                stationUid, null, "Wache", "key", GroupRole.MEMBER, Instant.now(), "signature");
    }
}
