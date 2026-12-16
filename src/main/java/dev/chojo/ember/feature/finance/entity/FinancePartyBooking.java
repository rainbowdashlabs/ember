/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import de.chojo.sadu.mapper.rowmapper.RowMapping;
import org.jspecify.annotations.Nullable;

import java.time.LocalDate;

/**
 * A booking naming a member or an address book entry as whoever the money went to or came from, as the finance panel
 * of that party lists it.
 *
 * @param id          the booking
 * @param accountId   the account it is on
 * @param fundId      the fund of that account it is booked on, or null
 * @param accountName the account's name
 * @param year        the financial year it is numbered in
 * @param reference   its number as it is printed, such as {@code 2026-0007}
 * @param bookedOn    the day the money moved
 * @param amountCents the amount, above zero for income and below for spending
 * @param purpose     what it was for
 */
public record FinancePartyBooking(
        int id,
        int accountId,
        @Nullable Integer fundId,
        String accountName,
        int year,
        String reference,
        LocalDate bookedOn,
        long amountCents,
        String purpose) {

    /** Reads a booking row joined with its account's name and the month the station's financial years start in. */
    public static RowMapping<FinancePartyBooking> map() {
        return row -> {
            int year = row.getInt("year");
            return new FinancePartyBooking(
                    row.getInt("id"),
                    row.getInt("account_id"),
                    row.getObject("fund_id", Integer.class),
                    row.getString("account_name"),
                    year,
                    FinanceBooking.referenceOf(row.getInt("year_start_month"), year, row.getInt("number")),
                    row.getObject("booked_on", LocalDate.class),
                    row.getLong("amount_cents"),
                    row.getString("purpose"));
        };
    }
}
