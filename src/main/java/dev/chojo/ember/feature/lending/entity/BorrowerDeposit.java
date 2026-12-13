/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.entity;

import org.jspecify.annotations.Nullable;

/**
 * The deposit of a loan as its borrower reads it: what it asks, whether the station has it, and once settled what went
 * back and what was kept and why.
 *
 * @param cents         what the deposit asks, in cents
 * @param received      whether the station took it in
 * @param returnedCents what went back, or {@code null} before the return
 * @param keptCents     what was kept, or {@code null} before the return
 * @param note          why part of it was kept, or {@code null}
 */
public record BorrowerDeposit(
        int cents,
        boolean received,
        @Nullable Integer returnedCents,
        @Nullable Integer keptCents,
        @Nullable String note) {

    /**
     * The deposit of a loan as its borrower reads it.
     *
     * @param deposit the deposit, or {@code null} where the loan asks none
     * @return what the borrower reads, or {@code null}
     */
    public static @Nullable BorrowerDeposit of(@Nullable LoanDeposit deposit) {
        if (deposit == null) return null;
        return new BorrowerDeposit(
                deposit.cents(),
                deposit.receivedAt() != null,
                deposit.returnedCents(),
                deposit.keptCents(),
                deposit.note());
    }

    /**
     * The deposit a request that is not a loan yet asks.
     *
     * @param cents what it asks, or {@code null} for none
     * @return what the borrower reads, or {@code null}
     */
    public static @Nullable BorrowerDeposit asked(@Nullable Integer cents) {
        return cents == null ? null : new BorrowerDeposit(cents, false, null, null, null);
    }
}
