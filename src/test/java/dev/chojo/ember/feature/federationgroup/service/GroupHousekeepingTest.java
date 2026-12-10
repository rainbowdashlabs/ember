/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federationgroup.service;

import dev.chojo.ember.feature.federationgroup.entity.GroupJoinPolicy;
import dev.chojo.ember.feature.federationgroup.entity.GroupJoinRequest;
import dev.chojo.ember.feature.federationgroup.entity.GroupRequestStatus;
import dev.chojo.ember.feature.federationgroup.repository.FederationGroupRepository;
import dev.chojo.ember.feature.federationgroup.repository.GroupAdmissionRepository;
import dev.chojo.ember.feature.federationgroup.repository.GroupHandoverRepository;
import dev.chojo.ember.feature.station.entity.DiscoveryVisibility;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The sweep over the admissions of hosted groups, run as if time had passed. */
class GroupHousekeepingTest extends RepositoryTestBase {
    private final FederationGroupRepository groups = new FederationGroupRepository();
    private final GroupAdmissionRepository admissions = new GroupAdmissionRepository();
    private final GroupHousekeeping housekeeping = new GroupHousekeeping(admissions, new GroupHandoverRepository());

    @Test
    void oldRequestsAreDeclinedKeptThroughTheCooldownAndThenGo() {
        var group = groups.create(
                UUID.randomUUID(),
                new FederationGroupRepository.Host(UUID.randomUUID(), null, "key"),
                new FederationGroupRepository.Settings(
                        "Verbund", "", GroupJoinPolicy.REQUEST, DiscoveryVisibility.NONE, Set.of()));
        var request = admissions.recordRequest(
                group.id(),
                new GroupAdmissionRepository.NewRequest(
                        UUID.randomUUID(), null, "Wache", "key", null, null, "", "sig"));
        var invite = admissions.createInvite(
                group.id(),
                "housekeeping-" + UUID.randomUUID(),
                UUID.randomUUID(),
                Instant.now().plus(Duration.ofDays(1)));

        housekeeping.sweep(Instant.now());
        assertEquals(
                GroupRequestStatus.PENDING,
                admissions.findRequest(request.id()).orElseThrow().status());

        assertTrue(admissions.findInvite(invite.tokenHash()).isPresent());

        var declinedAt = Instant.now().plus(GroupJoinRequest.MAX_WAIT).plus(Duration.ofMinutes(1));
        housekeeping.sweep(declinedAt);
        assertEquals(
                GroupRequestStatus.DECLINED,
                admissions.findRequest(request.id()).orElseThrow().status());

        housekeeping.sweep(declinedAt.plus(GroupJoinRequest.DECLINE_COOLDOWN).minus(Duration.ofMinutes(1)));
        assertTrue(admissions.findRequest(request.id()).isPresent(), "kept through its cooldown");

        housekeeping.sweep(declinedAt.plus(GroupJoinRequest.DECLINE_COOLDOWN).plus(Duration.ofMinutes(1)));
        assertTrue(admissions.findRequest(request.id()).isEmpty());
        assertTrue(admissions.findInvite(invite.tokenHash()).isEmpty());
        assertEquals(1, housekeeping.scheduledTasks().size());
        groups.delete(group.id());
    }
}
