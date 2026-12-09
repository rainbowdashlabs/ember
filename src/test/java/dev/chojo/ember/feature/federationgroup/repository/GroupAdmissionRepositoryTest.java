/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federationgroup.repository;

import dev.chojo.ember.feature.federation.contract.FederationContractVersions;
import dev.chojo.ember.feature.federationgroup.entity.FederationGroup;
import dev.chojo.ember.feature.federationgroup.entity.GroupInvite;
import dev.chojo.ember.feature.federationgroup.entity.GroupJoinPolicy;
import dev.chojo.ember.feature.federationgroup.entity.GroupJoinRequest;
import dev.chojo.ember.feature.federationgroup.entity.GroupRequestStatus;
import dev.chojo.ember.feature.station.entity.DiscoveryVisibility;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * How stations get into a federation group, as it is stored: requests recorded, answered once, declined for
 * their age and swept away; invites issued, used once and withdrawn.
 */
class GroupAdmissionRepositoryTest extends RepositoryTestBase {
    private final FederationGroupRepository groups = new FederationGroupRepository();
    private final GroupAdmissionRepository repository = new GroupAdmissionRepository();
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

    private GroupJoinRequest request(UUID station) {
        return repository.recordRequest(
                group.id(),
                new GroupAdmissionRepository.NewRequest(
                        station,
                        "https://peer.example",
                        "Wache Nord",
                        "station-key",
                        "instance-key",
                        FederationContractVersions.current(),
                        "Hallo",
                        "membership"));
    }

    @Test
    void aRequestKeepsWhatItCarried() {
        var station = UUID.randomUUID();

        var request = request(station);

        assertEquals(GroupRequestStatus.PENDING, request.status());
        assertEquals("Hallo", request.message());
        assertEquals("membership", request.membershipSignature());
        assertEquals(FederationContractVersions.current(), request.contract());
        assertEquals(request, repository.findRequest(request.id()).orElseThrow());
        assertEquals(request, repository.findRequest(group.id(), station).orElseThrow());
        assertEquals(List.of(request), repository.findPending(group.id()));
        assertEquals(1, repository.countPending(group.id()));
    }

    @Test
    void aStationFindsItsRequestsThatStillWait() {
        var station = UUID.randomUUID();
        var waiting = request(station);
        var other = request(UUID.randomUUID());

        assertEquals(List.of(waiting), repository.findPendingOfStation(station));
        repository.answer(waiting.id(), GroupRequestStatus.DECLINED, UUID.randomUUID());
        assertTrue(repository.findPendingOfStation(station).isEmpty());
        assertEquals(List.of(other), repository.findPendingOfStation(other.stationUid()));
    }

    @Test
    void aRequestIsAnsweredOnceAndStartsOverWhenSentAgain() {
        var station = UUID.randomUUID();
        var manager = UUID.randomUUID();
        var request = request(station);

        assertTrue(repository.answer(request.id(), GroupRequestStatus.DECLINED, manager));
        assertFalse(repository.answer(request.id(), GroupRequestStatus.ACCEPTED, manager));
        var declined = repository.findRequest(request.id()).orElseThrow();
        assertEquals(GroupRequestStatus.DECLINED, declined.status());
        assertEquals(manager, declined.answeredBy());
        assertTrue(declined.coolingDown(Instant.now()));
        assertFalse(declined.coolingDown(Instant.now().plus(GroupJoinRequest.DECLINE_COOLDOWN)));
        assertEquals(0, repository.countPending(group.id()));

        var again = request(station);
        assertEquals(request.id(), again.id());
        assertEquals(GroupRequestStatus.PENDING, again.status());
        assertNull(again.answeredBy());
    }

    @Test
    void onlyAWaitingRequestIsClosedWhenTheStationGotInAnotherWay() {
        var waiting = request(UUID.randomUUID());
        var answered = request(UUID.randomUUID());
        repository.answer(answered.id(), GroupRequestStatus.DECLINED, UUID.randomUUID());

        assertTrue(repository.deletePendingRequest(group.id(), waiting.stationUid()));
        assertFalse(repository.deletePendingRequest(group.id(), waiting.stationUid()));
        assertFalse(repository.deletePendingRequest(group.id(), answered.stationUid()));
        assertTrue(repository.findRequest(answered.id()).isPresent());
    }

    @Test
    void oldRequestsAreDeclinedAndAnsweredOnesSweptAway() {
        var request = request(UUID.randomUUID());

        assertTrue(repository.declineWaitingSince(Instant.now().minus(Duration.ofHours(1)), Instant.now()).stream()
                .noneMatch(one -> one.id() == request.id()));
        var declined = repository.declineWaitingSince(Instant.now().plus(Duration.ofMinutes(1)), Instant.now()).stream()
                .filter(one -> one.id() == request.id())
                .findFirst()
                .orElseThrow();
        assertEquals(GroupRequestStatus.DECLINED, declined.status());

        repository.deleteAnsweredBefore(Instant.now().minus(Duration.ofHours(1)));
        assertTrue(repository.findRequest(request.id()).isPresent());
        assertTrue(repository.deleteAnsweredBefore(Instant.now().plus(Duration.ofMinutes(1))) >= 1);
        assertTrue(repository.findRequest(request.id()).isEmpty());
    }

    @Test
    void anInviteAdmitsOneStation() {
        var manager = UUID.randomUUID();
        var invite = repository.createInvite(
                group.id(), "hash-one", manager, Instant.now().plus(GroupInvite.LIFETIME));

        assertTrue(invite.open(Instant.now()));
        assertEquals(invite, repository.findInvite("hash-one").orElseThrow());
        assertEquals(List.of(invite), repository.findOpenInvites(group.id()));

        var joining = UUID.randomUUID();
        assertTrue(repository.useInvite(invite.id(), joining));
        assertFalse(repository.useInvite(invite.id(), UUID.randomUUID()));
        assertFalse(repository.deleteInvite(group.id(), invite.id()), "a used invite stays as the record");
        var used = repository.findInvite("hash-one").orElseThrow();
        assertEquals(joining, used.usedBy());
        assertFalse(used.open(Instant.now()));
        assertTrue(repository.findOpenInvites(group.id()).isEmpty());
    }

    @Test
    void expiredInvitesAdmitNobodyAndAreSweptAway() {
        var expired = repository.createInvite(
                group.id(), "hash-expired", UUID.randomUUID(), Instant.now().minus(Duration.ofMinutes(1)));
        var open = repository.createInvite(
                group.id(), "hash-open", UUID.randomUUID(), Instant.now().plus(Duration.ofDays(1)));

        assertFalse(repository.useInvite(expired.id(), UUID.randomUUID()));
        assertEquals(List.of(open), repository.findOpenInvites(group.id()));
        assertTrue(repository.deleteClosedBefore(Instant.now()) >= 1);
        assertTrue(repository.findInvite("hash-expired").isEmpty());
        assertTrue(repository.findInvite("hash-open").isPresent());

        assertFalse(repository.deleteInvite(-1, open.id()));
        assertTrue(repository.deleteInvite(group.id(), open.id()));
        assertTrue(repository.findInvite("hash-open").isEmpty());
    }
}
