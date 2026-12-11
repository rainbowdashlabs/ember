/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import de.chojo.sadu.mapper.rowmapper.RowMapping;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.time.LocalDate;

import static de.chojo.sadu.queries.converter.StandardValueConverter.INSTANT_TIMESTAMP;

/**
 * An invoice kept with a station's finances.
 *
 * @param documentId       the document holding its file
 * @param accountId        the account it is paid from or into, null while it is in the inbox without one
 * @param fundId           the fund of its account the invoice belongs to, which its payment is booked on, or null without an account
 * @param categoryId       what the money is for, null while it is in the inbox without one
 * @param counterpartyName the name of whoever it is from or to as it was when entered
 * @param amountCents      the gross amount, null while it is in the inbox without one
 * @param vatRatePermille  the VAT rate in tenths of a percent for reference, or null; an issued invoice sets it only
 *                         where all its taxed positions share one rate, and it is never read to work the tax out again
 * @param vatCents         the VAT contained in the gross amount for reference, or null
 * @param bookingId        the latest booking that paid on it, null while nothing was paid
 * @param paidOn           the day of its last payment, set exactly while it is paid in full
 * @param paidCopy         whether a copy of its file with a paid stamp is served in place of the original
 * @param claimId          the claim the invoice owns, or the claim of the dues an issued dues invoice bills
 * @param paidCents        what was paid on that claim so far, which may be less than its amount
 * @param billsDues        whether it is an invoice issued for dues, which is paid and changed at the dues
 */
public record FinanceInvoice(
        int id,
        int stationId,
        int documentId,
        InvoiceDirection direction,
        InvoiceStatus status,
        @Nullable Integer accountId,
        @Nullable Integer fundId,
        @Nullable Integer categoryId,
        @Nullable Integer counterpartyId,
        @Nullable Integer memberId,
        String counterpartyName,
        String invoiceNumber,
        @Nullable LocalDate invoiceDate,
        @Nullable LocalDate dueDate,
        @Nullable Long amountCents,
        @Nullable Integer vatRatePermille,
        @Nullable Long vatCents,
        String note,
        @Nullable Integer bookingId,
        @Nullable LocalDate paidOn,
        boolean paidCopy,
        @Nullable Integer createdBy,
        Instant createdAt,
        Instant updatedAt,
        int claimId,
        long paidCents,
        boolean billsDues) {

    /**
     * What is still owed on the invoice, never below zero.
     *
     * @return the open rest in cents
     */
    public long openCents() {
        long amount = amountCents == null ? 0 : amountCents;
        return Math.max(0, amount - paidCents);
    }

    /** Reads an invoice row. */
    public static RowMapping<FinanceInvoice> map() {
        return row -> new FinanceInvoice(
                row.getInt("id"),
                row.getInt("station_id"),
                row.getInt("document_id"),
                row.getEnum("direction", InvoiceDirection.class),
                row.getEnum("status", InvoiceStatus.class),
                row.getObject("account_id", Integer.class),
                row.getObject("fund_id", Integer.class),
                row.getObject("category_id", Integer.class),
                row.getObject("counterparty_id", Integer.class),
                row.getObject("member_id", Integer.class),
                row.getString("counterparty_name"),
                row.getString("invoice_number"),
                row.getObject("invoice_date", LocalDate.class),
                row.getObject("due_date", LocalDate.class),
                row.getObject("amount_cents", Long.class),
                row.getObject("vat_rate_permille", Integer.class),
                row.getObject("vat_cents", Long.class),
                row.getString("note"),
                row.getObject("booking_id", Integer.class),
                row.getObject("paid_on", LocalDate.class),
                row.getBoolean("paid_copy"),
                row.getObject("created_by", Integer.class),
                row.get("created_at", INSTANT_TIMESTAMP),
                row.get("updated_at", INSTANT_TIMESTAMP),
                row.getInt("claim_id"),
                row.getLong("paid_cents"),
                row.getBoolean("bills_dues"));
    }
}
