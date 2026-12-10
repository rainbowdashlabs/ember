/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.entity;

import de.chojo.sadu.mapper.rowmapper.RowMapping;

import java.time.Instant;

import static de.chojo.sadu.queries.converter.StandardValueConverter.INSTANT_TIMESTAMP;

/**
 * A document filed with a loan, as its lending managers read it.
 *
 * @param documentId the document
 * @param kind       what it is for the loan
 * @param title      what it is called
 * @param fileName   the name it is downloaded under
 * @param filedAt    when it was filed with the loan
 */
public record LoanDocument(int documentId, LoanDocumentKind kind, String title, String fileName, Instant filedAt) {

    public static RowMapping<LoanDocument> map() {
        return row -> new LoanDocument(
                row.getInt("document_id"),
                row.getEnum("kind", LoanDocumentKind.class),
                row.getString("title"),
                row.getString("file_name"),
                row.get("created_at", INSTANT_TIMESTAMP));
    }
}
