/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

/** How often a recurring budget is topped back up to its amount. */
public enum BudgetInterval {
    /** Every month. */
    MONTHLY(1),
    /** Every three months. */
    QUARTERLY(3),
    /** Every six months. */
    HALF_YEARLY(6),
    /** Every year. */
    YEARLY(12);

    private final int months;

    BudgetInterval(int months) {
        this.months = months;
    }

    /**
     * The length of one period.
     *
     * @return the number of months
     */
    public int months() {
        return months;
    }
}
