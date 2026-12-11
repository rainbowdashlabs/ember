/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.List;

/**
 * A booking as an account's list shows it.
 *
 * @param reference        the booking's number as it is printed, such as {@code 2026-0007} or {@code 2026/27-0007}
 * @param otherAccountId   for a transfer, the account on the other side; null otherwise
 * @param otherAccountName for a transfer, that account's name; null otherwise
 * @param otherFundId      for a transfer, the fund on the other side; null otherwise
 * @param invoiceId        the invoice the booking paid, or null
 * @param confirmedBy      the number of the donation receipt that confirms the booking, or null; a confirmed
 *                         booking stays as it is
 * @param claimId          the claim the booking paid, an invoice, dues or a partner station's dues copied here, or null;
 *                         such a booking is changed and taken back through its claim only
 * @param duesPlanId       the dues plan whose claim the booking paid, or null
 * @param statementId      the bank statement whose line the booking was booked as, matched to or paid with, or null
 * @param statementLineId  that line, or null; amount and day of such a booking come from the line and stay
 * @param statementAt      when that statement was done, or read while it is still under review; null without one
 * @param actions          what the reader may do with the booking
 */
public record BookingLine(
        FinanceBooking booking,
        String reference,
        @Nullable Integer otherAccountId,
        @Nullable String otherAccountName,
        @Nullable Integer otherFundId,
        @Nullable Integer invoiceId,
        @Nullable String confirmedBy,
        @Nullable Integer claimId,
        @Nullable Integer duesPlanId,
        @Nullable Integer statementId,
        @Nullable Integer statementLineId,
        @Nullable Instant statementAt,
        List<BookingAction> actions) {

    /**
     * The same booking with what the reader may do with it.
     *
     * @param allowed the actions
     * @return the booking with its actions
     */
    public BookingLine withActions(List<BookingAction> allowed) {
        return new BookingLine(
                booking,
                reference,
                otherAccountId,
                otherAccountName,
                otherFundId,
                invoiceId,
                confirmedBy,
                claimId,
                duesPlanId,
                statementId,
                statementLineId,
                statementAt,
                List.copyOf(allowed));
    }
}
