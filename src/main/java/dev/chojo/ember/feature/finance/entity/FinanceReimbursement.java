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
import java.util.Objects;

import static de.chojo.sadu.queries.converter.StandardValueConverter.INSTANT_TIMESTAMP;

/**
 * A member asking for money they laid out back, with where it stands. Read for somebody working through the
 * reimbursements, it also carries what that reader may do with it.
 *
 * @param memberId      the member paid back, null once the member is gone
 * @param memberName    the member's name as their receipt carries it, empty once the receipt is gone
 * @param description   what the money was laid out for
 * @param amountCents   the amount asked back, in euro cents; while the receipt is kept, its amount
 * @param status        where it stands, read off its outcome and its receipt
 * @param rejectReason  why it was rejected, empty otherwise
 * @param invoiceId     the invoice holding the receipt, null once the receipt is gone
 * @param accountId     the account it is assigned to, null while it waits to be sorted
 * @param fundId        the fund of that account it is paid from, null while it waits to be sorted
 * @param assignedAt    when it was last assigned, null while it waits to be sorted
 * @param categoryId    the category the receipt is booked under, null while it has none
 * @param paidOn        the day it was paid in full, null while not
 * @param bookingYear   the financial year of the latest booking that paid on it, null while nothing was paid
 * @param bookingNumber that booking's number, null while nothing was paid
 * @param bookingReference that booking's number as it is printed, such as {@code 2026/27-0007}, null while nothing
 *                      was paid
 * @param fileName      the name of the receipt's file, null once the receipt is gone
 * @param mimeType      what kind of file the receipt is, null once the receipt is gone
 * @param paidCents     what was paid on its receipt so far, which while partly paid is less than its amount
 * @param sorts         whether the reader sorts it: assigns it to an account and fund or takes it back to sorting;
 *                      false for one of their own and where it is read without such a reader
 * @param handles       whether the reader handles it on its account or fund: approves, pays, rejects or returns it;
 *                      false for one of their own and where it is read without such a reader
 */
public record FinanceReimbursement(
        int id,
        int stationId,
        @Nullable Integer memberId,
        String memberName,
        String description,
        long amountCents,
        ReimbursementStatus status,
        String rejectReason,
        @Nullable Integer invoiceId,
        @Nullable Integer accountId,
        @Nullable Integer fundId,
        @Nullable Instant assignedAt,
        @Nullable Integer categoryId,
        @Nullable LocalDate paidOn,
        @Nullable Integer bookingYear,
        @Nullable Integer bookingNumber,
        @Nullable String bookingReference,
        @Nullable String fileName,
        @Nullable String mimeType,
        Instant createdAt,
        Instant updatedAt,
        long paidCents,
        boolean sorts,
        boolean handles) {

    /**
     * Whether it is assigned to an account and fund.
     *
     * @return true once whoever sorts reimbursements assigned it
     */
    public boolean assigned() {
        return accountId != null;
    }

    /**
     * The same reimbursement with what its reader may do with it.
     *
     * @param sorts   whether the reader sorts it
     * @param handles whether the reader handles it
     * @return the reimbursement
     */
    public FinanceReimbursement forReader(boolean sorts, boolean handles) {
        return new FinanceReimbursement(
                id,
                stationId,
                memberId,
                memberName,
                description,
                amountCents,
                status,
                rejectReason,
                invoiceId,
                accountId,
                fundId,
                assignedAt,
                categoryId,
                paidOn,
                bookingYear,
                bookingNumber,
                bookingReference,
                fileName,
                mimeType,
                createdAt,
                updatedAt,
                paidCents,
                sorts,
                handles);
    }

    /**
     * Reads a reimbursement row joined with its receipt invoice, its file and the booking that paid it, with the
     * station's {@code year_start_month}.
     */
    public static RowMapping<FinanceReimbursement> map() {
        return row -> {
            String outcome = row.getString("outcome");
            String receipt = row.getString("invoice_status");
            Long invoiceAmount = row.getObject("invoice_amount_cents", Long.class);
            Integer accountId = row.getObject("account_id", Integer.class);
            return new FinanceReimbursement(
                    row.getInt("id"),
                    row.getInt("station_id"),
                    row.getObject("member_id", Integer.class),
                    Objects.requireNonNullElse(row.getString("counterparty_name"), ""),
                    row.getString("description"),
                    invoiceAmount == null ? row.getLong("amount_cents") : invoiceAmount,
                    ReimbursementStatus.of(
                            outcome == null ? null : ReimbursementOutcome.valueOf(outcome),
                            receipt == null ? null : InvoiceStatus.valueOf(receipt),
                            accountId != null),
                    row.getString("reject_reason"),
                    row.getObject("invoice_id", Integer.class),
                    accountId,
                    row.getObject("fund_id", Integer.class),
                    row.get("assigned_at", INSTANT_TIMESTAMP),
                    row.getObject("category_id", Integer.class),
                    row.getObject("paid_on", LocalDate.class),
                    row.getObject("booking_year", Integer.class),
                    row.getObject("booking_number", Integer.class),
                    FinanceBooking.referenceIn(row),
                    row.getString("file_name"),
                    row.getString("mime_type"),
                    row.get("created_at", INSTANT_TIMESTAMP),
                    row.get("updated_at", INSTANT_TIMESTAMP),
                    Objects.requireNonNullElse(row.getObject("paid_cents", Long.class), 0L),
                    false,
                    false);
        };
    }
}
