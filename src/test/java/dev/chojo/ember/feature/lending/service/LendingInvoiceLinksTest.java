/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.feature.lending.repository.LoanInvoiceRepository;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class LendingInvoiceLinksTest {

    /** An invoice issued for a loan links to the loan's page, for a reader who manages lending only. */
    @Test
    void aLoanInvoiceLinksToItsLoanForLendingManagers() {
        var invoices = mock(LoanInvoiceRepository.class);
        when(invoices.requestsOf(List.of(80, 81))).thenReturn(Map.of(80, 9));
        var links = new LendingInvoiceLinks(invoices);
        var manager = mock(StationSession.class);
        when(manager.hasPermission(StationPermission.INVENTORY_LENDING_MANAGER)).thenReturn(true);
        var bookkeeper = mock(StationSession.class);

        assertEquals(LoanInvoiceService.FEATURE, links.feature());
        assertEquals(Map.of(80, "/station/inventory/lending/request/9"), links.links(manager, List.of(80, 81)));
        assertEquals(Map.of(), links.links(bookkeeper, List.of(80, 81)));
    }
}
