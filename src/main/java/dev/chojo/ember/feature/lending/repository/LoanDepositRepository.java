/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.repository;

import dev.chojo.ember.feature.lending.entity.LoanDeposit;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.util.Optional;

import static de.chojo.sadu.queries.api.call.Call.call;
import static de.chojo.sadu.queries.api.query.Query.query;

/** Data access for the deposit of a loan to a member or a guest, kept on the loan beside what it lends. */
@Singleton
public class LoanDepositRepository {

    /**
     * The deposit of a loan.
     *
     * @param requestId the loan
     * @return the deposit, empty where the loan asks none
     */
    public Optional<LoanDeposit> find(int requestId) {
        return query("SELECT %s FROM lending_request WHERE id = :id AND deposit_cents IS NOT NULL;"
                        .formatted(LoanDeposit.COLUMNS))
                .single(call().bind("id", requestId))
                .map(LoanDeposit::map)
                .first();
    }

    /**
     * Fixes what the deposit of a loan asks, forgetting what was recorded of an earlier one.
     *
     * @param requestId the loan
     * @param cents     the deposit in cents, or {@code null} for none
     */
    public void fix(int requestId, @Nullable Integer cents) {
        query("""
                UPDATE lending_request
                SET deposit_cents = :cents, deposit_received_at = NULL, deposit_returned_cents = NULL,
                    deposit_kept_cents = NULL, deposit_note = NULL
                WHERE id = :id;""").single(call().bind("id", requestId).bind("cents", cents)).update();
    }
}
