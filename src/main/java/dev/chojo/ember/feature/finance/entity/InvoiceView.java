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
 * @param origin        how it came to the station: uploaded, issued, issued for dues, or a reimbursement's receipt
 * @param issued        the document it was issued as, where it was issued here, for a reader who keeps the books of its account
 *                      or fund; null for any other invoice and reader, and always for the people of a partner station
 * @param payments      the bookings that paid on it, the earliest first; empty in lists
 * @param actions       what the reader may do with it; empty in lists, which offer nothing to do
 * @param uploadedBy    the name of the member who uploaded it, for an uploaded invoice; null for one that arrived by
 *                      mail, came about otherwise or whose member is gone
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
        InvoiceOrigin origin,
        @Nullable IssuedDocument issued,
        List<ClaimPaymentLine> payments,
        List<InvoiceAction> actions,
        @Nullable String uploadedBy) {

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
                origin,
                issued,
                payments,
                actions,
                uploadedBy);
    }

    /**
     * The same invoice without anything of its file and its document, for a reader who only gets its row.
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
                origin,
                null,
                payments,
                actions,
                uploadedBy);
    }

    /**
     * The same invoice without the document it was issued as, for a reader who does not keep its books.
     *
     * @return the invoice without its document
     */
    public InvoiceView withoutIssued() {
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
                origin,
                null,
                payments,
                actions,
                uploadedBy);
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
                origin,
                issued,
                List.copyOf(paid),
                actions,
                uploadedBy);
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
                origin,
                issued,
                payments,
                List.copyOf(allowed),
                uploadedBy);
    }

    /**
     * The same invoice with the name of the member who uploaded it.
     *
     * @param name the member's name, or null where nobody is known
     * @return the invoice with its uploader
     */
    public InvoiceView withUploader(@Nullable String name) {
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
                origin,
                issued,
                payments,
                actions,
                name);
    }
}
