/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import dev.chojo.ember.api.refusal.FinanceRefusal;
import org.jspecify.annotations.Nullable;

import java.time.LocalDate;

/**
 * The years the finances keep books, invoices and days for, from 1900 to 2200, and the refusals for a year or a day
 * far outside them.
 */
public final class FinanceDays {
    private static final int FIRST_YEAR = 1900;
    private static final int LAST_YEAR = 2200;

    private FinanceDays() {}

    /**
     * Whether a year is one the finances take.
     *
     * @param year the year
     * @return true where it is
     */
    public static boolean inRange(int year) {
        return year >= FIRST_YEAR && year <= LAST_YEAR;
    }

    /**
     * Refuses a financial year far outside any the books are kept for.
     *
     * @param year the financial year
     */
    public static void requireInRange(int year) {
        if (!inRange(year)) throw FinanceRefusal.FINANCIAL_YEAR_INVALID.raise();
    }

    /**
     * Refuses a day of a booking or an invoice in a year the finances do not take. A missing day passes.
     *
     * @param day the day, or null
     */
    public static void requireDayInRange(@Nullable LocalDate day) {
        if (day != null && !inRange(day.getYear())) throw FinanceRefusal.BOOKING_DATE_OUT_OF_RANGE.raise();
    }
}
