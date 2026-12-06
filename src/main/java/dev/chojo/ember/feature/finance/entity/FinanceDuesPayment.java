/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import de.chojo.sadu.mapper.rowmapper.RowMapping;

import java.time.LocalDate;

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
 */
public record FinanceDuesPayment(
        int bookingId, int entryId, LocalDate bookedOn, long amountCents, int year, int number, boolean reported) {

    /** Reads a payment row joined with its booking. */
    public static RowMapping<FinanceDuesPayment> map() {
        return row -> new FinanceDuesPayment(
                row.getInt("booking_id"),
                row.getInt("entry_id"),
                row.getObject("booked_on", LocalDate.class),
                row.getLong("amount_cents"),
                row.getInt("year"),
                row.getInt("number"),
                row.getBoolean("reported"));
    }
}
