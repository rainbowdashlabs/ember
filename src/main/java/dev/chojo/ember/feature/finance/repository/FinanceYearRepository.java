/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.repository;

import dev.chojo.ember.feature.finance.entity.YearClosing;
import dev.chojo.ember.feature.finance.entity.YearReopening;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static de.chojo.sadu.queries.api.call.Call.call;
import static de.chojo.sadu.queries.api.query.Query.query;
import static dev.chojo.ember.util.sql.SqlSupport.count;
import static dev.chojo.ember.util.sql.SqlSupport.exists;

/** The closed financial years of the station's accounts, and the record of years that were opened again. */
@Singleton
public class FinanceYearRepository {

    /**
     * The closed financial years of an account, the latest first.
     *
     * @param accountId the account
     * @return the closed years
     */
    public List<YearClosing> closings(int accountId) {
        return query("""
                SELECT account_id, year, closed_at, closed_by, counted_cents
                FROM finance_closed_year
                WHERE account_id = :account_id
                ORDER BY year DESC;""")
                .single(call().bind("account_id", accountId))
                .map(YearClosing.map())
                .all();
    }

    /**
     * A closed financial year of an account.
     *
     * @param accountId the account
     * @param year      the financial year
     * @return the closing, empty while the year is open
     */
    public Optional<YearClosing> findClosing(int accountId, int year) {
        return query("""
                SELECT account_id, year, closed_at, closed_by, counted_cents
                FROM finance_closed_year
                WHERE account_id = :account_id AND year = :year;""")
                .single(call().bind("account_id", accountId).bind("year", year))
                .map(YearClosing.map())
                .first();
    }

    /**
     * Closes a financial year of an account.
     *
     * @param accountId    the account
     * @param year         the financial year
     * @param closedBy     the member closing it
     * @param countedCents the balance the member counted at the year's end
     * @return whether the year was open to be closed
     */
    public boolean close(int accountId, int year, @Nullable Integer closedBy, long countedCents) {
        return query("""
                INSERT INTO finance_closed_year(account_id, year, closed_by, counted_cents)
                VALUES (:account_id, :year, :closed_by, :counted_cents)
                ON CONFLICT DO NOTHING;""")
                .single(call().bind("account_id", accountId)
                        .bind("year", year)
                        .bind("closed_by", closedBy)
                        .bind("counted_cents", countedCents))
                .update()
                .changed();
    }

    /**
     * Opens a closed financial year again, recording when it had been closed, by whom, and why it was opened.
     *
     * @param accountId  the account
     * @param year       the financial year
     * @param reopenedBy the member reopening it
     * @param reason     why
     * @return whether the year was closed to be reopened
     */
    public boolean reopen(int accountId, int year, @Nullable Integer reopenedBy, String reason) {
        boolean recorded = query("""
                INSERT INTO finance_year_reopening(account_id, year, closed_at, closed_by, reopened_by, reason)
                SELECT account_id, year, closed_at, closed_by, :reopened_by, :reason
                FROM finance_closed_year
                WHERE account_id = :account_id AND year = :year;""")
                .single(call().bind("account_id", accountId)
                        .bind("year", year)
                        .bind("reopened_by", reopenedBy)
                        .bind("reason", reason))
                .update()
                .changed();
        if (!recorded) return false;
        return query("DELETE FROM finance_closed_year WHERE account_id = :account_id AND year = :year;")
                .single(call().bind("account_id", accountId).bind("year", year))
                .update()
                .changed();
    }

    /**
     * The times a financial year of an account was reopened.
     *
     * @param accountId the account
     * @param year      the financial year
     * @return the reopenings, the latest first
     */
    public List<YearReopening> reopenings(int accountId, int year) {
        return query("""
                SELECT year, closed_at, closed_by, reopened_at, reopened_by, reason
                FROM finance_year_reopening
                WHERE account_id = :account_id AND year = :year
                ORDER BY reopened_at DESC, id DESC;""")
                .single(call().bind("account_id", accountId).bind("year", year))
                .map(YearReopening.map())
                .all();
    }

    /**
     * The earliest year before a given one that has bookings on the account and is not closed.
     *
     * @param accountId the account
     * @param year      the financial year
     * @return that year, empty when every earlier year with bookings is closed
     */
    public Optional<Integer> earliestOpenYearBefore(int accountId, int year) {
        return query("""
                SELECT min(b.year) AS year
                FROM finance_booking b
                WHERE b.account_id = :account_id
                  AND b.year < :year
                  AND NOT EXISTS (SELECT 1 FROM finance_closed_year c WHERE c.account_id = b.account_id AND c.year = b.year);""")
                .single(call().bind("account_id", accountId).bind("year", year))
                .map(row -> row.getObject("year", Integer.class))
                .first();
    }

    /**
     * Whether a year after a given one is closed on the account.
     *
     * @param accountId the account
     * @param year      the financial year
     * @return true when a later year is closed
     */
    public boolean laterClosed(int accountId, int year) {
        return exists(
                "SELECT 1 FROM finance_closed_year WHERE account_id = :account_id AND year > :year;",
                call().bind("account_id", accountId).bind("year", year));
    }

    /**
     * How many invoices on an account still wait in the inbox for a span of days: those dated within it, and
     * those without a date put in within it.
     *
     * @param accountId the account
     * @param from      the first day
     * @param until     the first day after
     * @return the number of invoices
     */
    public int inboxCount(int accountId, LocalDate from, LocalDate until) {
        return count(
                """
                SELECT count(*)
                FROM """ + FinanceInvoiceSql.INVOICES + """
                    i
                WHERE account_id = :account_id
                  AND status = 'INBOX'
                  AND COALESCE(invoice_date, created_at::date) >= :from
                  AND COALESCE(invoice_date, created_at::date) < :until;""",
                call().bind("account_id", accountId).bind("from", from).bind("until", until));
    }
}
