/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.repository;

import de.chojo.sadu.postgresql.types.PostgreSqlTypes;
import dev.chojo.ember.feature.lending.entity.LoanDeposit;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

import static de.chojo.sadu.queries.api.call.Call.call;
import static de.chojo.sadu.queries.api.query.Query.query;
import static de.chojo.sadu.queries.converter.StandardValueConverter.INSTANT_TIMESTAMP;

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

    /**
     * Records that the lender took the deposit of a loan in, or that it was not, while it is not settled.
     *
     * @param requestId  the loan
     * @param receivedAt when it was taken in, or {@code null} where it was not
     * @return whether the loan asks a deposit that is not settled yet
     */
    public boolean receive(int requestId, @Nullable Instant receivedAt) {
        return query("""
                UPDATE lending_request
                SET deposit_received_at = :received_at
                WHERE id = :id AND deposit_cents IS NOT NULL
                  AND deposit_returned_cents IS NULL AND deposit_kept_cents IS NULL;""")
                .single(call().bind("id", requestId).bind("received_at", receivedAt, INSTANT_TIMESTAMP))
                .update()
                .changed();
    }

    /**
     * Settles the deposit of a loan at the return, once: what went back, what was kept and why.
     *
     * @param requestId     the loan
     * @param returnedCents what went back
     * @param keptCents     what was kept
     * @param note          why part of it was kept, or {@code null}
     * @return whether the deposit was held and is settled now
     */
    public boolean settle(int requestId, int returnedCents, int keptCents, @Nullable String note) {
        return query("""
                UPDATE lending_request
                SET deposit_returned_cents = :returned, deposit_kept_cents = :kept, deposit_note = :note
                WHERE id = :id AND deposit_cents IS NOT NULL AND deposit_received_at IS NOT NULL
                  AND deposit_returned_cents IS NULL AND deposit_kept_cents IS NULL;""")
                .single(call().bind("id", requestId)
                        .bind("returned", returnedCents)
                        .bind("kept", keptCents)
                        .bind("note", note))
                .update()
                .changed();
    }

    /**
     * The deposits of some loans, read in one go.
     *
     * @param requestIds the loans
     * @return the deposit of each loan that asks one, by loan id
     */
    public Map<Integer, LoanDeposit> findAll(Collection<Integer> requestIds) {
        if (requestIds.isEmpty()) return Map.of();
        return query("SELECT %s FROM lending_request WHERE id = ANY(:ids::INT[]) AND deposit_cents IS NOT NULL;"
                        .formatted(LoanDeposit.COLUMNS))
                .single(call().bind("ids", List.copyOf(requestIds), PostgreSqlTypes.INTEGER))
                .map(LoanDeposit::map)
                .all()
                .stream()
                .collect(Collectors.toUnmodifiableMap(LoanDeposit::requestId, deposit -> deposit));
    }
}
