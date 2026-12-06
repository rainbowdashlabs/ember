/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.refusal.FinanceRefusal;
import dev.chojo.ember.feature.finance.entity.FinanceActor;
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
    private final FinanceAccessService access;

    @Inject
    public FinanceInvoiceGuards(FinanceInvoiceService invoices, FinanceAccessService access) {
        this.invoices = invoices;
        this.access = access;
    }

    /**
     * The invoice of the path, read by the caller.
     *
     * @param session   the caller
     * @param invoiceId the invoice
     * @return the invoice with its file
     */
    public InvoiceView requireInvoice(StationSession session, int invoiceId) {
        return requireInvoice(access.actorOf(session), invoiceId);
    }

    /**
     * The invoice of the path, read by whoever acts, for a route that hands the same actor on to the service.
     *
     * @param actor     who acts
     * @param invoiceId the invoice
     * @return the invoice with its file
     */
    public InvoiceView requireInvoice(FinanceActor actor, int invoiceId) {
        return invoices.findReadable(actor, invoiceId).orElseThrow(FinanceRefusal.INVOICE_NOT_HERE::raise);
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
        var view = requireInvoice(session, invoiceId);
        if (view.fileWithheld()) throw FinanceRefusal.INVOICE_NOT_HERE.raise();
        return view;
    }
}
