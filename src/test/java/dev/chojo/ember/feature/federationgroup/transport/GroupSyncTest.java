/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federationgroup.transport;

import dev.chojo.ember.feature.federationgroup.entity.FederationGroup;
import dev.chojo.ember.feature.federationgroup.entity.GroupJoin;
import dev.chojo.ember.feature.federationgroup.entity.GroupJoinPolicy;
import dev.chojo.ember.feature.federationgroup.repository.FederationGroupRepository;
import dev.chojo.ember.feature.federationgroup.repository.GroupJoinRepository;
import dev.chojo.ember.feature.federationgroup.service.FederationGroupService;
import dev.chojo.ember.feature.federationgroup.service.GroupPairing;
import dev.chojo.ember.feature.station.entity.DiscoveryVisibility;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** The rounds that keep copies of groups current: fetching old rosters, and a failing host tried later. */
class GroupSyncTest {
    private final FederationGroupRepository groups = mock(FederationGroupRepository.class);
    private final RemoteGroupMembership remote = mock(RemoteGroupMembership.class);
    private final FederationGroupService service = mock(FederationGroupService.class);
    private final GroupJoinRepository joins = mock(GroupJoinRepository.class);
    private final GroupPairConfirmer confirmer = mock(GroupPairConfirmer.class);
    private final GroupPairing pairing = mock(GroupPairing.class);
    private final GroupSync sync =
            new GroupSync(groups, joins, remote, service, confirmer, pairing, mock(GroupHandovers.class));

    private static FederationGroup copy(int id) {
        return new FederationGroup(
                id,
                UUID.randomUUID(),
                "Kreis",
                "",
                null,
                UUID.randomUUID(),
                "https://host.example",
                "key",
                1,
                GroupJoinPolicy.REQUEST,
                DiscoveryVisibility.NONE,
                Set.of(),
                Instant.now(),
                Instant.now());
    }

    @Test
    void everyOldCopyIsFetchedAndAFailureWaitsForALaterRound() {
        var now = Instant.now();
        var answering = copy(1);
        var silent = copy(2);
        when(groups.findMirrorsFetchedBefore(now.minus(GroupSync.PULL_AFTER))).thenReturn(List.of(silent, answering));
        when(remote.pull(silent)).thenThrow(new IllegalStateException("no answer"));

        sync.pullDue(now);

        verify(remote).pull(answering);
        verify(groups).markFetched(silent.id());
        verify(groups, never()).markFetched(answering.id());
    }

    @Test
    void openRequestsAreFollowedUpAndOldOnesGivenUp() {
        var now = Instant.now();
        var answering = new GroupJoin(1, 1, UUID.randomUUID(), "https://host.example", now, null);
        var silent = new GroupJoin(2, 1, UUID.randomUUID(), "https://host.example", now, null);
        when(joins.findDue(now.minus(GroupSync.FOLLOW_UP_AFTER))).thenReturn(List.of(silent, answering));
        doThrow(new IllegalStateException("no answer")).when(remote).followUp(silent);

        sync.followUpJoins(now);

        verify(joins).closeOpenedBefore(now.minus(GroupJoin.FOLLOWED_FOR));
        verify(remote).followUp(answering);
    }

    @Test
    void everyRoundIsScheduled() {
        assertEquals(6, sync.scheduledTasks().size());
    }
}
