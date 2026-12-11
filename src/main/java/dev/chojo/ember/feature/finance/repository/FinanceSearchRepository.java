/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.repository;

import de.chojo.sadu.mapper.wrapper.Row;
import de.chojo.sadu.postgresql.types.PostgreSqlTypes;
import de.chojo.sadu.queries.api.call.Call;
import dev.chojo.ember.feature.finance.entity.FinanceBooking;
import dev.chojo.ember.feature.finance.entity.FinanceSearchHit;
import dev.chojo.ember.feature.finance.entity.FinanceSearchKind;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.sql.SQLException;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

import static de.chojo.sadu.queries.api.call.Call.call;
import static de.chojo.sadu.queries.api.query.Query.query;

/**
 * Finds the records of a station's finances by what is printed on them: invoices by their number, claims by their
 * payment reference and bookings by their number, within the accounts read as a whole and the funds read on their own.
 * Receipts of reimbursements are found on any account, since whoever handles them may not read it; the caller decides
 * who reads those.
 */
@Singleton
public class FinanceSearchRepository {

    /**
     * The invoices whose number or payment reference holds the text, drafts in the inbox and invoices billing dues
     * left out, since the dues themselves are found.
     *
     * @param stationId the station
     * @param text      what was typed
     * @param reach     the accounts and funds searched
     * @param limit     how many at most
     * @return the hits, the newest first
     */
    public List<FinanceSearchHit> invoices(int stationId, String text, Reach reach, int limit) {
        return query("""
                SELECT inv.id, inv.invoice_number, c.reference, inv.counterparty_name, inv.account_id, inv.fund_id
                FROM %s inv
                    JOIN finance_claim c ON c.id = inv.claim_id
                WHERE inv.station_id = :station_id
                  AND inv.status <> 'INBOX'
                  AND NOT inv.bills_dues
                  AND (%s OR EXISTS (SELECT 1 FROM finance_reimbursement r WHERE r.invoice_id = inv.id))
                  AND (inv.invoice_number ILIKE :pattern ESCAPE '\\' OR c.reference ILIKE :pattern ESCAPE '\\')
                ORDER BY inv.created_at DESC, inv.id DESC
                LIMIT :limit;""", FinanceInvoiceSql.INVOICES, reached("inv"))
                .single(reach.bound(call().bind("station_id", stationId)
                        .bind("pattern", pattern(text))
                        .bind("limit", limit)))
                .map(row -> new FinanceSearchHit(
                        FinanceSearchKind.INVOICE,
                        row.getInt("id"),
                        invoiceReference(row, text),
                        Objects.requireNonNullElse(row.getString("counterparty_name"), ""),
                        row.getObject("account_id", Integer.class),
                        row.getObject("fund_id", Integer.class),
                        null))
                .all();
    }

    /**
     * The dues of members and the copies of a partner station's dues whose payment reference holds the text. Dues
     * collected on a partner station's account are not found here: their money is booked there.
     *
     * @param stationId the station
     * @param text      what was typed
     * @param reach     the accounts and funds searched
     * @param limit     how many at most
     * @return the hits, the newest first
     */
    public List<FinanceSearchHit> dues(int stationId, String text, Reach reach, int limit) {
        return query("""
                SELECT c.reference, c.party_name, c.label, c.account_id, c.fund_id, c.origin_partner_id,
                       e.plan_id
                FROM finance_claim c
                    LEFT JOIN finance_dues_entry e ON e.id = c.dues_entry_id
                WHERE c.station_id = :station_id
                  AND c.invoice_id IS NULL
                  AND c.account_id IS NOT NULL
                  AND %s
                  AND c.reference ILIKE :pattern ESCAPE '\\'
                ORDER BY c.created_at DESC, c.id DESC
                LIMIT :limit;""", reached("c"))
                .single(reach.bound(call().bind("station_id", stationId)
                        .bind("pattern", pattern(text))
                        .bind("limit", limit)))
                .map(FinanceSearchRepository::duesHit)
                .all();
    }

    /**
     * The bookings of a station with a number, and a financial year where one is given.
     *
     * @param stationId the station
     * @param year      the financial year, or null for any
     * @param number    the booking's number within its account and year
     * @param reach     the accounts and funds searched
     * @param limit     how many at most
     * @return the hits, the latest year first
     */
    public List<FinanceSearchHit> bookings(int stationId, @Nullable Integer year, int number, Reach reach, int limit) {
        return query("""
                SELECT b.id, b.account_id, b.fund_id, b.year, b.number, b.counterparty_name, b.purpose, %s
                FROM finance_booking b
                WHERE b.station_id = :station_id
                  AND b.number = :number
                  AND (CAST(:year AS INTEGER) IS NULL OR b.year = :year)
                  AND %s
                ORDER BY b.year DESC, b.account_id
                LIMIT :limit;""", FinanceBookingSql.startMonthOf("b"), reached("b"))
                .single(reach.bound(call().bind("station_id", stationId)
                        .bind("year", year)
                        .bind("number", number)
                        .bind("limit", limit)))
                .map(row -> new FinanceSearchHit(
                        FinanceSearchKind.BOOKING,
                        row.getInt("id"),
                        FinanceBooking.referenceOf(
                                row.getInt("year_start_month"), row.getInt("year"), row.getInt("number")),
                        bookingLabel(row),
                        row.getInt("account_id"),
                        row.getInt("fund_id"),
                        row.getInt("year")))
                .all();
    }

    private static FinanceSearchHit duesHit(Row row) throws SQLException {
        boolean partner = row.getObject("origin_partner_id", Integer.class) != null;
        Integer accountId = row.getObject("account_id", Integer.class);
        Integer planId = row.getObject("plan_id", Integer.class);
        String party = Objects.requireNonNullElse(row.getString("party_name"), "");
        String label = Objects.requireNonNullElse(row.getString("label"), "");
        return new FinanceSearchHit(
                partner ? FinanceSearchKind.PARTNER_DUES : FinanceSearchKind.DUES,
                partner || planId == null ? Objects.requireNonNull(accountId, "found on an account") : planId,
                Objects.requireNonNullElse(row.getString("reference"), ""),
                party.isEmpty() ? label : label.isEmpty() ? party : party + " · " + label,
                accountId,
                row.getObject("fund_id", Integer.class),
                null);
    }

    /** The invoice number where it holds the text, else the payment reference it was found by. */
    private static String invoiceReference(Row row, String text) throws SQLException {
        String number = Objects.requireNonNullElse(row.getString("invoice_number"), "");
        if (number.toLowerCase(Locale.ROOT).contains(text.toLowerCase(Locale.ROOT))) return number;
        return Objects.requireNonNullElse(row.getString("reference"), number);
    }

    private static String bookingLabel(Row row) throws SQLException {
        String party = Objects.requireNonNullElse(row.getString("counterparty_name"), "");
        return party.isEmpty() ? Objects.requireNonNullElse(row.getString("purpose"), "") : party;
    }

    /** The condition that a row of the alias lies on an account of the reach or in a fund of it. */
    private static String reached(String alias) {
        return "(%1$s.account_id = ANY(:accounts::INT[]) OR %1$s.fund_id = ANY(:funds::INT[]))".formatted(alias);
    }

    /**
     * The accounts read as a whole and the funds read on their own a search looks in.
     *
     * @param accountIds the accounts
     * @param fundIds    the funds
     */
    public record Reach(Collection<Integer> accountIds, Collection<Integer> fundIds) {
        private Call bound(Call call) {
            return call.bind("accounts", List.copyOf(accountIds), PostgreSqlTypes.INTEGER)
                    .bind("funds", List.copyOf(fundIds), PostgreSqlTypes.INTEGER);
        }
    }

    /** The text as a pattern matching it anywhere, its own wildcards taken literally. */
    private static String pattern(String text) {
        return "%" + text.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
    }
}
