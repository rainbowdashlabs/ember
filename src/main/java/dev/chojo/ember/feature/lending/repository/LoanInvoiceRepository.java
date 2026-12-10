/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.repository;

import de.chojo.sadu.postgresql.types.PostgreSqlTypes;
import dev.chojo.ember.feature.lending.entity.LoanInvoice;
import jakarta.inject.Singleton;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static de.chojo.sadu.queries.api.call.Call.call;
import static de.chojo.sadu.queries.api.query.Query.query;

/** Data access for the invoices issued for loans. */
@Singleton
public class LoanInvoiceRepository {

    /**
     * Records an invoice issued for a loan.
     *
     * @param requestId         the loan
     * @param financeDocumentId the issued document
     * @param invoiceId         the outgoing invoice
     * @param reference         the invoice number
     */
    public void add(int requestId, int financeDocumentId, int invoiceId, String reference) {
        query("""
                INSERT INTO lending_invoice(request_id, finance_document_id, invoice_id, reference)
                VALUES (:request_id, :document_id, :invoice_id, :reference);""")
                .single(call().bind("request_id", requestId)
                        .bind("document_id", financeDocumentId)
                        .bind("invoice_id", invoiceId)
                        .bind("reference", reference))
                .insert();
    }

    /**
     * The invoices issued for a loan, the latest first.
     *
     * @param requestId the loan
     * @return the invoices
     */
    public List<LoanInvoice> findByRequest(int requestId) {
        return query(
                        "SELECT %s FROM lending_invoice WHERE request_id = :request_id ORDER BY issued_at DESC, id DESC;",
                        LoanInvoice.COLUMNS)
                .single(call().bind("request_id", requestId))
                .map(LoanInvoice.map())
                .all();
    }

    /**
     * The loans some invoices were issued for.
     *
     * @param invoiceIds the invoices
     * @return the loan by invoice, for the invoices issued for a loan
     */
    public Map<Integer, Integer> requestsOf(Collection<Integer> invoiceIds) {
        if (invoiceIds.isEmpty()) return Map.of();
        return query("SELECT invoice_id, request_id FROM lending_invoice WHERE invoice_id = ANY(:ids);")
                .single(call().bind("ids", List.copyOf(invoiceIds), PostgreSqlTypes.INTEGER))
                .map(row -> Map.entry(row.getInt("invoice_id"), row.getInt("request_id")))
                .all()
                .stream()
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue, (first, second) -> first));
    }
}
