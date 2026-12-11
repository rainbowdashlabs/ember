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
 * One line of a bank statement as it is stored.
 *
 * @param position          its place in its file, counted from 0
 * @param amountCents       above zero for money coming in, below zero for money going out
 * @param counterpartyIban  the IBAN of whoever paid or was paid, or null when not listed
 * @param fingerprint       what recognises the line in a later file
 * @param outcome           what became of it, null while it waits for review
 * @param bookingId         the booking it was booked as, matched to or paid an invoice with, or null
 * @param byReference whether the line was booked on import because it carries the reference of the dues it paid
 */
public record FinanceStatementLine(
        int id,
        int statementId,
        int accountId,
        int position,
        LocalDate bookedOn,
        long amountCents,
        String purpose,
        String counterpartyName,
        @Nullable String counterpartyIban,
        String bankReference,
        String fingerprint,
        @Nullable StatementOutcome outcome,
        @Nullable Integer bookingId,
        boolean byReference) {

    /** Reads a statement line row. */
    public static RowMapping<FinanceStatementLine> map() {
        return row -> new FinanceStatementLine(
                row.getInt("id"),
                row.getInt("statement_id"),
                row.getInt("account_id"),
                row.getInt("position"),
                row.getObject("booked_on", LocalDate.class),
                row.getLong("amount_cents"),
                row.getString("purpose"),
                row.getString("counterparty_name"),
                row.getString("counterparty_iban"),
                row.getString("bank_reference"),
                row.getString("fingerprint"),
                row.getEnum("outcome", StatementOutcome.class),
                row.getObject("booking_id", Integer.class),
                row.getBoolean("by_reference"));
    }

    /**
     * Whether the line still waits for review.
     *
     * @return true while it has no outcome
     */
    public boolean open() {
        return outcome == null;
    }
}
