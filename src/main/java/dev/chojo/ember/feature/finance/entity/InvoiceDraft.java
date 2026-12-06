/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import org.jspecify.annotations.Nullable;

import java.time.LocalDate;

/**
 * What somebody enters about an invoice while checking it.
 *
 * @param amountCents     the gross amount, always above zero; the direction decides whether it is paid or received
 * @param vatRatePermille the VAT rate in tenths of a percent, or null
 * @param vatCents        the VAT contained in the gross amount, or null
 * @param fundId          the fund of a split account it belongs to, or null for the first fund
 */
public record InvoiceDraft(
        @Nullable InvoiceDirection direction,
        @Nullable Integer accountId,
        @Nullable Integer categoryId,
        @Nullable Integer counterpartyId,
        @Nullable Integer memberId,
        @Nullable String counterpartyName,
        @Nullable String invoiceNumber,
        @Nullable LocalDate invoiceDate,
        @Nullable LocalDate dueDate,
        @Nullable Long amountCents,
        @Nullable Integer vatRatePermille,
        @Nullable Long vatCents,
        @Nullable String note,
        @Nullable Integer fundId) {

    /**
     * An invoice of an account's first fund, or of an account that is not split.
     *
     * @param direction       whether money is paid or received
     * @param accountId       the account it is paid from or into
     * @param categoryId      what it is for
     * @param counterpartyId  the address book entry it is from or to
     * @param memberId        the member it is from or to
     * @param counterpartyName a name typed by hand
     * @param invoiceNumber   its number
     * @param invoiceDate     the day it was issued
     * @param dueDate         the day it is due
     * @param amountCents     the gross amount
     * @param vatRatePermille the VAT rate in tenths of a percent
     * @param vatCents        the VAT contained in the gross amount
     * @param note            a note
     */
    public InvoiceDraft(
            @Nullable InvoiceDirection direction,
            @Nullable Integer accountId,
            @Nullable Integer categoryId,
            @Nullable Integer counterpartyId,
            @Nullable Integer memberId,
            @Nullable String counterpartyName,
            @Nullable String invoiceNumber,
            @Nullable LocalDate invoiceDate,
            @Nullable LocalDate dueDate,
            @Nullable Long amountCents,
            @Nullable Integer vatRatePermille,
            @Nullable Long vatCents,
            @Nullable String note) {
        this(
                direction,
                accountId,
                categoryId,
                counterpartyId,
                memberId,
                counterpartyName,
                invoiceNumber,
                invoiceDate,
                dueDate,
                amountCents,
                vatRatePermille,
                vatCents,
                note,
                null);
    }
}
