/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import org.jspecify.annotations.Nullable;

/**
 * One thing the quick search found in the finances.
 *
 * @param kind      what it is
 * @param id        what it opens: the invoice, the dues plan, the account for partner dues, the booking or the receipt
 * @param reference what it was found by, as it is printed: an invoice number, a payment reference, a booking or
 *                  receipt number
 * @param label     who or what it concerns, such as the payee or the purpose; empty where nothing is known
 * @param accountId the account it is on, null for a receipt
 * @param fundId    the fund to open the account at, set where the reader reads that fund without its account; null
 *                  where they read the whole account and for a receipt
 * @param year      the financial year of a booking, null for anything else
 */
public record FinanceSearchHit(
        FinanceSearchKind kind,
        int id,
        String reference,
        String label,
        @Nullable Integer accountId,
        @Nullable Integer fundId,
        @Nullable Integer year) {}
