/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import de.chojo.sadu.mapper.rowmapper.RowMapping;

import java.time.LocalDate;

/**
 * One booking that paid on an invoice.
 *
 * @param bookingId   the booking
 * @param bookedOn    the day the money moved
 * @param amountCents what it paid, never negative
 * @param year        the financial year of the booking
 * @param number      its number within its account and year
 */
public record InvoicePaymentLine(int bookingId, LocalDate bookedOn, long amountCents, int year, int number) {

    /** Reads a payment row. */
    public static RowMapping<InvoicePaymentLine> map() {
        return row -> new InvoicePaymentLine(
                row.getInt("booking_id"),
                row.getObject("booked_on", LocalDate.class),
                Math.abs(row.getLong("amount_cents")),
                row.getInt("year"),
                row.getInt("number"));
    }
}
