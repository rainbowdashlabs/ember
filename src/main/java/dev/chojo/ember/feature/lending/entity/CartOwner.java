/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.entity;

import org.jspecify.annotations.Nullable;

/**
 * Whose list of gear to borrow is meant: the one list a station keeps for what it asks of its partners, or a
 * member's own list of what they borrow from their station.
 *
 * @param stationId the station the list belongs to
 * @param memberId  the member whose own list it is, or {@code null} for the station's list of partner gear
 */
public record CartOwner(int stationId, @Nullable Integer memberId) {

    /** The station's list of gear from its partners. */
    public static CartOwner station(int stationId) {
        return new CartOwner(stationId, null);
    }

    /** A member's own list of gear from their station. */
    public static CartOwner member(int stationId, int memberId) {
        return new CartOwner(stationId, memberId);
    }

    /** Whether this is a member's own list. */
    public boolean ofMember() {
        return memberId != null;
    }
}
