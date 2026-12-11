/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import de.chojo.sadu.mapper.rowmapper.RowMapping;

import java.time.LocalDate;
import java.util.List;

/**
 * One booking that paid on a claim.
 *
 * @param bookingId   the booking
 * @param bookedOn    the day the money moved
 * @param amountCents what it paid, never negative
 * @param year        the financial year of the booking
 * @param number      its number within its account and year
 * @param reference   its number as it is printed, such as {@code 2026-0007} or {@code 2026/27-0007}
 * @param confirmed   whether a donation receipt confirms its booking, which then stays
 * @param actions     what the reader may do with this payment: take it back; only the payment lists read for a
 *                    caller fill it, every other read leaves it empty
 */
public record ClaimPaymentLine(
        int bookingId,
        LocalDate bookedOn,
        long amountCents,
        int year,
        int number,
        String reference,
        boolean confirmed,
        List<ClaimAction> actions) {

    /**
     * The payment with what the reader may do with it.
     *
     * @param undoable whether the reader may take it back, which a booking a receipt confirms never is
     * @return the payment
     */
    public ClaimPaymentLine undoable(boolean undoable) {
        return new ClaimPaymentLine(
                bookingId,
                bookedOn,
                amountCents,
                year,
                number,
                reference,
                confirmed,
                undoable && !confirmed ? List.of(ClaimAction.UNDO) : List.of());
    }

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
                    FinanceBooking.referenceOf(row.getInt("year_start_month"), year, number),
                    row.getBoolean("confirmed"),
                    List.of());
        };
    }
}
