/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.feature.finance.service.InvoiceFeatureLinks;
import dev.chojo.ember.feature.lending.repository.LoanInvoiceRepository;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

import java.util.Collection;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Links the invoices issued for loans in the finances' list of outgoing invoices to the loan's page, for a reader who
 * manages lending and so can open it.
 */
@Singleton
public class LendingInvoiceLinks implements InvoiceFeatureLinks {
    private final LoanInvoiceRepository invoices;

    @Inject
    public LendingInvoiceLinks(LoanInvoiceRepository invoices) {
        this.invoices = invoices;
    }

    @Override
    public String feature() {
        return LoanInvoiceService.FEATURE;
    }

    @Override
    public Map<Integer, String> links(StationSession session, Collection<Integer> invoiceIds) {
        if (!session.hasPermission(StationPermission.INVENTORY_LENDING_MANAGER)) return Map.of();
        return invoices.requestsOf(invoiceIds).entrySet().stream()
                .collect(Collectors.toMap(
                        Map.Entry::getKey, entry -> "/station/inventory/lending/request/" + entry.getValue()));
    }
}
