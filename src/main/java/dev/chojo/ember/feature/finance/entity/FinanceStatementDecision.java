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
 * @param invoiceId        the invoice it pays, needed to {@link StatementAction#PAY}
 * @param duesEntryId      the dues it pays, needed to {@link StatementAction#DUES}
 * @param fundId           the fund of a split account a new booking goes to, the first fund when left out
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
        @Nullable Integer invoiceId,
        @Nullable Integer duesEntryId,
        @Nullable Integer fundId,
        @Nullable Integer expectedId) {

    /**
     * A decision naming no fund.
     *
     * @param lineId           the line
     * @param action           what becomes of it
     * @param categoryId       the category to book it on
     * @param counterpartyId   the address book entry to book it with, or null
     * @param memberId         the member to book it with, or null
     * @param counterpartyName the name to book it with
     * @param purpose          the purpose to book or pay it with
     * @param bookingId        the booking it is matched to
     * @param invoiceId        the invoice it pays
     * @param duesEntryId      the dues it pays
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
            @Nullable Integer invoiceId,
            @Nullable Integer duesEntryId) {
        this(
                lineId,
                action,
                categoryId,
                counterpartyId,
                memberId,
                counterpartyName,
                purpose,
                bookingId,
                invoiceId,
                duesEntryId,
                null,
                null);
    }

    /**
     * A decision without a payment a partner station expects, as a person confirming a line by hand makes it.
     *
     * @param lineId           the line
     * @param action           what to do with it
     * @param categoryId       the category of a new booking
     * @param counterpartyId   the address book entry of a new booking
     * @param memberId         the member of a new booking
     * @param counterpartyName the name of a new booking's counterparty
     * @param purpose          the purpose of a new booking
     * @param bookingId        the booking a line is matched to
     * @param invoiceId        the invoice it pays
     * @param duesEntryId      the dues it pays
     * @param fundId           the fund of a new booking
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
            @Nullable Integer invoiceId,
            @Nullable Integer duesEntryId,
            @Nullable Integer fundId) {
        this(
                lineId,
                action,
                categoryId,
                counterpartyId,
                memberId,
                counterpartyName,
                purpose,
                bookingId,
                invoiceId,
                duesEntryId,
                fundId,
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
                lineId, StatementAction.EXPECTED, null, null, null, null, null, null, null, null, null, expectedId);
    }

    /**
     * Paying dues with a line, with the line's amount and purpose and the plan's category.
     *
     * @param lineId      the line
     * @param duesEntryId the dues
     * @return the decision
     */
    public static FinanceStatementDecision dues(int lineId, int duesEntryId) {
        return new FinanceStatementDecision(
                lineId, StatementAction.DUES, null, null, null, null, null, null, null, duesEntryId);
    }
}
