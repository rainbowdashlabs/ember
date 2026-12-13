/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.route;

import dev.chojo.ember.api.RouteHarness;
import dev.chojo.ember.api.TestSessions;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.feature.federation.entity.LendingRequest;
import dev.chojo.ember.feature.lending.service.LoanInvoiceService;
import dev.chojo.ember.feature.lending.service.LoanInvoiceService.LoanInvoiceView;
import dev.chojo.ember.feature.station.entity.StationModule;
import org.junit.jupiter.api.Test;

import java.util.List;

import static dev.chojo.ember.api.RouteHarness.PREFIX;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class LoanInvoiceRoutesTest {

    /** The invoice of a loan is the lending manager's, and only while the finances are on. */
    @Test
    void theInvoiceIsTheLendingManagersWhileFinancesAreOn() {
        var service = mock(LoanInvoiceService.class);
        var empty = new LoanInvoiceView(null, List.of(), List.of(), false, false);
        var loan = mock(LendingRequest.class);
        when(service.requireOwnedLoan(3, 9)).thenReturn(loan);
        when(service.view(any(), any())).thenReturn(empty);
        when(service.issue(any(), any())).thenReturn(empty);
        when(service.send(any(), any())).thenReturn(empty);
        var harness = RouteHarness.serving(new LoanInvoiceRoutes(service));
        var manager = TestSessions.member(3, StationPermission.INVENTORY_LENDING_MANAGER);

        var forbidden = harness.request(client -> client.post(
                PREFIX + "/lending/requests/9/invoice",
                null,
                harness.as(TestSessions.member(3, StationPermission.INVENTORY_LENDING_REQUEST))));
        assertEquals(403, forbidden.code());
        var forbiddenFile = harness.request(client -> client.get(
                PREFIX + "/lending/requests/9/invoice/file",
                harness.as(TestSessions.member(3, StationPermission.INVENTORY_LENDING_REQUEST))));
        assertEquals(403, forbiddenFile.code());
        verifyNoInteractions(service);

        harness.request(client -> client.get(PREFIX + "/lending/requests/9/invoice", harness.as(manager)));
        verify(service).view(any(), eq(loan));
        harness.request(client -> client.post(PREFIX + "/lending/requests/9/invoice", null, harness.as(manager)));
        verify(service).issue(any(), eq(loan));
        harness.request(client -> client.post(PREFIX + "/lending/requests/9/invoice/sent", null, harness.as(manager)));
        verify(service).send(any(), eq(loan));
        when(service.fileForLender(3, loan, "RE-2030-0001"))
                .thenReturn(new LoanInvoiceService.InvoiceFile("Rechnung.pdf", new byte[] {37, 80}));
        var file = harness.request(client ->
                client.get(PREFIX + "/lending/requests/9/invoice/file?reference=RE-2030-0001", harness.as(manager)));
        assertEquals(200, file.code());
        assertTrue(String.valueOf(file.headers().get("Content-Type")).contains("application/pdf"));

        var withoutFinances = RouteHarness.serving(new LoanInvoiceRoutes(mock(LoanInvoiceService.class)))
                .withModulesOff(StationModule.FINANCE);
        assertEquals(
                404,
                withoutFinances
                        .request(client ->
                                client.get(PREFIX + "/lending/requests/9/invoice", withoutFinances.as(manager)))
                        .code());
    }
}
