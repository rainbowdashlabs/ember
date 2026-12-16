/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.api.refusal.FinanceRefusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.feature.documents.repository.DocumentRepository;
import dev.chojo.ember.feature.documents.service.DocumentService;
import dev.chojo.ember.feature.finance.entity.FinanceReimbursement;
import dev.chojo.ember.feature.finance.entity.InvoiceStatus;
import dev.chojo.ember.feature.finance.entity.ReimbursementOutcome;
import dev.chojo.ember.feature.finance.entity.ReimbursementStatus;
import dev.chojo.ember.feature.finance.entity.ReimbursementStep;
import dev.chojo.ember.feature.finance.repository.FinanceInvoiceRepository;
import dev.chojo.ember.feature.finance.repository.FinanceReimbursementRepository;
import dev.chojo.ember.util.sql.Transactions;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Set;

/**
 * Ends reimbursements without paying them, letting their receipts go: when the member withdraws one, when it is
 * rejected, and when the member is deleted while some of theirs still run. A paid reimbursement is never ended
 * this way, since its receipt is a booked record.
 */
@Singleton
public class ReimbursementClosing {
    private static final Logger log = LoggerFactory.getLogger(ReimbursementClosing.class);

    private final FinanceReimbursementRepository reimbursements;
    private final FinanceInvoiceRepository invoices;
    private final DocumentRepository documents;
    private final DocumentService documentService;

    @Inject
    public ReimbursementClosing(
            FinanceReimbursementRepository reimbursements,
            FinanceInvoiceRepository invoices,
            DocumentRepository documents,
            DocumentService documentService) {
        this.reimbursements = reimbursements;
        this.invoices = invoices;
        this.documents = documents;
        this.documentService = documentService;
    }

    /**
     * Ends a reimbursement without paying it, while its receipt still stands in one of the states given, and lets
     * the receipt go with it. The receipt is locked, so nobody approves or pays it meanwhile; its files are removed
     * once the reimbursement is closed for good.
     *
     * @param reimbursement the reimbursement
     * @param outcome       how it ends
     * @param reason        why it was rejected, empty for one withdrawn
     * @param receiptStates the states its receipt may stand in
     */
    public void close(
            FinanceReimbursement reimbursement,
            ReimbursementOutcome outcome,
            String reason,
            Set<InvoiceStatus> receiptStates) {
        Integer invoiceId = reimbursement.invoiceId();
        if (invoiceId == null) throw FinanceRefusal.REIMBURSEMENT_STATE_LOCKED.raise();
        Transactions.run(() -> {
            var invoice = invoices.lock(invoiceId)
                    .filter(found -> receiptStates.contains(found.status()))
                    .orElseThrow(FinanceRefusal.REIMBURSEMENT_STATE_LOCKED::raise);
            if (invoice.paidCents() > 0) throw FinanceRefusal.CLAIM_HAS_PAYMENTS.raise();
            var document = documents
                    .findById(invoice.documentId())
                    .filter(found -> !found.sealed())
                    .orElseThrow(FinanceRefusal.REIMBURSEMENT_STATE_LOCKED::raise);
            if (!reimbursements.close(reimbursement.id(), outcome, reason)) {
                throw FinanceRefusal.REIMBURSEMENT_STATE_LOCKED.raise();
            }
            documents.delete(document.id());
            Transactions.afterCommit(() -> documentService.deleteFiles(document));
        });
    }

    /**
     * Withdraws the reimbursements of a member being deleted that still run, submitted, assigned or approved and
     * unpaid, the way the member would withdraw them, so their receipts and files go with them. Paid ones stay as
     * booked records. One that cannot be withdrawn any more, because it moved on meanwhile and its receipt was paid or
     * is gone, is left as it is and logged, so it never holds up the erasure. One forwarded to a partner station is
     * recalled there through the queue, which the partner station refuses once it approved it. A mail address kept on
     * any of them for a member who left before is removed.
     *
     * @param stationId the member's station
     * @param memberId  the member
     */
    public void memberDeleted(int stationId, int memberId) {
        for (var reimbursement : reimbursements.findByMember(stationId, memberId)) {
            reimbursements.clearFormerMail(reimbursement.id());
            var status = reimbursement.status();
            if (status != ReimbursementStatus.SUBMITTED
                    && status != ReimbursementStatus.ASSIGNED
                    && status != ReimbursementStatus.APPROVED) continue;
            try {
                Integer partnerId = reimbursement.partnerId();
                if (partnerId != null) {
                    reimbursements.addReport(partnerId, reimbursement.id(), ReimbursementStep.RECALLED, "");
                }
                close(
                        reimbursement,
                        ReimbursementOutcome.WITHDRAWN,
                        "",
                        Set.of(InvoiceStatus.INBOX, InvoiceStatus.OPEN));
                log.info("Withdrew reimbursement {} of deleted member {}", reimbursement.id(), memberId);
            } catch (RefusalResponse refused) {
                log.warn(
                        "Left reimbursement {} of deleted member {} as it is: {}",
                        reimbursement.id(),
                        memberId,
                        refused.refusal());
            }
        }
    }
}
