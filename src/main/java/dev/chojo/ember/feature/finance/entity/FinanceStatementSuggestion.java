/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import org.jspecify.annotations.Nullable;

import java.util.Objects;

/**
 * What a statement line most likely is: an open claim it pays, an invoice or dues, a booking already entered for it,
 * or a new booking with what earlier bookings of the same IBAN suggest.
 *
 * @param action           what is suggested; never {@link StatementAction#IGNORE}
 * @param claimId          the claim it pays, for {@link StatementAction#SETTLE}
 * @param claimLabel       what that claim is for: the invoice number or the plan's name
 * @param bookingId        the booking already entered for it, for {@link StatementAction#LINK}
 * @param bookingYear      that booking's financial year
 * @param bookingNumber    that booking's number within its account and year
 * @param categoryId       the category to book it on, for {@link StatementAction#BOOK}, or null when nothing
 *                         suggests one
 * @param counterpartyId   the address book entry whose IBAN it names, or null
 * @param memberId         the member whose IBAN it names, or null
 * @param counterpartyName the name to book it with
 * @param byReference      whether the line carries the reference of that claim, which books it on import
 * @param fundId           the fund of the account the line goes to, or null for the first fund
 * @param expectedId       the payment a partner station expects that the line pays, for {@link StatementAction#EXPECTED}
 */
public record FinanceStatementSuggestion(
        StatementAction action,
        @Nullable Integer claimId,
        @Nullable String claimLabel,
        @Nullable Integer bookingId,
        @Nullable Integer bookingYear,
        @Nullable Integer bookingNumber,
        @Nullable Integer categoryId,
        @Nullable Integer counterpartyId,
        @Nullable Integer memberId,
        String counterpartyName,
        boolean byReference,
        @Nullable Integer fundId,
        @Nullable Integer expectedId) {

    /**
     * Paying an open claim.
     *
     * @param claim       the claim
     * @param label       what it is for
     * @param byReference whether the line carries its reference, which books it on import
     * @return the suggestion
     */
    public static FinanceStatementSuggestion settle(FinanceClaim claim, String label, boolean byReference) {
        return new FinanceStatementSuggestion(
                StatementAction.SETTLE,
                claim.id(),
                label,
                null,
                null,
                null,
                claim.categoryId(),
                claim.counterpartyId(),
                claim.memberId(),
                claim.partyName(),
                byReference,
                claim.fundId(),
                null);
    }

    /**
     * Matching a booking already entered.
     *
     * @param booking the booking
     * @return the suggestion
     */
    public static FinanceStatementSuggestion link(FinanceBooking booking) {
        return new FinanceStatementSuggestion(
                StatementAction.LINK,
                null,
                null,
                booking.id(),
                booking.year(),
                booking.number(),
                booking.categoryId(),
                booking.counterpartyId(),
                booking.memberId(),
                booking.counterpartyName(),
                false,
                booking.fundId(),
                null);
    }

    /**
     * A new booking.
     *
     * @param categoryId       the category earlier bookings suggest, or null
     * @param counterpartyId   the address book entry whose IBAN the line names, or null
     * @param memberId         the member whose IBAN the line names, or null
     * @param counterpartyName the name to book it with
     * @param fundId           the fund the latest booking with that payee went to, or null
     * @return the suggestion
     */
    public static FinanceStatementSuggestion book(
            @Nullable Integer categoryId,
            @Nullable Integer counterpartyId,
            @Nullable Integer memberId,
            String counterpartyName,
            @Nullable Integer fundId) {
        return new FinanceStatementSuggestion(
                StatementAction.BOOK,
                null,
                null,
                null,
                null,
                null,
                categoryId,
                counterpartyId,
                memberId,
                counterpartyName,
                false,
                fundId,
                null);
    }

    /**
     * Pays what a partner station expects on the account, by the reference the line carries.
     *
     * @param payment the expected payment
     * @return the suggestion
     */
    public static FinanceStatementSuggestion expectedByReference(FinanceExpectedPayment payment) {
        return new FinanceStatementSuggestion(
                StatementAction.EXPECTED,
                null,
                payment.planName(),
                null,
                null,
                null,
                payment.categoryId(),
                null,
                null,
                Objects.requireNonNullElse(payment.partnerName(), ""),
                true,
                payment.fundId(),
                payment.id());
    }
}
