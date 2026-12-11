/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.refusal.FinanceRefusal;
import dev.chojo.ember.feature.finance.entity.FinanceDocument;
import dev.chojo.ember.feature.finance.repository.FinanceDocumentRepository;
import dev.chojo.ember.feature.members.repository.StationMemberRepository;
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
    private final FinanceDocumentRepository stored;
    private final StationMemberRepository members;

    @Inject
    public FinanceDocumentGuards(
            FinanceDocumentService documents, FinanceDocumentRepository stored, StationMemberRepository members) {
        this.documents = documents;
        this.stored = stored;
        this.members = members;
    }

    /**
     * The document of the path, of whose accounts or funds the caller keeps all the books.
     *
     * @param session    the caller
     * @param documentId the document
     * @return the document
     */
    public FinanceDocument requireDocument(StationSession session, int documentId) {
        return stored.findById(session.stationId(), documentId)
                .filter(document -> documents.keepsBooksOf(session, document))
                .orElseThrow(FinanceRefusal.FINANCE_DOCUMENT_NOT_HERE::raise);
    }

    /**
     * The member of the path, one of the caller's station a receipt may be addressed to.
     *
     * @param session  the caller
     * @param memberId the member
     * @return the member's id
     */
    public int requireRecipient(StationSession session, int memberId) {
        return members.findById(memberId)
                .filter(member -> member.stationId() == session.stationId())
                .orElseThrow(FinanceRefusal.FINANCE_RECIPIENT_MISSING::raise)
                .id();
    }
}
