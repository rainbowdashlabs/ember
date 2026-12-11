/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.handler;

import dev.chojo.ember.event.DomainEventHandler;
import dev.chojo.ember.event.events.FinanceInvoicePaymentUndone;
import dev.chojo.ember.feature.finance.service.ForwardedReimbursements;
import jakarta.inject.Inject;
import jakarta.inject.Provider;
import jakarta.inject.Singleton;

/**
 * Reports a reimbursement a partner station forwarded here as waiting for payment again once a payment of its receipt
 * is taken back, however it was taken back. Any other invoice is passed over.
 */
@Singleton
public class ForwardedReceiptUnpaidHandler implements DomainEventHandler<FinanceInvoicePaymentUndone> {
    private final Provider<ForwardedReimbursements> forwarded;

    @Inject
    public ForwardedReceiptUnpaidHandler(Provider<ForwardedReimbursements> forwarded) {
        this.forwarded = forwarded;
    }

    @Override
    public Class<FinanceInvoicePaymentUndone> eventType() {
        return FinanceInvoicePaymentUndone.class;
    }

    @Override
    public void handle(FinanceInvoicePaymentUndone event) {
        forwarded.get().receiptUnpaid(event.invoiceId());
    }
}
