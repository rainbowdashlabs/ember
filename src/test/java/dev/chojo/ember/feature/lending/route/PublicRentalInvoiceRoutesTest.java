/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.route;

import dev.chojo.ember.api.RouteHarness;
import dev.chojo.ember.feature.federation.entity.LendingRequest;
import dev.chojo.ember.feature.finance.entity.ClaimState;
import dev.chojo.ember.feature.lending.service.GuestRentalService;
import dev.chojo.ember.feature.lending.service.LoanInvoiceService;
import dev.chojo.ember.feature.lending.service.LoanInvoiceService.BorrowerInvoice;
import dev.chojo.ember.feature.lending.service.PublicRentalRateLimiter;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static dev.chojo.ember.api.RouteHarness.PREFIX;
import static dev.chojo.ember.api.RouteHarness.json;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class PublicRentalInvoiceRoutesTest {

    /**
     * The guest reads the invoice of their loan by the link: nothing while none is issued, then its number and what is
     * open, its payment code as a picture, and nothing more often than the link allows.
     */
    @Test
    void theGuestReadsTheInvoiceByTheLink() {
        var guests = mock(GuestRentalService.class);
        var loan = mock(LendingRequest.class);
        when(guests.loanOf("tok")).thenReturn(loan);
        var invoices = mock(LoanInvoiceService.class);
        when(invoices.forBorrower(loan))
                .thenReturn(Optional.empty())
                .thenReturn(Optional.of(new BorrowerInvoice("RE-2030-0001", 5000, 2000, ClaimState.OPEN, true)));
        when(invoices.paymentCodeForBorrower(loan)).thenReturn(new byte[] {1, 2, 3});
        var limiter = mock(PublicRentalRateLimiter.class);
        when(limiter.tryManage(anyString()))
                .thenReturn(Optional.empty(), Optional.empty(), Optional.empty(), Optional.of(30L));
        var harness = RouteHarness.serving(new PublicRentalInvoiceRoutes(limiter, guests, invoices));

        harness.run((server, client) -> {
            assertEquals(204, client.get(PREFIX + "/public/rental/tok/invoice").code());
            var issued = client.get(PREFIX + "/public/rental/tok/invoice");
            assertEquals("RE-2030-0001", json(issued).path("reference").asText());
            assertEquals(2000, json(issued).path("openCents").asLong());
            var code = client.get(PREFIX + "/public/rental/tok/invoice/payment-code");
            assertTrue(String.valueOf(code.headers().get("Content-Type")).contains("image/png"));
            assertEquals(429, client.get(PREFIX + "/public/rental/tok/invoice").code());
        });
    }
}
