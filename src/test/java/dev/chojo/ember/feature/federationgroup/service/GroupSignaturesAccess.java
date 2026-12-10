/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federationgroup.service;

import java.util.UUID;

/** Opens the membership statement to tests of other packages, which sign memberships of stations elsewhere. */
public final class GroupSignaturesAccess {
    private GroupSignaturesAccess() {}

    /**
     * The text a station signs to state its membership.
     *
     * @param groupUid   the group
     * @param stationUid the station
     * @param publicKey  its key
     * @return the statement
     */
    public static String statement(UUID groupUid, UUID stationUid, String publicKey) {
        return GroupSignatures.statement(groupUid, stationUid, publicKey);
    }
}
