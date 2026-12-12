/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.entity;

import de.chojo.sadu.mapper.rowmapper.RowMapping;
import org.jspecify.annotations.Nullable;

import java.time.Instant;

import static de.chojo.sadu.queries.converter.StandardValueConverter.INSTANT_TIMESTAMP;

/**
 * An invoice issued through the finances for a loan.
 *
 * @param id                the link
 * @param requestId         the loan
 * @param financeDocumentId the issued document, or {@code null} once the finances deleted it
 * @param invoiceId         the outgoing invoice, or {@code null} once the finances deleted it
 * @param reference         the invoice number
 * @param issuedAt          when it was issued
 */
public record LoanInvoice(
        int id,
        int requestId,
        @Nullable Integer financeDocumentId,
        @Nullable Integer invoiceId,
        String reference,
        Instant issuedAt) {

    /** The columns {@link #map()} reads. */
    public static final String COLUMNS = "id, request_id, finance_document_id, invoice_id, reference, issued_at";

    /** Reads one row. */
    public static RowMapping<LoanInvoice> map() {
        return row -> new LoanInvoice(
                row.getInt("id"),
                row.getInt("request_id"),
                row.getObject("finance_document_id", Integer.class),
                row.getObject("invoice_id", Integer.class),
                row.getString("reference"),
                row.get("issued_at", INSTANT_TIMESTAMP));
    }
}
