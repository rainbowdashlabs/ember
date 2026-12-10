/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * What the reader and the children in their care gave one holder in one calendar year, with the receipts issued
 * for it. One receipt with the reader as donor covers all of it.
 *
 * @param holderId         the holder the money went to
 * @param holderName       its name
 * @param year             the calendar year the money came in
 * @param shares           what each of them gave, the reader first, then each child; only those who gave anything
 * @param totalCents       all of it, in euro cents
 * @param unconfirmedCents the part no receipt confirms yet, in euro cents
 * @param receipts         the receipts of this holder and year addressed to the reader or to a child in their
 *                         care, also those confirming a child who has left their care since; the earliest first
 * @param canIssue         whether a receipt for the unconfirmed part can be drawn now
 * @param blocker          why it cannot, null when it can
 */
public record FinanceDonationYear(
        int holderId,
        String holderName,
        int year,
        List<FinanceDonationShare> shares,
        long totalCents,
        long unconfirmedCents,
        List<FinanceOwnReceipt> receipts,
        boolean canIssue,
        @Nullable FinanceReceiptBlocker blocker) {}
