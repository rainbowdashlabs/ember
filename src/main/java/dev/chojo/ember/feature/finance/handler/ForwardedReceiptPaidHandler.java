/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.handler;

import dev.chojo.ember.event.DomainEventHandler;
import dev.chojo.ember.event.events.FinanceInvoicePaid;
import dev.chojo.ember.feature.finance.service.ForwardedReimbursements;
import jakarta.inject.Inject;
import jakarta.inject.Provider;
import jakarta.inject.Singleton;

/**
 * Reports a reimbursement a partner station forwarded here as paid once its receipt is paid in full, however it was
 * paid: on the reimbursement, on the invoice or from a bank statement. Any other invoice is passed over.
 */
@Singleton
public class ForwardedReceiptPaidHandler implements DomainEventHandler<FinanceInvoicePaid> {
    private final Provider<ForwardedReimbursements> forwarded;

    @Inject
    public ForwardedReceiptPaidHandler(Provider<ForwardedReimbursements> forwarded) {
        this.forwarded = forwarded;
    }

    @Override
    public Class<FinanceInvoicePaid> eventType() {
        return FinanceInvoicePaid.class;
    }

    @Override
    public void handle(FinanceInvoicePaid event) {
        forwarded.get().receiptPaid(event.invoiceId());
    }
}
