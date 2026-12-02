/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import org.jspecify.annotations.Nullable;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * The bounds an invoice holds a value to, applied to what is read from a file, so a value read is one an invoice
 * could also have been given by hand. Whatever falls outside is left out rather than cut to fit.
 */
final class EInvoiceValues {
    /** The longest invoice number an invoice keeps. */
    static final int NUMBER_LIMIT = 100;

    private static final int NAME_LIMIT = 200;
    private static final int NUMBER_TEXT_LIMIT = 30;
    private static final long AMOUNT_LIMIT_CENTS = 99_999_999_999L;
    private static final int FIRST_YEAR = 1900;
    private static final int LAST_YEAR = 2200;
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);
    private static final BigDecimal TEN = BigDecimal.TEN;

    private EInvoiceValues() {}

    /**
     * An amount written in euros with a decimal point, in cents.
     *
     * @param value the amount as written, such as {@code 119.00}
     * @return the cents, null for anything that is not a positive amount of whole cents within the limit
     */
    static @Nullable Long cents(@Nullable String value) {
        if (value == null || value.length() > NUMBER_TEXT_LIMIT) return null;
        try {
            var cents = new BigDecimal(value.strip()).multiply(HUNDRED);
            if (cents.signum() <= 0 || cents.stripTrailingZeros().scale() > 0) return null;
            long whole = cents.longValueExact();
            return whole > AMOUNT_LIMIT_CENTS ? null : whole;
        } catch (NumberFormatException | ArithmeticException e) {
            return null;
        }
    }

    /**
     * A VAT amount written in euros, in cents, which unlike a gross amount may be zero.
     *
     * @param value the amount as written, such as {@code 0.00}
     * @return the cents, null for anything that is not zero or a positive amount of whole cents within the limit
     */
    static @Nullable Long vatCents(@Nullable String value) {
        if (value == null || value.length() > NUMBER_TEXT_LIMIT) return null;
        try {
            if (new BigDecimal(value.strip()).signum() == 0) return 0L;
        } catch (NumberFormatException e) {
            return null;
        }
        return cents(value);
    }

    /**
     * A rate in percent, in tenths of a percent.
     *
     * @param value the rate as written, such as {@code 19} or {@code 7.5}
     * @return the tenths, null for anything that is not a rate between 0 and 100 percent in tenths
     */
    static @Nullable Integer permille(@Nullable String value) {
        if (value == null || value.length() > NUMBER_TEXT_LIMIT) return null;
        try {
            var permille = new BigDecimal(value.strip()).multiply(TEN);
            if (permille.signum() < 0 || permille.stripTrailingZeros().scale() > 0) return null;
            int whole = permille.intValueExact();
            return whole > 1000 ? null : whole;
        } catch (NumberFormatException | ArithmeticException e) {
            return null;
        }
    }

    /**
     * A name on one line.
     *
     * @param value the name as written
     * @return the name, null where it is blank or longer than an invoice keeps
     */
    static @Nullable String name(@Nullable String value) {
        if (value == null) return null;
        String flat = value.replaceAll("\\s+", " ").strip();
        return flat.isEmpty() || flat.length() > NAME_LIMIT ? null : flat;
    }

    /**
     * A day an invoice can carry.
     *
     * @param day the day read
     * @return the day, null outside the years an invoice takes
     */
    static @Nullable LocalDate inRange(LocalDate day) {
        return day.getYear() < FIRST_YEAR || day.getYear() > LAST_YEAR ? null : day;
    }
}
