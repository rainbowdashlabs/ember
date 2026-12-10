/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.route;

import dev.chojo.ember.api.RouteHarness;
import dev.chojo.ember.api.TestSessions;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.feature.lending.service.LoanChargeService;
import dev.chojo.ember.feature.lending.service.LoanChargeService.ChargesView;
import org.junit.jupiter.api.Test;

import java.util.List;

import static dev.chojo.ember.api.RouteHarness.PREFIX;
import static dev.chojo.ember.api.RouteHarness.body;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class LoanChargeRoutesTest {

    /** The charges and billing address of a loan are the lending manager's, asked for the manager's own station. */
    @Test
    void theChargesAreTheLendingManagers() {
        var service = mock(LoanChargeService.class);
        var empty = new ChargesView(List.of(), List.of(), 0, 0, 0, null, false, true, true, null);
        when(service.view(anyInt(), anyInt())).thenReturn(empty);
        when(service.replace(anyInt(), anyInt(), anyList())).thenReturn(empty);
        when(service.setBillingAddress(anyInt(), anyInt(), any())).thenReturn(empty);
        var harness = RouteHarness.serving(new LoanChargeRoutes(service));
        var manager = TestSessions.member(3, StationPermission.INVENTORY_LENDING_MANAGER);

        var forbidden = harness.request(client -> client.get(
                PREFIX + "/lending/requests/9/charges",
                harness.as(TestSessions.member(3, StationPermission.INVENTORY_LENDING_REQUEST))));
        assertEquals(403, forbidden.code());
        verifyNoInteractions(service);

        harness.request(client -> client.get(PREFIX + "/lending/requests/9/charges", harness.as(manager)));
        verify(service).view(3, 9);
        harness.request(client -> client.put(
                PREFIX + "/lending/requests/9/charges",
                body(
                        "{\"charges\": [{\"text\": \"Reinigung\", \"quantity\": 1, \"unitPriceCents\": 2000, \"vatRate\": 0}]}"),
                harness.as(manager)));
        verify(service)
                .replace(
                        eq(3),
                        eq(9),
                        argThat(list ->
                                list.size() == 1 && list.getFirst().text().equals("Reinigung")));
        harness.request(client -> client.put(
                PREFIX + "/lending/requests/9/billing-address", body("{\"address\": \"Weg 1\"}"), harness.as(manager)));
        verify(service).setBillingAddress(3, 9, "Weg 1");
    }
}
