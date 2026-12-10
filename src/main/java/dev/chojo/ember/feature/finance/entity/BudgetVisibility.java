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
    /** Every member of the station allowed to read the budget plan. */
    MEMBERS,
    /** Every member allowed to read the budget plan, and anybody on the station's public pages. */
    PUBLIC;

    /**
     * Whether the station opens every budget to its members allowed to read the budget plan.
     *
     * @return true for members and public
     */
    public boolean openToMembers() {
        return this != ACCOUNT_READERS;
    }
}
