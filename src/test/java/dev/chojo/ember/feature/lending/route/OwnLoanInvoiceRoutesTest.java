/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.route;

import dev.chojo.ember.api.RouteHarness;
import dev.chojo.ember.api.TestSessions;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.FederationRefusal;
import dev.chojo.ember.feature.federation.entity.LendingRequest;
import dev.chojo.ember.feature.finance.entity.ClaimState;
import dev.chojo.ember.feature.lending.service.LoanInvoiceService;
import dev.chojo.ember.feature.lending.service.LoanInvoiceService.BorrowerInvoice;
import dev.chojo.ember.feature.lending.service.MemberLoanService;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static dev.chojo.ember.api.RouteHarness.PREFIX;
import static dev.chojo.ember.api.RouteHarness.json;
import static dev.chojo.ember.api.RouteHarness.refusalOf;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * A member reads the invoice of their own loan, its PDF and a payment code for what is open; another member's loan
 * reads as though there were none, and nothing of its invoice is touched.
 */
class OwnLoanInvoiceRoutesTest {
    private static final int STATION = 3;
    private static final int MEMBER = TestSessions.MEMBER_ID;

    @Test
    void aMemberReadsTheInvoiceOfTheirOwnLoanOnly() {
        var loans = mock(MemberLoanService.class);
        var invoices = mock(LoanInvoiceService.class);
        var own = mock(LendingRequest.class);
        var unbilled = mock(LendingRequest.class);
        when(loans.ownLoan(STATION, MEMBER, 7)).thenReturn(own);
        when(loans.ownLoan(STATION, MEMBER, 9)).thenReturn(unbilled);
        when(loans.ownLoan(STATION, MEMBER, 8))
                .thenThrow(FederationRefusal.LENDING_REQUEST_NOT_HERE_OR_NOT_YOURS.raise());
        when(invoices.forBorrower(own))
                .thenReturn(Optional.of(new BorrowerInvoice("RE-2030-0001", 4000, 1500, ClaimState.OPEN, true)));
        when(invoices.forBorrower(unbilled)).thenReturn(Optional.empty());
        when(invoices.fileForBorrower(own)).thenReturn(new byte[] {'%', 'P', 'D', 'F'});
        when(invoices.fileNameForBorrower(own)).thenReturn("RE-2030-0001.pdf");
        when(invoices.paymentCodeForBorrower(own)).thenReturn(new byte[] {1, 2, 3});
        var harness = RouteHarness.serving(new OwnLoanInvoiceRoutes(loans, invoices));
        var member = harness.as(TestSessions.member(STATION, StationPermission.INVENTORY_LENDING_MEMBER));

        harness.run((server, client) -> {
            var invoice = client.get(PREFIX + "/lending/own/loans/7/invoice", member);
            assertEquals(200, invoice.code());
            assertEquals("RE-2030-0001", json(invoice).path("reference").asString());
            assertEquals(
                    1500,
                    json(client.get(PREFIX + "/lending/own/loans/7/invoice", member))
                            .path("openCents")
                            .asInt());
            assertEquals(
                    204,
                    client.get(PREFIX + "/lending/own/loans/9/invoice", member).code());
            var file = client.get(PREFIX + "/lending/own/loans/7/invoice/file", member);
            assertEquals(200, file.code());
            var code = client.get(PREFIX + "/lending/own/loans/7/invoice/payment-code", member);
            assertEquals(200, code.code());
            assertTrue(String.valueOf(code.headers().get("Content-Type")).contains("image/png"));

            for (String path : new String[] {"", "/file", "/payment-code"}) {
                var foreign = client.get(PREFIX + "/lending/own/loans/8/invoice" + path, member);
                assertEquals(404, foreign.code(), path);
                assertEquals(FederationRefusal.LENDING_REQUEST_NOT_HERE_OR_NOT_YOURS, refusalOf(foreign));
            }
        });
        verify(invoices, never()).paymentCodeForBorrower(unbilled);
    }

    /** Without the member's lending rights nothing of an invoice is read. */
    @Test
    void othersReadNothing() {
        var loans = mock(MemberLoanService.class);
        var invoices = mock(LoanInvoiceService.class);
        var harness = RouteHarness.serving(new OwnLoanInvoiceRoutes(loans, invoices));
        var other = harness.as(TestSessions.member(STATION, StationPermission.LOGIN));

        assertEquals(
                403,
                harness.request(client -> client.get(PREFIX + "/lending/own/loans/7/invoice", other))
                        .code());
        verify(loans, never()).ownLoan(anyInt(), anyInt(), anyInt());
    }
}
