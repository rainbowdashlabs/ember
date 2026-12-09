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
 * @param reading       what was read from the file as it arrived, or null where nothing could be
 * @param ownReceipt    whether the invoice is the receipt of a reimbursement the reader asked for, which a second
 *                      person approves and pays
 * @param fileWithheld  whether the reader gets the invoice without its file: an invoice the station issued shows a
 *                      reader who does not keep the books of its account only its row, since the file carries the
 *                      recipient's postal address
 * @param payments      the bookings that paid on it, the earliest first; empty in lists
 */
public record InvoiceView(
        FinanceInvoice invoice,
        String title,
        String fileName,
        String mimeType,
        long sizeBytes,
        @Nullable Integer bookingYear,
        @Nullable Integer bookingNumber,
        @Nullable InvoiceReading reading,
        boolean ownReceipt,
        boolean fileWithheld,
        List<InvoicePaymentLine> payments) {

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
                reading,
                own,
                fileWithheld,
                payments);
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
                null,
                ownReceipt,
                true,
                payments);
    }

    /**
     * The same invoice with the bookings that paid on it.
     *
     * @param paid the payments, the earliest first
     * @return the invoice with its payments
     */
    public InvoiceView withPayments(List<InvoicePaymentLine> paid) {
        return new InvoiceView(
                invoice,
                title,
                fileName,
                mimeType,
                sizeBytes,
                bookingYear,
                bookingNumber,
                reading,
                ownReceipt,
                fileWithheld,
                List.copyOf(paid));
    }
}
