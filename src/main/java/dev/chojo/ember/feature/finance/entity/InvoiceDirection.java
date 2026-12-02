/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

/** Which way the money of an invoice goes. */
public enum InvoiceDirection {
    /** An invoice the station pays: spending. */
    INCOMING,
    /** An invoice the station is paid on: income. */
    OUTGOING;

    /**
     * Whether a category takes the money of an invoice going this way.
     *
     * @param direction the category's direction
     * @return true when the category takes spending for an incoming invoice, income for an outgoing one
     */
    public boolean fits(CategoryDirection direction) {
        return direction == CategoryDirection.BOTH
                || (this == INCOMING ? direction == CategoryDirection.EXPENSE : direction == CategoryDirection.INCOME);
    }
}
