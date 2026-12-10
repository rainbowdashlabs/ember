/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federationgroup.service;

import dev.chojo.ember.feature.federationgroup.entity.FederationGroup;
import dev.chojo.ember.feature.federationgroup.entity.GroupExclusion;
import dev.chojo.ember.feature.federationgroup.entity.GroupMember;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * A federation group at one roster version: its settings, its members and the pairs members do not want. This
 * is what the host hands every member instance.
 *
 * @param group      the group with its settings and version
 * @param members    every member station
 * @param exclusions every "not paired" mark
 */
public record Roster(FederationGroup group, List<GroupMember> members, List<GroupExclusion> exclusions) {

    public Roster {
        members = List.copyOf(members);
        exclusions = List.copyOf(exclusions);
    }

    /**
     * One member of the roster.
     *
     * @param stationUid the station
     * @return its membership, or empty when it is no member
     */
    public Optional<GroupMember> member(UUID stationUid) {
        return members.stream()
                .filter(member -> member.stationUid().equals(stationUid))
                .findFirst();
    }

    /**
     * Whether a "not paired" mark stands between two members.
     *
     * @param one   a station
     * @param other another station
     * @return true when either marked the other
     */
    public boolean separated(UUID one, UUID other) {
        return exclusions.stream().anyMatch(exclusion -> exclusion.separates(one, other));
    }
}
