/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federationgroup.transport;

import dev.chojo.ember.feature.federation.entity.CapabilityType;
import dev.chojo.ember.feature.federationgroup.entity.GroupBan;
import dev.chojo.ember.feature.federationgroup.entity.GroupInvite;
import dev.chojo.ember.feature.federationgroup.entity.GroupJoinPolicy;
import dev.chojo.ember.feature.federationgroup.entity.GroupJoinRequest;
import dev.chojo.ember.feature.station.entity.DiscoveryVisibility;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Everything a host keeps of a federation group, as it travels to a new host: settings, members, marks,
 * requests, invites and bans. Addresses are absolute, so the new host can tell its own stations from the others.
 *
 * @param groupUid             the group
 * @param name                 its name
 * @param description          its description
 * @param logoKey              the storage key of its logo, or {@code null}
 * @param joinPolicy           who may become a member
 * @param discoveryVisibility  who sees it in discovery
 * @param intendedCapabilities the features it is meant for
 * @param rosterVersion        the version it stood at
 * @param members              every member station
 * @param exclusions           every "not paired" mark
 * @param requests             every request to join, with the asking instance's address in {@code remoteHost}
 * @param invites              every invite
 * @param bans                 every ban
 */
public record HostedGroupState(
        UUID groupUid,
        String name,
        String description,
        @Nullable String logoKey,
        GroupJoinPolicy joinPolicy,
        DiscoveryVisibility discoveryVisibility,
        Set<CapabilityType> intendedCapabilities,
        long rosterVersion,
        List<RosterDocument.Member> members,
        List<RosterDocument.Exclusion> exclusions,
        List<GroupJoinRequest> requests,
        List<GroupInvite> invites,
        List<GroupBan> bans) {}
