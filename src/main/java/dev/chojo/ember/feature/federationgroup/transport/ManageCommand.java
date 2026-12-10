/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federationgroup.transport;

import dev.chojo.ember.feature.federation.entity.CapabilityType;
import dev.chojo.ember.feature.federationgroup.entity.GroupJoinPolicy;
import dev.chojo.ember.feature.federationgroup.entity.GroupRole;
import dev.chojo.ember.feature.station.entity.DiscoveryVisibility;
import org.jspecify.annotations.Nullable;

import java.util.Set;
import java.util.UUID;

/**
 * What a managing station of another instance does in a federation group. Each operation reads only the parts
 * it needs.
 *
 * @param operation            what is done
 * @param requestId            the request answered
 * @param stationUid           the member or removed station acted on
 * @param role                 the role a member is given
 * @param inviteId             the invite withdrawn
 * @param name                 the group's new name
 * @param description          the group's new description
 * @param joinPolicy           who may become a member from now on
 * @param discoveryVisibility  who sees the group in discovery from now on
 * @param intendedCapabilities the features the group is meant for from now on
 */
public record ManageCommand(
        Operation operation,
        @Nullable Integer requestId,
        @Nullable UUID stationUid,
        @Nullable GroupRole role,
        @Nullable Integer inviteId,
        @Nullable String name,
        @Nullable String description,
        @Nullable GroupJoinPolicy joinPolicy,
        @Nullable DiscoveryVisibility discoveryVisibility,
        @Nullable Set<CapabilityType> intendedCapabilities) {

    /** What a managing station does. */
    public enum Operation {
        LIST_REQUESTS,
        ACCEPT,
        DECLINE,
        ISSUE_INVITE,
        LIST_INVITES,
        WITHDRAW_INVITE,
        REMOVE,
        LIST_BANS,
        LIFT_BAN,
        SET_ROLE,
        SETTINGS,
        DISSOLVE,
        HAND_OVER
    }

    /**
     * An operation that needs nothing but itself.
     *
     * @param operation the operation
     * @return the command
     */
    public static ManageCommand of(Operation operation) {
        return new ManageCommand(operation, null, null, null, null, null, null, null, null, null);
    }
}
