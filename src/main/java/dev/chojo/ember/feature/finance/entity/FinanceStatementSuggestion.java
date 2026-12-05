/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import org.jspecify.annotations.Nullable;

/**
 * What a statement line most likely is: an open invoice it pays, open dues it pays, a booking already entered for
 * it, or a new booking with what earlier bookings of the same IBAN suggest.
 *
 * @param action           what is suggested; never {@link StatementAction#IGNORE}
 * @param invoiceId        the invoice it pays, for {@link StatementAction#PAY}
 * @param invoiceNumber    that invoice's number, empty when it has none
 * @param bookingId        the booking already entered for it, for {@link StatementAction#LINK}
 * @param bookingYear      that booking's financial year
 * @param bookingNumber    that booking's number within its account and year
 * @param categoryId       the category to book it on, for {@link StatementAction#BOOK}, or null when nothing
 *                         earlier suggests one
 * @param counterpartyId   the address book entry whose IBAN it names, or null
 * @param memberId         the member whose IBAN it names, or null
 * @param counterpartyName the name to book it with
 * @param duesEntryId      the dues it pays, for {@link StatementAction#DUES}
 * @param duesPlanName     the plan of those dues
 * @param byReference      whether the line carries the reference of those dues, which books it on import
 */
public record FinanceStatementSuggestion(
        StatementAction action,
        @Nullable Integer invoiceId,
        @Nullable String invoiceNumber,
        @Nullable Integer bookingId,
        @Nullable Integer bookingYear,
        @Nullable Integer bookingNumber,
        @Nullable Integer categoryId,
        @Nullable Integer counterpartyId,
        @Nullable Integer memberId,
        String counterpartyName,
        @Nullable Integer duesEntryId,
        @Nullable String duesPlanName,
        boolean byReference) {

    /**
     * Paying an open invoice.
     *
     * @param invoice the invoice
     * @return the suggestion
     */
    public static FinanceStatementSuggestion pay(FinanceInvoice invoice) {
        return new FinanceStatementSuggestion(
                StatementAction.PAY,
                invoice.id(),
                invoice.invoiceNumber(),
                null,
                null,
                null,
                invoice.categoryId(),
                invoice.counterpartyId(),
                invoice.memberId(),
                invoice.counterpartyName(),
                null,
                null,
                false);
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
                null,
                null,
                false);
    }

    /**
     * A new booking.
     *
     * @param categoryId       the category earlier bookings suggest, or null
     * @param counterpartyId   the address book entry whose IBAN the line names, or null
     * @param memberId         the member whose IBAN the line names, or null
     * @param counterpartyName the name to book it with
     * @return the suggestion
     */
    public static FinanceStatementSuggestion book(
            @Nullable Integer categoryId,
            @Nullable Integer counterpartyId,
            @Nullable Integer memberId,
            String counterpartyName) {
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
                null,
                null,
                false);
    }

    /**
     * Paying open dues.
     *
     * @param entry the dues
     * @return the suggestion
     */
    public static FinanceStatementSuggestion dues(FinanceDuesEntry entry) {
        return dues(entry, false);
    }

    /**
     * Paying open dues whose reference the line carries, which is booked on import.
     *
     * @param entry the dues
     * @return the suggestion
     */
    public static FinanceStatementSuggestion duesByReference(FinanceDuesEntry entry) {
        return dues(entry, true);
    }

    private static FinanceStatementSuggestion dues(FinanceDuesEntry entry, boolean byReference) {
        return new FinanceStatementSuggestion(
                StatementAction.DUES,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                entry.memberId(),
                entry.memberName(),
                entry.id(),
                entry.planName(),
                byReference);
    }
}
