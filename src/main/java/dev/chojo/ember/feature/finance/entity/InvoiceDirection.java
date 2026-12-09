/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import dev.chojo.ember.api.refusal.FinanceRefusal;
import org.jspecify.annotations.Nullable;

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
        return CategoryRules.fits(direction, categoryDirection());
    }

    /**
     * The way the money of an invoice going this way goes, as a category takes it.
     *
     * @return spending for an incoming invoice, income for an outgoing one
     */
    public CategoryDirection categoryDirection() {
        return this == INCOMING ? CategoryDirection.EXPENSE : CategoryDirection.INCOME;
    }

    /**
     * The direction a form names, incoming where it names none.
     *
     * @param value the direction's name, or null
     * @return the direction
     */
    public static InvoiceDirection parse(@Nullable String value) {
        if (value == null || value.isBlank()) return INCOMING;
        try {
            return valueOf(value.strip());
        } catch (IllegalArgumentException e) {
            throw FinanceRefusal.INVOICE_DIRECTION_INVALID.raise();
        }
    }
}
