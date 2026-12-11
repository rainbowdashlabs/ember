/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * A statement with its lines, each open one with what it most likely is, and the open claims of its account the
 * reader may pay, read again with every view so a claim settled by a confirmed line drops out.
 *
 * @param lines      the lines in the order of the file
 * @param openClaims the open claims of the account the reader may pay with a line
 */
public record FinanceStatementView(
        FinanceStatement statement, List<FinanceStatementLineView> lines, List<StatementClaim> openClaims) {

    /**
     * One line of the statement.
     *
     * @param suggestion  what the line most likely is, null once it is confirmed
     * @param claimId     the claim a line marked SETTLED paid, null otherwise
     * @param duesEntryId the dues owning that claim, so the payment can be undone there, null otherwise
     * @param invoiceId   the invoice owning that claim, null otherwise
     * @param bookingYear the financial year of the booking a confirmed line stands for, so it links to it; null
     *                    without one
     * @param duesPlanId  the dues plan owning the claim a line marked SETTLED paid, so it links to it; null otherwise,
     *                    as for the invoice
     */
    public record FinanceStatementLineView(
            FinanceStatementLine line,
            @Nullable FinanceStatementSuggestion suggestion,
            @Nullable Integer claimId,
            @Nullable Integer duesEntryId,
            @Nullable Integer invoiceId,
            @Nullable Integer bookingYear,
            @Nullable Integer duesPlanId) {}
}
