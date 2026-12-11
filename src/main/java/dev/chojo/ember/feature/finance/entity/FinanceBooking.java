/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import de.chojo.sadu.mapper.rowmapper.RowMapping;
import de.chojo.sadu.mapper.wrapper.Row;
import org.jspecify.annotations.Nullable;

import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Locale;
import java.util.UUID;

import static de.chojo.sadu.queries.converter.StandardValueConverter.INSTANT_TIMESTAMP;
import static de.chojo.sadu.queries.converter.StandardValueConverter.UUID_STRING;

/**
 * One movement of money on one account.
 *
 * @param fundId           the fund of its account it belongs to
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

    /**
     * The booking's number as everything prints it: the name of its financial year and its number four digits wide.
     *
     * @param startMonth the month the station's financial years start in
     * @return {@code 2026-0007}, or {@code 2026/27-0007} for a year starting after January
     */
    public String reference(int startMonth) {
        return referenceOf(startMonth, year, number);
    }

    /**
     * The booking's number as a file name carries it, without the slash of a year running into the next.
     *
     * @param startMonth the month the station's financial years start in
     * @return {@code 2026-0007}, or {@code 2026-27-0007} for a year starting after January
     */
    public String fileReference(int startMonth) {
        return fileReferenceOf(startMonth, year, number);
    }

    /**
     * A booking's number as everything prints it, for a booking known by its year and number only.
     *
     * @param startMonth the month the station's financial years start in
     * @param year       the financial year, named after the calendar year it starts in
     * @param number     the booking's number within its account and year
     * @return {@code 2026-0007}, or {@code 2026/27-0007} for a year starting after January
     */
    public static String referenceOf(int startMonth, int year, int number) {
        return numbered(FinancialYear.label(startMonth, year, '/'), number);
    }

    /**
     * A booking's number as a file name carries it, for a booking known by its year and number only.
     *
     * @param startMonth the month the station's financial years start in
     * @param year       the financial year, named after the calendar year it starts in
     * @param number     the booking's number within its account and year
     * @return {@code 2026-0007}, or {@code 2026-27-0007} for a year starting after January
     */
    public static String fileReferenceOf(int startMonth, int year, int number) {
        return numbered(FinancialYear.label(startMonth, year, '-'), number);
    }

    /**
     * The reference of the booking a row names in its {@code booking_year} and {@code booking_number} columns, by the
     * row's {@code year_start_month}.
     *
     * @param row the row
     * @return the reference, null where the row names no booking
     * @throws SQLException when a column cannot be read
     */
    public static @Nullable String referenceIn(Row row) throws SQLException {
        Integer year = row.getObject("booking_year", Integer.class);
        Integer number = row.getObject("booking_number", Integer.class);
        if (year == null || number == null) return null;
        return referenceOf(row.getInt("year_start_month"), year, number);
    }

    private static String numbered(String yearLabel, int number) {
        return yearLabel + "-" + String.format(Locale.ROOT, "%04d", number);
    }
}
