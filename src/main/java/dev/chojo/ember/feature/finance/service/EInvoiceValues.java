/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.feature.finance.entity.FinanceAmounts;
import org.jspecify.annotations.Nullable;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.regex.Pattern;

/**
 * The bounds an invoice holds a value to, applied to what is read from a file, so a value read is one an invoice
 * could also have been given by hand. Whatever falls outside is left out rather than cut to fit.
 */
final class EInvoiceValues {
    /** The longest invoice number an invoice keeps. */
    static final int NUMBER_LIMIT = 100;

    private static final int NAME_LIMIT = 200;
    private static final int NUMBER_TEXT_LIMIT = 30;
    private static final Pattern PLAIN_AMOUNT = Pattern.compile("\\d+(\\.\\d{1,5})?");
    private static final int FIRST_YEAR = 1900;
    private static final int LAST_YEAR = 2200;
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);
    private static final BigDecimal TEN = BigDecimal.TEN;
    private static final int QUANTITY_DECIMALS = 4;
    private static final BigDecimal QUANTITY_LIMIT = BigDecimal.valueOf(1_000_000_000L);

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
            return whole > FinanceAmounts.LIMIT_CENTS ? null : whole;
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
     * An amount of a position written in euros, in cents, which may be zero or negative for a discount.
     *
     * @param value the amount as written, such as {@code -5.00}
     * @return the cents, null for anything that is not a whole number of cents within the limit
     */
    static @Nullable Long signedCents(@Nullable String value) {
        if (value == null || value.length() > NUMBER_TEXT_LIMIT) return null;
        try {
            var cents = new BigDecimal(value.strip()).multiply(HUNDRED);
            if (cents.stripTrailingZeros().scale() > 0) return null;
            long whole = cents.longValueExact();
            return Math.abs(whole) > FinanceAmounts.LIMIT_CENTS ? null : whole;
        } catch (NumberFormatException | ArithmeticException e) {
            return null;
        }
    }

    /**
     * An amount written as a plain decimal with a point and up to five decimals, without sign or exponent, as ISO
     * 20022 statements carry it, rounded half up to whole cents.
     *
     * @param value the amount as written, such as {@code 12.345}
     * @return the amount in cents, such as 1235, null for anything that is no such number or is beyond the limit
     */
    static @Nullable Long roundedCents(@Nullable String value) {
        if (value == null || value.length() > NUMBER_TEXT_LIMIT) return null;
        String text = value.strip();
        if (!PLAIN_AMOUNT.matcher(text).matches()) return null;
        try {
            var amount = new BigDecimal(text);
            long whole =
                    amount.multiply(HUNDRED).setScale(0, RoundingMode.HALF_UP).longValueExact();
            return Math.abs(whole) > FinanceAmounts.LIMIT_CENTS ? null : whole;
        } catch (NumberFormatException | ArithmeticException e) {
            return null;
        }
    }

    /**
     * A quantity as a plain decimal without trailing zeros.
     *
     * @param value the quantity as written, such as {@code 2.0000}
     * @return the quantity such as {@code 2}, null for anything that is no number of at most four decimals
     */
    static @Nullable String quantity(@Nullable String value) {
        if (value == null || value.length() > NUMBER_TEXT_LIMIT) return null;
        try {
            var quantity = new BigDecimal(value.strip()).stripTrailingZeros();
            if (quantity.scale() > QUANTITY_DECIMALS || quantity.abs().compareTo(QUANTITY_LIMIT) > 0) return null;
            return quantity.scale() < 0 ? quantity.setScale(0).toPlainString() : quantity.toPlainString();
        } catch (NumberFormatException | ArithmeticException e) {
            return null;
        }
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
     * The name of a position on one line, cut to what an invoice keeps rather than dropped, so the positions still
     * add up.
     *
     * @param value the name as written
     * @return the name, cut with an ellipsis where it is longer than kept, null where it is blank
     */
    static @Nullable String lineName(@Nullable String value) {
        if (value == null) return null;
        String flat = value.replaceAll("\\s+", " ").strip();
        if (flat.isEmpty()) return null;
        return flat.length() > NAME_LIMIT ? flat.substring(0, NAME_LIMIT - 1).strip() + "…" : flat;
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
