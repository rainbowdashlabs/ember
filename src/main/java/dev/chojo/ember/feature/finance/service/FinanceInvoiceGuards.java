/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.refusal.FinanceRefusal;
import dev.chojo.ember.feature.finance.entity.InvoiceView;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

/**
 * Station checks for the invoice routes: the invoice of the path belongs to the caller's station and is one
 * they read. Anything else answers as not being there.
 */
@Singleton
public class FinanceInvoiceGuards {
    private final FinanceInvoiceService invoices;

    @Inject
    public FinanceInvoiceGuards(FinanceInvoiceService invoices) {
        this.invoices = invoices;
    }

    /**
     * The invoice of the path, read by the caller.
     *
     * @param session   the caller
     * @param invoiceId the invoice
     * @return the invoice with its file
     */
    public InvoiceView requireInvoice(StationSession session, int invoiceId) {
        return invoices.requireReadable(session, invoiceId);
    }

    /**
     * The invoice of the path with its file, read by the caller. An invoice the caller gets without its file answers
     * as not being there.
     *
     * @param session   the caller
     * @param invoiceId the invoice
     * @return the invoice with its file
     */
    public InvoiceView requireInvoiceFile(StationSession session, int invoiceId) {
        var view = invoices.requireReadable(session, invoiceId);
        if (view.fileWithheld()) throw FinanceRefusal.INVOICE_NOT_HERE.raise();
        return view;
    }
}
