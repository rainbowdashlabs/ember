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
import java.util.List;

import static de.chojo.sadu.queries.converter.StandardValueConverter.INSTANT_TIMESTAMP;

/**
 * An invoice or a donation receipt a holder issued, with when it was last mailed.
 *
 * @param reference        the number as printed, such as RE-2026-0012
 * @param documentId       the stored PDF
 * @param invoiceId        the outgoing invoice an invoice is, null for a receipt
 * @param invoiceStatus    where that invoice stands, null for a receipt or once the invoice is gone
 * @param accountId        the account of that invoice, null for a receipt
 * @param memberId         the member it is addressed to, or null
 * @param counterpartyId   the address book entry it is addressed to, or null
 * @param recipientAddress the postal address it is addressed to, empty where none was given
 * @param recipientEmail   where it is mailed by default, empty where no address is known
 * @param amountCents      what it states: what is owed for an invoice, what was donated for a receipt
 * @param fileName         the name its PDF is filed under
 * @param lastSentTo       where it was last mailed, null where it never was
 * @param lastSentAt       when it was last mailed, null where it never was
 * @param bookings         the bookings a donation receipt confirms, each with what a link to it needs; only the list
 *                         of receipts read at the station fills it, every other read and a partner station get none
 */
public record FinanceDocument(
        int id,
        int stationId,
        int holderId,
        FinanceDocumentKind kind,
        int year,
        int number,
        String reference,
        int documentId,
        @Nullable Integer invoiceId,
        @Nullable InvoiceStatus invoiceStatus,
        @Nullable Integer accountId,
        @Nullable Integer memberId,
        @Nullable Integer counterpartyId,
        String recipientName,
        String recipientAddress,
        String recipientEmail,
        long amountCents,
        LocalDate issuedOn,
        String purpose,
        String fileName,
        @Nullable String lastSentTo,
        @Nullable Instant lastSentAt,
        Instant createdAt,
        List<DocumentBooking> bookings) {

    /**
     * The same document with the bookings it confirms.
     *
     * @param confirmed the bookings
     * @return the document
     */
    public FinanceDocument withBookings(List<DocumentBooking> confirmed) {
        return new FinanceDocument(
                id,
                stationId,
                holderId,
                kind,
                year,
                number,
                reference,
                documentId,
                invoiceId,
                invoiceStatus,
                accountId,
                memberId,
                counterpartyId,
                recipientName,
                recipientAddress,
                recipientEmail,
                amountCents,
                issuedOn,
                purpose,
                fileName,
                lastSentTo,
                lastSentAt,
                createdAt,
                List.copyOf(confirmed));
    }

    /** Reads a document row joined with its invoice, its file and its latest mail. */
    public static RowMapping<FinanceDocument> map() {
        return row -> new FinanceDocument(
                row.getInt("id"),
                row.getInt("station_id"),
                row.getInt("holder_id"),
                row.getEnum("kind", FinanceDocumentKind.class),
                row.getInt("year"),
                row.getInt("number"),
                row.getString("reference"),
                row.getInt("document_id"),
                row.getObject("invoice_id", Integer.class),
                row.getString("invoice_status") == null ? null : row.getEnum("invoice_status", InvoiceStatus.class),
                row.getObject("account_id", Integer.class),
                row.getObject("member_id", Integer.class),
                row.getObject("counterparty_id", Integer.class),
                row.getString("recipient_name"),
                row.getString("recipient_address"),
                row.getString("recipient_email"),
                row.getLong("amount_cents"),
                row.getObject("issued_on", LocalDate.class),
                row.getString("purpose"),
                row.getString("file_name"),
                row.getString("last_sent_to"),
                row.get("last_sent_at", INSTANT_TIMESTAMP),
                row.get("created_at", INSTANT_TIMESTAMP),
                List.of());
    }
}
