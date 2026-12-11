/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.inventory.handler;

import dev.chojo.ember.event.DomainEventHandler;
import dev.chojo.ember.event.events.FinanceInvoiceAmountChanged;
import dev.chojo.ember.feature.finance.entity.InvoiceDirection;
import dev.chojo.ember.feature.finance.repository.FinanceInvoiceRepository;
import dev.chojo.ember.feature.inventory.service.ProcurementPrices;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

/**
 * Shares the amount of an invoice out again among the procurements naming it once a bookkeeper changed that amount
 * after the invoice left the inbox. Prices set by hand stay as they are. Only an incoming invoice of the event's
 * station is shared out.
 */
@Singleton
public class ProcurementInvoiceAmountChangedHandler implements DomainEventHandler<FinanceInvoiceAmountChanged> {
    private final FinanceInvoiceRepository invoices;
    private final ProcurementPrices prices;

    @Inject
    public ProcurementInvoiceAmountChangedHandler(FinanceInvoiceRepository invoices, ProcurementPrices prices) {
        this.invoices = invoices;
        this.prices = prices;
    }

    @Override
    public Class<FinanceInvoiceAmountChanged> eventType() {
        return FinanceInvoiceAmountChanged.class;
    }

    @Override
    public void handle(FinanceInvoiceAmountChanged event) {
        invoices.findById(event.invoiceId())
                .filter(invoice -> invoice.stationId() == event.stationId())
                .filter(invoice -> invoice.direction() == InvoiceDirection.INCOMING)
                .ifPresent(invoice -> prices.shareOut(invoice.id()));
    }
}
