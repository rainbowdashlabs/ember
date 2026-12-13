/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.entity;

import de.chojo.sadu.mapper.wrapper.Row;
import org.jspecify.annotations.Nullable;

import java.sql.SQLException;
import java.time.Instant;

import static de.chojo.sadu.queries.converter.StandardValueConverter.INSTANT_TIMESTAMP;

/**
 * The deposit of a loan to a member or a guest and what became of it: how much it asks, fixed when the loan was asked
 * for, when the lender took it in, and at the return how much went back and how much was kept, and why.
 *
 * @param requestId     the loan
 * @param cents         what the deposit asks, in cents
 * @param receivedAt    when the lender took it in, or {@code null} while it was not taken
 * @param returnedCents how much went back at the return, or {@code null} before the return
 * @param keptCents     how much was kept at the return, or {@code null} before the return
 * @param note          why part of it was kept, or {@code null}
 */
public record LoanDeposit(
        int requestId,
        int cents,
        @Nullable Instant receivedAt,
        @Nullable Integer returnedCents,
        @Nullable Integer keptCents,
        @Nullable String note) {

    /** The columns {@link #map(Row)} reads from a loan. */
    public static final String COLUMNS =
            "id, deposit_cents, deposit_received_at, deposit_returned_cents, deposit_kept_cents, deposit_note";

    /**
     * Reads the deposit of one loan that asks one.
     *
     * @param row a row of the loan holding {@link #COLUMNS}, its deposit not {@code null}
     * @return the deposit
     * @throws SQLException when the row cannot be read
     */
    public static LoanDeposit map(Row row) throws SQLException {
        return new LoanDeposit(
                row.getInt("id"),
                row.getInt("deposit_cents"),
                row.get("deposit_received_at", INSTANT_TIMESTAMP),
                row.getObject("deposit_returned_cents", Integer.class),
                row.getObject("deposit_kept_cents", Integer.class),
                row.getString("deposit_note"));
    }

    /** @return whether the lender holds the deposit now: taken in and not yet settled at the return */
    public boolean held() {
        return receivedAt != null && returnedCents == null && keptCents == null;
    }
}
