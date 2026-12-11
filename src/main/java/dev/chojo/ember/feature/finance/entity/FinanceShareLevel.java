/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

/** How far a partner station gets into an account shared with it. */
public enum FinanceShareLevel {
    /** Its people read the account: balances, bookings, invoices, budgets. */
    VIEWER,
    /** Its people also keep the books: booking, handling and paying invoices, and the payee data that takes. */
    MANAGER;

    /**
     * Whether the level lets the partner's people keep the books.
     *
     * @return true for a manager
     */
    public boolean books() {
        return this == MANAGER;
    }
}
