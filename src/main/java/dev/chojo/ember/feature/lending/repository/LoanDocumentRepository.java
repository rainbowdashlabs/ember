/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.repository;

import de.chojo.sadu.postgresql.types.PostgreSqlTypes;
import dev.chojo.ember.feature.lending.entity.LoanDocument;
import dev.chojo.ember.feature.lending.entity.LoanDocumentKind;
import jakarta.inject.Singleton;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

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

    /**
     * The document of a kind filed last with a loan, such as its current rental agreement.
     *
     * @param loanId the loan
     * @param kind   what the document is for the loan
     * @return the document, empty where none of that kind is filed
     */
    public Optional<LoanDocument> findLatest(int loanId, LoanDocumentKind kind) {
        return query(
                        SELECT
                                + "WHERE l.request_id = :request_id AND l.kind = :kind ORDER BY l.created_at DESC, l.id DESC LIMIT 1;")
                .single(call().bind("request_id", loanId).bind("kind", kind))
                .map(LoanDocument.map())
                .first();
    }

    /**
     * The current rental agreement of each of several loans, the latest filed, with whether the borrower signed it.
     *
     * @param loanIds the loans
     * @return the agreements by loan; a loan without one is left out
     */
    public Map<Integer, AgreementMark> findAgreementMarks(Collection<Integer> loanIds) {
        if (loanIds.isEmpty()) return Map.of();
        return query("""
                        SELECT DISTINCT ON (l.request_id) l.request_id, l.document_id, s.id IS NOT NULL AS signed
                        FROM lending_request_document l
                        LEFT JOIN lending_agreement_signature s ON s.document_id = l.document_id
                        WHERE l.request_id = ANY(:ids::INT[]) AND l.kind = :kind
                        ORDER BY l.request_id, l.created_at DESC, l.id DESC;""")
                .single(call().bind("ids", List.copyOf(loanIds), PostgreSqlTypes.INTEGER)
                        .bind("kind", LoanDocumentKind.RENTAL_AGREEMENT))
                .map(row -> new AgreementMark(
                        row.getInt("request_id"), row.getInt("document_id"), row.getBoolean("signed")))
                .all()
                .stream()
                .collect(Collectors.toUnmodifiableMap(AgreementMark::loanId, mark -> mark));
    }

    /**
     * The current rental agreement of a loan as a list of loans marks it.
     *
     * @param loanId     the loan
     * @param documentId the agreement
     * @param signed     whether the borrower signed it
     */
    public record AgreementMark(int loanId, int documentId, boolean signed) {}

    /**
     * Holds a loan until the running transaction ends, so the documents filed with it and their signatures are read
     * and changed by one caller at a time.
     *
     * @param loanId the loan
     * @return whether the loan is there
     */
    public boolean lockLoan(int loanId) {
        return query("SELECT id FROM lending_request WHERE id = :id FOR UPDATE;")
                .single(call().bind("id", loanId))
                .map(row -> row.getInt("id"))
                .first()
                .isPresent();
    }
}
