/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * A member's donations to one holder in one calendar year, with the receipts issued for them.
 *
 * @param holderId         the holder the money went to
 * @param holderName       its name
 * @param year             the calendar year the money came in
 * @param totalCents       all of it, in euro cents
 * @param unconfirmedCents the part no receipt confirms yet, in euro cents
 * @param receipts         the receipts issued for these donations, the earliest first
 * @param canIssue         whether a receipt for the unconfirmed part can be drawn now
 * @param blocker          why it cannot, null when it can
 */
public record FinanceDonationYear(
        int holderId,
        String holderName,
        int year,
        long totalCents,
        long unconfirmedCents,
        List<FinanceOwnReceipt> receipts,
        boolean canIssue,
        @Nullable FinanceReceiptBlocker blocker) {}
