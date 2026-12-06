/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import org.jspecify.annotations.Nullable;

import java.time.LocalDate;

/**
 * A transfer between two accounts of a station, or between two funds of one account, as somebody enters it.
 *
 * @param amountCents what moves from the first account to the second, above zero
 * @param fromFundId  the fund the money leaves, or null for the first fund of its account
 * @param toFundId    the fund the money reaches, or null for the first fund of its account
 */
public record TransferDraft(
        int fromAccountId,
        int toAccountId,
        @Nullable LocalDate bookedOn,
        long amountCents,
        @Nullable String purpose,
        @Nullable Integer fromFundId,
        @Nullable Integer toFundId) {

    /** A transfer naming no fund, which leaves and reaches the first fund of each account. */
    public TransferDraft(
            int fromAccountId,
            int toAccountId,
            @Nullable LocalDate bookedOn,
            long amountCents,
            @Nullable String purpose) {
        this(fromAccountId, toAccountId, bookedOn, amountCents, purpose, null, null);
    }
}
