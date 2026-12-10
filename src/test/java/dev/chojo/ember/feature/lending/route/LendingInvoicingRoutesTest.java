/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.route;

import dev.chojo.ember.api.RouteHarness;
import dev.chojo.ember.api.TestSessions;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.feature.lending.service.LendingInvoicingService;
import dev.chojo.ember.feature.lending.service.LendingInvoicingService.InvoicingChange;
import dev.chojo.ember.feature.lending.service.LendingInvoicingService.InvoicingView;
import dev.chojo.ember.feature.station.entity.StationModule;
import org.junit.jupiter.api.Test;

import java.util.List;

import static dev.chojo.ember.api.RouteHarness.PREFIX;
import static dev.chojo.ember.api.RouteHarness.body;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class LendingInvoicingRoutesTest {

    /**
     * Where the invoices of loans are booked is the lending manager's to see and set, and only while the station keeps
     * its finances in the product.
     */
    @Test
    void theInvoicingIsTheLendingManagersWhileFinancesAreOn() {
        var service = mock(LendingInvoicingService.class);
        var empty = new InvoicingView(null, List.of(), List.of());
        when(service.view(any())).thenReturn(empty);
        when(service.set(any(), any())).thenReturn(empty);
        when(service.clear(any())).thenReturn(empty);
        var harness = RouteHarness.serving(new LendingInvoicingRoutes(service));
        var manager = TestSessions.member(3, StationPermission.INVENTORY_LENDING_MANAGER);

        var forbidden = harness.request(client -> client.get(
                PREFIX + "/lending/invoicing",
                harness.as(TestSessions.member(3, StationPermission.INVENTORY_LENDING_REQUEST))));
        assertEquals(403, forbidden.code());
        verifyNoInteractions(service);

        assertEquals(
                200,
                harness.request(client -> client.get(PREFIX + "/lending/invoicing", harness.as(manager)))
                        .code());
        harness.request(client -> client.put(
                PREFIX + "/lending/invoicing",
                body("{\"accountId\": 4, \"fundId\": null, \"categoryId\": 9}"),
                harness.as(manager)));
        verify(service).set(any(), argThat(change -> change.equals(new InvoicingChange(4, null, 9))));
        harness.request(client -> client.delete(PREFIX + "/lending/invoicing", null, harness.as(manager)));
        verify(service).clear(any());

        var withoutFinances = RouteHarness.serving(new LendingInvoicingRoutes(mock(LendingInvoicingService.class)))
                .withModulesOff(StationModule.FINANCE);
        var off = withoutFinances.request(
                client -> client.get(PREFIX + "/lending/invoicing", withoutFinances.as(manager)));
        assertEquals(404, off.code());
    }
}
