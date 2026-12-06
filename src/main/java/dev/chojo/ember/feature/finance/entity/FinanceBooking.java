/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import de.chojo.sadu.mapper.rowmapper.RowMapping;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import static de.chojo.sadu.queries.converter.StandardValueConverter.INSTANT_TIMESTAMP;
import static de.chojo.sadu.queries.converter.StandardValueConverter.UUID_STRING;

/**
 * One movement of money on one account.
 *
 * @param fundId           the fund of a split account it belongs to, null on an account that is not split
 * @param year             the financial year it falls in
 * @param number           its running number within its account and financial year
 * @param amountCents      above zero for money coming in, below zero for money going out
 * @param categoryId       what the money was for, null only for a transfer between accounts
 * @param counterpartyId   the address book entry the money went to or came from, or null
 * @param memberId         the member the money went to or came from, or null
 * @param counterpartyName the name of whoever the money went to or came from as it was when booked
 * @param transferId       the id both bookings of a transfer share, null for a booking of its own
 */
public record FinanceBooking(
        int id,
        int stationId,
        int accountId,
        @Nullable Integer fundId,
        int year,
        int number,
        LocalDate bookedOn,
        long amountCents,
        @Nullable Integer categoryId,
        @Nullable Integer counterpartyId,
        @Nullable Integer memberId,
        String counterpartyName,
        String purpose,
        @Nullable UUID transferId,
        @Nullable Integer createdBy,
        Instant createdAt,
        Instant updatedAt) {

    /** Reads a booking row. */
    public static RowMapping<FinanceBooking> map() {
        return row -> new FinanceBooking(
                row.getInt("id"),
                row.getInt("station_id"),
                row.getInt("account_id"),
                row.getObject("fund_id", Integer.class),
                row.getInt("year"),
                row.getInt("number"),
                row.getObject("booked_on", LocalDate.class),
                row.getLong("amount_cents"),
                row.getObject("category_id", Integer.class),
                row.getObject("counterparty_id", Integer.class),
                row.getObject("member_id", Integer.class),
                row.getString("counterparty_name"),
                row.getString("purpose"),
                row.get("transfer_id", UUID_STRING),
                row.getObject("created_by", Integer.class),
                row.get("created_at", INSTANT_TIMESTAMP),
                row.get("updated_at", INSTANT_TIMESTAMP));
    }

    /**
     * Whether the booking is one half of a transfer between accounts.
     *
     * @return true when it carries a transfer id
     */
    public boolean isTransfer() {
        return transferId != null;
    }
}
