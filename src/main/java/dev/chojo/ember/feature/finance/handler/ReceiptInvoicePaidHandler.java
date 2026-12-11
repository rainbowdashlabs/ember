/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.handler;

import dev.chojo.ember.event.DomainEventHandler;
import dev.chojo.ember.event.events.FinanceInvoicePaid;
import dev.chojo.ember.feature.finance.repository.FinanceReimbursementRepository;
import dev.chojo.ember.feature.finance.service.FormerClaimantMail;
import dev.chojo.ember.feature.mail.entity.ReimbursementMailStep;
import dev.chojo.ember.feature.notifications.entity.NotificationType;
import dev.chojo.ember.feature.notifications.service.Notifier;
import jakarta.inject.Inject;
import jakarta.inject.Provider;
import jakarta.inject.Singleton;

/**
 * Notifies a member their reimbursement was paid when its receipt invoice was paid. Whether that happened on the
 * reimbursement page or on the invoice's own page does not matter; any other invoice is passed over. A member who left
 * while it ran gets a plain mail instead.
 */
@Singleton
public class ReceiptInvoicePaidHandler implements DomainEventHandler<FinanceInvoicePaid> {
    private final Notifier notifier;
    private final FinanceReimbursementRepository reimbursements;
    private final Provider<FormerClaimantMail> formerMail;

    @Inject
    public ReceiptInvoicePaidHandler(
            Notifier notifier, FinanceReimbursementRepository reimbursements, Provider<FormerClaimantMail> formerMail) {
        this.notifier = notifier;
        this.reimbursements = reimbursements;
        this.formerMail = formerMail;
    }

    @Override
    public Class<FinanceInvoicePaid> eventType() {
        return FinanceInvoicePaid.class;
    }

    @Override
    public void handle(FinanceInvoicePaid event) {
        reimbursements.findByInvoice(event.invoiceId()).ifPresent(reimbursement -> {
            Integer memberId = reimbursement.memberId();
            if (memberId == null) return;
            ReimbursementProgressNotice.send(
                    notifier, memberId, NotificationType.FINANCE_REIMBURSEMENT_PAID, reimbursement.description());
            formerMail
                    .get()
                    .send(
                            reimbursement.stationId(),
                            reimbursement.id(),
                            memberId,
                            ReimbursementMailStep.PAID,
                            reimbursement.description(),
                            "");
        });
    }
}
