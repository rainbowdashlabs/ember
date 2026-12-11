/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federation.entity;

public enum CapabilityType {
    KB_SHARE,
    QUIZ_SHARE,
    PROTOCOL_SHARE,
    INVENTORY_LEND,
    EVENT_SHARE,
    BOARD_SHARE,
    NEWS_SHARE,
    /**
     * Finance accounts and budgets shared with a partner station. Never switched on by itself, not even for a
     * pair within a cluster, because money is not something a pair should share by accident.
     */
    FINANCE_SHARE;

    /**
     * Whether a new pairing switches the capability on by itself.
     *
     * @return false for the finances, true for everything else
     */
    public boolean onWhenPaired() {
        return this != FINANCE_SHARE;
    }
}
