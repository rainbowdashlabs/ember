/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import org.jspecify.annotations.Nullable;

/**
 * Dues a member owes, with where to pay them.
 *
 * @param entry   the dues
 * @param payee   the holder of the account the dues are paid into
 * @param iban    the IBAN of that account, null when none is kept
 * @param bic     the BIC of that account, null when none is kept
 * @param purpose what to write on the transfer
 */
public record FinanceOwnDues(
        FinanceDuesEntry entry,
        String payee,
        @Nullable String iban,
        @Nullable String bic,
        String purpose) {}
