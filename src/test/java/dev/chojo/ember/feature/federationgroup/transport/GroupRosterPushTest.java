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
import dev.chojo.ember.feature.federationgroup.repository.GroupMembershipRepository;
import dev.chojo.ember.feature.federationgroup.service.Roster;
import dev.chojo.ember.feature.station.entity.DiscoveryVisibility;
import dev.chojo.ember.lifecycle.TaskScheduler;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** A host handing a roster to the instances concerned, once each, and trying again a few times. */
class GroupRosterPushTest {
    private final RosterSeal seal = mock(RosterSeal.class);
    private final GroupHostClient client = mock(GroupHostClient.class);
    private final TaskScheduler scheduler = GroupTransportTestKit.inline();
    private final GroupMembershipRepository memberships = mock(GroupMembershipRepository.class);
    private final GroupRosterPush push = new GroupRosterPush(seal, client, memberships, scheduler);
    private final SignedRoster sealed = new SignedRoster("{}", "sig");

    private static GroupMember member(String remoteHost) {
        return new GroupMember(
                1,
                UUID.randomUUID(),
                remoteHost,
                "Wache",
                "key",
                GroupRole.MEMBER,
                Instant.now(),
                "sig",
                Instant.now());
    }

    private static Roster roster(List<GroupMember> members) {
        var group = new FederationGroup(
                1,
                UUID.randomUUID(),
                "Kreis",
                "",
                null,
                UUID.randomUUID(),
                null,
                "key",
                2,
                GroupJoinPolicy.REQUEST,
                DiscoveryVisibility.NONE,
                Set.of(),
                null,
                Instant.now());
        return new Roster(group, members, List.of());
    }

    @Test
    void everyOtherInstanceHearsOnceIncludingThoseWhoseMembersLeft() {
        var roster = roster(List.of(
                member(null), member("https://a.example"), member("https://a.example/"), member("https://b.example")));
        when(seal.sealAs(roster, false, roster.group().hostStationUid())).thenReturn(sealed);
        when(client.deliver(anyString(), eq(sealed))).thenReturn(GroupHostClient.Delivery.TAKEN);

        push.publish(roster, false, List.of("https://c.example", "https://b.example"));

        verify(client).deliver("https://a.example", sealed);
        verify(client).deliver("https://b.example", sealed);
        verify(client).deliver("https://c.example", sealed);
        verify(client, times(3)).deliver(anyString(), any());
        verify(memberships).markSeen(1, "https://a.example");
        verify(memberships).markSeen(1, "https://c.example");
    }

    @Test
    void aRefusedPushIsNotTriedAgain() {
        var roster = roster(List.of(member("https://a.example")));
        when(seal.sealAs(roster, false, roster.group().hostStationUid())).thenReturn(sealed);
        when(client.deliver(anyString(), any())).thenReturn(GroupHostClient.Delivery.REFUSED);

        push.publish(roster, false, List.of());

        verify(scheduler, never()).later(anyString(), any(), any());
        verify(memberships, never()).markSeen(anyInt(), any());
    }

    @Test
    void aGroupWithOnlyLocalMembersSendsNothing() {
        push.publish(roster(List.of(member(null))), false, List.of());

        verify(seal, never()).sealAs(any(), eq(false), any());
        verify(client, never()).deliver(anyString(), any());
    }

    @Test
    void aPushThatDoesNotArriveIsTriedAgainAndThenGivenUp() {
        var roster = roster(List.of(member("https://a.example")));
        when(seal.sealAs(roster, true, roster.group().hostStationUid())).thenReturn(sealed);
        when(client.deliver(anyString(), any())).thenReturn(GroupHostClient.Delivery.FAILED);
        var retry = ArgumentCaptor.forClass(Runnable.class);

        push.publish(roster, true, List.of());
        for (Duration delay : GroupRosterPush.RETRIES) {
            verify(scheduler).later(eq("federation-group-roster"), eq(delay), retry.capture());
            retry.getValue().run();
        }

        verify(client, times(GroupRosterPush.RETRIES.size() + 1)).deliver("https://a.example", sealed);
    }
}
