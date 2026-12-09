/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import org.jspecify.annotations.Nullable;

/**
 * What a bookkeeper confirms for one statement line.
 *
 * @param lineId           the line
 * @param action           what becomes of it
 * @param categoryId       the category to book it on, needed to {@link StatementAction#BOOK}
 * @param counterpartyId   the address book entry to book it with, or null
 * @param memberId         the member to book it with, or null
 * @param counterpartyName the name to book it with where neither is given, the line's name when left out
 * @param purpose          the purpose to book or pay it with, the line's purpose when left out
 * @param bookingId        the booking it is matched to, needed to {@link StatementAction#LINK}
 * @param claimId          the claim it pays, needed to {@link StatementAction#SETTLE}
 * @param fundId           the fund of the account a new booking goes to, the first fund when left out
 * @param expectedId       the payment a partner station expects that the line pays, for {@link StatementAction#EXPECTED}
 */
public record FinanceStatementDecision(
        int lineId,
        @Nullable StatementAction action,
        @Nullable Integer categoryId,
        @Nullable Integer counterpartyId,
        @Nullable Integer memberId,
        @Nullable String counterpartyName,
        @Nullable String purpose,
        @Nullable Integer bookingId,
        @Nullable Integer claimId,
        @Nullable Integer fundId,
        @Nullable Integer expectedId) {

    /**
     * A decision naming no fund and no payment a partner station expects.
     *
     * @param lineId           the line
     * @param action           what becomes of it
     * @param categoryId       the category to book it on
     * @param counterpartyId   the address book entry to book it with, or null
     * @param memberId         the member to book it with, or null
     * @param counterpartyName the name to book it with
     * @param purpose          the purpose to book or pay it with
     * @param bookingId        the booking it is matched to
     * @param claimId          the claim it pays
     */
    public FinanceStatementDecision(
            int lineId,
            @Nullable StatementAction action,
            @Nullable Integer categoryId,
            @Nullable Integer counterpartyId,
            @Nullable Integer memberId,
            @Nullable String counterpartyName,
            @Nullable String purpose,
            @Nullable Integer bookingId,
            @Nullable Integer claimId) {
        this(
                lineId,
                action,
                categoryId,
                counterpartyId,
                memberId,
                counterpartyName,
                purpose,
                bookingId,
                claimId,
                null,
                null);
    }

    /**
     * Pays with a line what a partner station expects on the account.
     *
     * @param lineId     the line
     * @param expectedId the expected payment
     * @return the decision
     */
    public static FinanceStatementDecision expected(int lineId, int expectedId) {
        return new FinanceStatementDecision(
                lineId, StatementAction.EXPECTED, null, null, null, null, null, null, null, null, expectedId);
    }

    /**
     * Pays a claim with a line, with the line's amount and purpose and the claim's account, fund and category.
     *
     * @param lineId  the line
     * @param claimId the claim
     * @return the decision
     */
    public static FinanceStatementDecision settle(int lineId, int claimId) {
        return new FinanceStatementDecision(
                lineId, StatementAction.SETTLE, null, null, null, null, null, null, claimId);
    }
}
