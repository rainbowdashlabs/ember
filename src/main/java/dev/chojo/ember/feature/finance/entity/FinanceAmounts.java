/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import dev.chojo.ember.api.refusal.FinanceRefusal;

/**
 * The largest amount the finances keep, in euro cents, which every amount column of the schema checks too, and the
 * refusals for amounts beyond it.
 */
public final class FinanceAmounts {
    /** The largest amount in euro cents, just under one billion euros. */
    public static final long LIMIT_CENTS = 99_999_999_999L;

    private FinanceAmounts() {}

    /**
     * Refuses an amount at or below zero or above the limit.
     *
     * @param cents the amount
     * @return the amount
     */
    public static long requirePositive(long cents) {
        if (cents <= 0) throw FinanceRefusal.PAYMENT_AMOUNT_NOT_POSITIVE.raise();
        return requireWithinLimit(cents);
    }

    /**
     * Refuses an amount whose size, either sign, is above the limit.
     *
     * @param cents the amount
     * @return the amount
     */
    public static long requireWithinLimit(long cents) {
        if (!withinLimit(cents)) throw FinanceRefusal.PAYMENT_AMOUNT_TOO_HIGH.raise();
        return cents;
    }

    /**
     * Whether an amount's size, either sign, is within the limit.
     *
     * @param cents the amount
     * @return true where it is
     */
    public static boolean withinLimit(long cents) {
        return cents <= LIMIT_CENTS && cents >= -LIMIT_CENTS;
    }
}
