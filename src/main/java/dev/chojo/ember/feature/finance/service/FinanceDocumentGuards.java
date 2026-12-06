/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.feature.finance.entity.FinanceDocument;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

/**
 * Station checks for the routes of issued invoices and donation receipts: the document of the path belongs to
 * the caller's station and concerns only accounts the caller keeps the books of. Anything else answers as not
 * being there.
 */
@Singleton
public class FinanceDocumentGuards {
    private final FinanceDocumentService documents;

    @Inject
    public FinanceDocumentGuards(FinanceDocumentService documents) {
        this.documents = documents;
    }

    /**
     * The document of the path, of whose accounts the caller keeps all the books.
     *
     * @param session    the caller
     * @param documentId the document
     * @return the document
     */
    public FinanceDocument requireDocument(StationSession session, int documentId) {
        return documents.requireReadable(session, documentId);
    }

    /**
     * The member of the path, one of the caller's station a receipt may be addressed to.
     *
     * @param session  the caller
     * @param memberId the member
     * @return the member's id
     */
    public int requireRecipient(StationSession session, int memberId) {
        return documents.requireRecipient(session, memberId);
    }
}
