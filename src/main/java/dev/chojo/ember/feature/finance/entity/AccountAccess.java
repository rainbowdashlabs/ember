/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

/** What a member may do with one finance account. */
public enum AccountAccess {
    /** Nothing: the account is not shown to them at all. */
    NONE,
    /** Reading balances, bookings, invoices and reports. */
    VIEWER,
    /** Everything a viewer may, plus booking, paying invoices and importing statements. */
    BOOKKEEPER;

    /**
     * Whether this access lets its holder read the account.
     *
     * @return true for viewers and bookkeepers
     */
    public boolean reads() {
        return this != NONE;
    }

    /**
     * Whether this access lets its holder book on the account.
     *
     * @return true for bookkeepers
     */
    public boolean books() {
        return this == BOOKKEEPER;
    }
}
