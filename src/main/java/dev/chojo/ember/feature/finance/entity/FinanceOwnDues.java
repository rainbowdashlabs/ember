/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import org.jspecify.annotations.Nullable;

/**
 * Dues a member owes, with where to pay them and whether they may set the amount themselves.
 *
 * @param entry        the dues
 * @param payee        the holder of the account the dues are paid into
 * @param iban         the IBAN of that account, null when none is kept
 * @param bic          the BIC of that account, null when none is kept
 * @param purpose      what to write on the transfer
 * @param minimumCents what the plan asks of the member, the least they may set their dues to
 * @param mayRaise     whether the member may set the amount of these dues themselves: the plan allows it and the
 *                     dues are open
 */
public record FinanceOwnDues(
        FinanceDuesEntry entry,
        String payee,
        @Nullable String iban,
        @Nullable String bic,
        String purpose,
        long minimumCents,
        boolean mayRaise) {}
