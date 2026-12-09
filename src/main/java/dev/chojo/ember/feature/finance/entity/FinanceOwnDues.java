/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import org.jspecify.annotations.Nullable;

/**
 * Dues a member owes, or a member in their care owes, with where to pay them and whether the amount may be set.
 *
 * @param entry        the dues
 * @param payee        the holder of the account the dues are paid into
 * @param iban         the IBAN of that account, null when none is kept
 * @param bic          the BIC of that account, null when none is kept
 * @param purpose      what to write on the transfer
 * @param minimumCents the least the member owes, set by the plan or by hand, which they may not go below
 * @param mayRaise     whether the member may set the amount of these dues themselves: the plan allows it and the
 *                     dues are open
 * @param ward         whether a member the reader looks after owes the dues, not the reader
 * @param invoice      the invoice issued for the dues that is not cancelled, which the member downloads, or null
 */
public record FinanceOwnDues(
        FinanceDuesEntry entry,
        String payee,
        @Nullable String iban,
        @Nullable String bic,
        String purpose,
        long minimumCents,
        boolean mayRaise,
        boolean ward,
        @Nullable FinanceOwnInvoice invoice) {}
