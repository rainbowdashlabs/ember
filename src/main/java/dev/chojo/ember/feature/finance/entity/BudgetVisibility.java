/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

/** Who sees a station's budgets. */
public enum BudgetVisibility {
    /** The people who read an account: a station-wide budget to anybody reading one, an account's to its readers. */
    ACCOUNT_READERS,
    /** Every member of the station. */
    MEMBERS,
    /** Every member, and anybody on the station's public pages. */
    PUBLIC;

    /**
     * Whether every member of the station sees every budget.
     *
     * @return true for members and public
     */
    public boolean openToMembers() {
        return this != ACCOUNT_READERS;
    }
}
