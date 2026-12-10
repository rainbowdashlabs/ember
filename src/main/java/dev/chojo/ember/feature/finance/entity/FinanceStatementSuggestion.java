/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import org.jspecify.annotations.Nullable;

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
 * @param bookingReference that booking's number as it is printed, such as {@code 2026/27-0007}
 * @param categoryId       the category to book it on, for {@link StatementAction#BOOK}, or null when nothing
 *                         suggests one
 * @param counterpartyId   the address book entry whose IBAN it names, or null
 * @param memberId         the member whose IBAN it names, or null
 * @param counterpartyName the name to book it with
 * @param byReference      whether the line carries the reference of that claim, which books it on import
 * @param fundId           the fund of the account the line goes to, or null for the first fund
 */
public record FinanceStatementSuggestion(
        StatementAction action,
        @Nullable Integer claimId,
        @Nullable String claimLabel,
        @Nullable Integer bookingId,
        @Nullable Integer bookingYear,
        @Nullable Integer bookingNumber,
        @Nullable String bookingReference,
        @Nullable Integer categoryId,
        @Nullable Integer counterpartyId,
        @Nullable Integer memberId,
        String counterpartyName,
        boolean byReference,
        @Nullable Integer fundId) {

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
                null,
                claim.categoryId(),
                claim.counterpartyId(),
                claim.memberId(),
                claim.partyName(),
                byReference,
                claim.fundId());
    }

    /**
     * Matching a booking already entered.
     *
     * @param booking    the booking
     * @param startMonth the month the station's financial years start in, for the booking's reference
     * @return the suggestion
     */
    public static FinanceStatementSuggestion link(FinanceBooking booking, int startMonth) {
        return new FinanceStatementSuggestion(
                StatementAction.LINK,
                null,
                null,
                booking.id(),
                booking.year(),
                booking.number(),
                booking.reference(startMonth),
                booking.categoryId(),
                booking.counterpartyId(),
                booking.memberId(),
                booking.counterpartyName(),
                false,
                booking.fundId());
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
                null,
                categoryId,
                counterpartyId,
                memberId,
                counterpartyName,
                false,
                fundId);
    }
}
