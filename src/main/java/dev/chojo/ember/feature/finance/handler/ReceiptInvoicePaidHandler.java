/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.handler;

import dev.chojo.ember.event.DomainEventHandler;
import dev.chojo.ember.event.events.FinanceInvoicePaid;
import dev.chojo.ember.feature.finance.repository.FinanceReimbursementRepository;
import dev.chojo.ember.feature.notifications.entity.Delivery;
import dev.chojo.ember.feature.notifications.entity.NotificationData;
import dev.chojo.ember.feature.notifications.entity.NotificationLinks;
import dev.chojo.ember.feature.notifications.entity.NotificationParams;
import dev.chojo.ember.feature.notifications.entity.NotificationType;
import dev.chojo.ember.feature.notifications.entity.StationAudience;
import dev.chojo.ember.feature.notifications.service.Notifier;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

/**
 * Notifies a member their reimbursement was paid when its receipt invoice was paid. Whether that happened on the
 * reimbursement page or on the invoice's own page does not matter; any other invoice is passed over.
 */
@Singleton
public class ReceiptInvoicePaidHandler implements DomainEventHandler<FinanceInvoicePaid> {
    private final Notifier notifier;
    private final FinanceReimbursementRepository reimbursements;

    @Inject
    public ReceiptInvoicePaidHandler(Notifier notifier, FinanceReimbursementRepository reimbursements) {
        this.notifier = notifier;
        this.reimbursements = reimbursements;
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
            notifier.notify(
                    StationAudience.member(memberId),
                    NotificationType.FINANCE_REIMBURSEMENT_PAID,
                    NotificationData.of(
                            new NotificationParams.ReimbursementProgress(reimbursement.description()),
                            NotificationLinks.ownFinances()),
                    Delivery.EVERY_TIME);
        });
    }
}
