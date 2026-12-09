/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * An invoice with the file it is kept in.
 *
 * @param title     what the document is called
 * @param fileName  the name it was uploaded under
 * @param mimeType  what kind of file it is
 * @param sizeBytes     how large the file is
 * @param bookingYear   the financial year of the latest booking that paid on it, null while nothing was paid
 * @param bookingNumber that booking's number within its account and year, null while nothing was paid
 * @param bookingReference that booking's number as it is printed, such as {@code 2026/27-0007}, null while nothing was
 *                      paid
 * @param reading       what was read from the file as it arrived, or null where nothing could be
 * @param ownReceipt    whether the invoice is the receipt of a reimbursement the reader asked for, which a second
 *                      person approves and pays
 * @param fileWithheld  whether the reader gets the invoice without its file: an invoice the station issued shows a
 *                      reader who does not keep the books of its account only its row, since the file carries the
 *                      recipient's postal address
 * @param payments      the bookings that paid on it, the earliest first; empty in lists
 * @param actions       what the reader may do with it; empty in lists, which offer nothing to do
 */
public record InvoiceView(
        FinanceInvoice invoice,
        String title,
        String fileName,
        String mimeType,
        long sizeBytes,
        @Nullable Integer bookingYear,
        @Nullable Integer bookingNumber,
        @Nullable String bookingReference,
        @Nullable InvoiceReading reading,
        boolean ownReceipt,
        boolean fileWithheld,
        List<ClaimPaymentLine> payments,
        List<InvoiceAction> actions) {

    /**
     * The same invoice, marked as the reader's own receipt or not.
     *
     * @param own whether the invoice is the receipt of a reimbursement the reader asked for
     * @return the marked invoice
     */
    public InvoiceView withOwnReceipt(boolean own) {
        return new InvoiceView(
                invoice,
                title,
                fileName,
                mimeType,
                sizeBytes,
                bookingYear,
                bookingNumber,
                bookingReference,
                reading,
                own,
                fileWithheld,
                payments,
                actions);
    }

    /**
     * The same invoice without anything of its file, for a reader who only gets its row.
     *
     * @return the invoice without its file
     */
    public InvoiceView withoutFile() {
        return new InvoiceView(
                invoice,
                invoice.invoiceNumber(),
                "",
                "",
                0,
                bookingYear,
                bookingNumber,
                bookingReference,
                null,
                ownReceipt,
                true,
                payments,
                actions);
    }

    /**
     * The same invoice with the bookings that paid on it.
     *
     * @param paid the payments, the earliest first
     * @return the invoice with its payments
     */
    public InvoiceView withPayments(List<ClaimPaymentLine> paid) {
        return new InvoiceView(
                invoice,
                title,
                fileName,
                mimeType,
                sizeBytes,
                bookingYear,
                bookingNumber,
                bookingReference,
                reading,
                ownReceipt,
                fileWithheld,
                List.copyOf(paid),
                actions);
    }

    /**
     * The same invoice with what the reader may do with it.
     *
     * @param allowed the actions
     * @return the invoice with its actions
     */
    public InvoiceView withActions(List<InvoiceAction> allowed) {
        return new InvoiceView(
                invoice,
                title,
                fileName,
                mimeType,
                sizeBytes,
                bookingYear,
                bookingNumber,
                bookingReference,
                reading,
                ownReceipt,
                fileWithheld,
                payments,
                List.copyOf(allowed));
    }
}
