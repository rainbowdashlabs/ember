/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import de.chojo.sadu.mapper.rowmapper.RowMapping;
import org.jspecify.annotations.Nullable;

import java.time.LocalDate;
import java.util.List;

/**
 * A booking that paid dues.
 *
 * @param bookingId   the income booking
 * @param entryId     the dues it paid
 * @param bookedOn    the day the money came in
 * @param amountCents what came in, in euro cents
 * @param year        the financial year of the booking
 * @param number      the booking's number within its account and year, 0 for a payment a partner reported
 * @param reported    whether a partner station collecting the dues reported it; its booking is the partner's
 * @param reference   the booking's number as it is printed, such as {@code 2026-0007} or {@code 2026/27-0007}; null
 *                    for a payment a partner reported
 * @param confirmed   whether a donation receipt confirms its booking, which then stays
 * @param actions     what the reader may do with this payment: take it back; only the payment lists read for a
 *                    caller fill it, every other read leaves it empty
 */
public record FinanceDuesPayment(
        int bookingId,
        int entryId,
        LocalDate bookedOn,
        long amountCents,
        int year,
        int number,
        boolean reported,
        @Nullable String reference,
        boolean confirmed,
        List<ClaimAction> actions) {

    /**
     * The payment with what the reader may do with it.
     *
     * @param undoable whether the reader may take it back, which a booking a receipt confirms never is
     * @return the payment
     */
    public FinanceDuesPayment undoable(boolean undoable) {
        return new FinanceDuesPayment(
                bookingId,
                entryId,
                bookedOn,
                amountCents,
                year,
                number,
                reported,
                reference,
                confirmed,
                undoable && !confirmed ? List.of(ClaimAction.UNDO) : List.of());
    }

    /** Reads a payment row joined with its booking, with the station's {@code year_start_month}. */
    public static RowMapping<FinanceDuesPayment> map() {
        return row -> {
            int year = row.getInt("year");
            int number = row.getInt("number");
            boolean reported = row.getBoolean("reported");
            return new FinanceDuesPayment(
                    row.getInt("booking_id"),
                    row.getInt("entry_id"),
                    row.getObject("booked_on", LocalDate.class),
                    row.getLong("amount_cents"),
                    year,
                    number,
                    reported,
                    reported ? null : FinanceBooking.referenceOf(row.getInt("year_start_month"), year, number),
                    row.getBoolean("confirmed"),
                    List.of());
        };
    }
}
