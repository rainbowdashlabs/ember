/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.feature.documents.repository.DocumentRepository;
import dev.chojo.ember.feature.documents.service.DocumentService;
import dev.chojo.ember.feature.finance.repository.FinanceDocumentRepository;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

import java.util.ArrayList;
import java.util.List;

/**
 * The files of the finances that concern a member, for their personal data export: the receipts of their
 * reimbursements and every invoice naming them, as filed and, once paid, as the stamped copy, and the donation
 * receipts issued to them. The rows themselves leave through the export of the tracked tables; these are the
 * files those rows point at, which are kept outside the member's documents, and the log of when the documents
 * issued to them were mailed, which hangs off those documents where the tracked export cannot follow it.
 */
@Singleton
public class FinanceMemberFiles {
    private static final String PAID_PREFIX = "paid-";

    private final FinanceDocumentRepository documents;
    private final DocumentRepository files;
    private final DocumentService store;

    @Inject
    public FinanceMemberFiles(FinanceDocumentRepository documents, DocumentRepository files, DocumentService store) {
        this.documents = documents;
        this.files = files;
        this.store = store;
    }

    /**
     * The finance files of a member.
     *
     * @param memberId the member
     * @return each file with the name it is filed under, those the store lost left out
     */
    public List<FinanceMemberFile> filesOf(int memberId) {
        var result = new ArrayList<FinanceMemberFile>();
        for (int documentId : documents.memberFiles(memberId)) {
            var document = files.findById(documentId).orElse(null);
            if (document == null) continue;
            store.read(document)
                    .ifPresent(data -> result.add(new FinanceMemberFile(document.id(), document.fileName(), data)));
            store.readPaidCopy(document)
                    .ifPresent(data ->
                            result.add(new FinanceMemberFile(document.id(), PAID_PREFIX + document.fileName(), data)));
        }
        return result;
    }

    /**
     * When the documents issued to a member were mailed and to which address.
     *
     * @param memberId the member
     * @return one entry per mailing, the oldest first
     */
    public List<FinanceDocumentRepository.MemberMail> mailsOf(int memberId) {
        return documents.mailsTo(memberId);
    }

    /**
     * A finance file of a member.
     *
     * @param documentId the stored document
     * @param fileName   the name it is filed under
     * @param data       its bytes
     */
    public record FinanceMemberFile(int documentId, String fileName, byte[] data) {}
}
