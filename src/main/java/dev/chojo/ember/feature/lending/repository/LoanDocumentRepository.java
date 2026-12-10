/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.repository;

import dev.chojo.ember.feature.lending.entity.LoanDocument;
import dev.chojo.ember.feature.lending.entity.LoanDocumentKind;
import jakarta.inject.Singleton;

import java.util.List;
import java.util.Optional;

import static de.chojo.sadu.queries.api.call.Call.call;
import static de.chojo.sadu.queries.api.query.Query.query;

/** Data access for the documents filed with loans, such as their rental agreements. */
@Singleton
public class LoanDocumentRepository {

    private static final String SELECT = """
            SELECT l.document_id, l.kind, l.created_at, d.title, d.file_name
            FROM lending_request_document l
            JOIN member_document d ON d.id = l.document_id
            """;

    /**
     * Files a document with a loan.
     *
     * @param loanId     the loan
     * @param documentId the document, filed bound to nobody
     * @param kind       what it is for the loan
     * @return the document as the loan lists it
     */
    public LoanDocument link(int loanId, int documentId, LoanDocumentKind kind) {
        query("""
                INSERT INTO lending_request_document(request_id, document_id, kind)
                VALUES (:request_id, :document_id, :kind);""")
                .single(call().bind("request_id", loanId)
                        .bind("document_id", documentId)
                        .bind("kind", kind))
                .insert();
        return find(loanId, documentId).orElseThrow();
    }

    /**
     * The documents filed with a loan.
     *
     * @param loanId the loan
     * @return the documents, the earliest filed first
     */
    public List<LoanDocument> findByLoan(int loanId) {
        return query(SELECT + "WHERE l.request_id = :request_id ORDER BY l.created_at, l.id;")
                .single(call().bind("request_id", loanId))
                .map(LoanDocument.map())
                .all();
    }

    /**
     * One document filed with a loan.
     *
     * @param loanId     the loan
     * @param documentId the document
     * @return the document, empty where it is not filed with that loan
     */
    public Optional<LoanDocument> find(int loanId, int documentId) {
        return query(SELECT + "WHERE l.request_id = :request_id AND l.document_id = :document_id;")
                .single(call().bind("request_id", loanId).bind("document_id", documentId))
                .map(LoanDocument.map())
                .first();
    }
}
