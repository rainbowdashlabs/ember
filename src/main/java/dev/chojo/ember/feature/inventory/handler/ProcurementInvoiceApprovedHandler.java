/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.inventory.handler;

import dev.chojo.ember.event.DomainEventHandler;
import dev.chojo.ember.event.events.FinanceInvoiceApproved;
import dev.chojo.ember.feature.finance.entity.InvoiceDirection;
import dev.chojo.ember.feature.finance.repository.FinanceInvoiceRepository;
import dev.chojo.ember.feature.inventory.service.ProcurementPrices;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

/**
 * Gives the procurements naming an invoice their share of its amount once it leaves the inbox. An invoice handed in
 * from a procurement arrives without an amount, so its procurements wait for this to get a price. Prices set by hand
 * stay as they are. Only an incoming invoice of the event's station is shared out.
 */
@Singleton
public class ProcurementInvoiceApprovedHandler implements DomainEventHandler<FinanceInvoiceApproved> {
    private final FinanceInvoiceRepository invoices;
    private final ProcurementPrices prices;

    @Inject
    public ProcurementInvoiceApprovedHandler(FinanceInvoiceRepository invoices, ProcurementPrices prices) {
        this.invoices = invoices;
        this.prices = prices;
    }

    @Override
    public Class<FinanceInvoiceApproved> eventType() {
        return FinanceInvoiceApproved.class;
    }

    @Override
    public void handle(FinanceInvoiceApproved event) {
        invoices.findById(event.invoiceId())
                .filter(invoice -> invoice.stationId() == event.stationId())
                .filter(invoice -> invoice.direction() == InvoiceDirection.INCOMING)
                .ifPresent(invoice -> prices.shareOut(invoice.id()));
    }
}
