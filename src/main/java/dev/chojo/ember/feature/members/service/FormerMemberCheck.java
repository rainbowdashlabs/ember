/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.members.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.feature.members.entity.LeavingPoint;
import dev.chojo.ember.feature.members.entity.SoleHolding;

import java.util.List;

/**
 * What a feature contributes to marking a member former, so the members feature asks every feature without knowing
 * any of them. Implementations are bound in a set and must not refuse: an open point warns, it never blocks.
 */
public interface FormerMemberCheck {
    /**
     * What the feature still holds open for the member, as the reader may see it.
     *
     * @param viewer   who asks
     * @param memberId the member, already checked to be of the viewer's station
     * @return the open points, empty where the feature holds nothing or is switched off
     */
    List<LeavingPoint> openPoints(StationSession viewer, int memberId);

    /**
     * The roles the member holds alone, read before their groups, tags and permissions go, since nobody can tell
     * afterwards who would have matched.
     *
     * @param stationId the station
     * @param memberId  the member
     * @return the roles held alone, empty where the feature has none or is switched off
     */
    List<SoleHolding> soleHoldings(int stationId, int memberId);
}
