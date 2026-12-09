/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import de.chojo.sadu.mapper.rowmapper.RowMapping;

import java.time.LocalDate;

/**
 * One booking that paid on a claim.
 *
 * @param bookingId   the booking
 * @param bookedOn    the day the money moved
 * @param amountCents what it paid, never negative
 * @param year        the financial year of the booking
 * @param number      its number within its account and year
 * @param reference   its number as it is printed, such as {@code 2026-0007} or {@code 2026/27-0007}
 */
public record ClaimPaymentLine(
        int bookingId, LocalDate bookedOn, long amountCents, int year, int number, String reference) {

    /** Reads a payment row, which carries the station's {@code year_start_month} beside the booking. */
    public static RowMapping<ClaimPaymentLine> map() {
        return row -> {
            int year = row.getInt("year");
            int number = row.getInt("number");
            return new ClaimPaymentLine(
                    row.getInt("booking_id"),
                    row.getObject("booked_on", LocalDate.class),
                    Math.abs(row.getLong("amount_cents")),
                    year,
                    number,
                    FinanceBooking.referenceOf(row.getInt("year_start_month"), year, number));
        };
    }
}
