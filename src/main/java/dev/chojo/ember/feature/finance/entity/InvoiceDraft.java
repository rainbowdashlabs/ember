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
        @Nullable String note) {}
