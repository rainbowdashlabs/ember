/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.route;

import dev.chojo.ember.api.RouteHarness;
import dev.chojo.ember.api.TestSessions;
import dev.chojo.ember.api.TestUploads;
import dev.chojo.ember.api.refusal.FinanceRefusal;
import dev.chojo.ember.feature.finance.entity.FinanceInvoice;
import dev.chojo.ember.feature.finance.entity.InvoiceDirection;
import dev.chojo.ember.feature.finance.entity.InvoiceStatus;
import dev.chojo.ember.feature.finance.entity.InvoiceView;
import dev.chojo.ember.feature.finance.service.FinanceInvoiceGuards;
import dev.chojo.ember.feature.finance.service.FinanceInvoiceService;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Map;
import java.util.Optional;

import static dev.chojo.ember.api.RouteHarness.PREFIX;
import static dev.chojo.ember.api.RouteHarness.header;
import static dev.chojo.ember.api.RouteHarness.refusalOf;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Invoice routes check the invoice first, take uploads with a direction and serve the file. */
class FinanceInvoiceRoutesTest {
    private static final int STATION = 15;

    private final FinanceInvoiceService invoices = mock(FinanceInvoiceService.class);
    private final FinanceInvoiceGuards guards = mock(FinanceInvoiceGuards.class);
    private final RouteHarness harness = RouteHarness.serving(new FinanceInvoiceRoutes(invoices, guards));

    /** An upload without a direction is an incoming invoice; one with an unknown direction is refused. */
    @Test
    void anUploadTakesItsDirection() {
        when(invoices.upload(any(), any(), isNull(), eq(InvoiceDirection.INCOMING)))
                .thenReturn(view());
        var session = harness.as(TestSessions.member(STATION));

        var created = harness.request(client -> client.request(
                PREFIX + "/finance/invoices", session.andThen(TestUploads.multipart("rechnung.pdf", new byte[] {1}))));
        var refused = harness.request(client -> client.request(
                PREFIX + "/finance/invoices",
                session.andThen(
                        TestUploads.multipart("rechnung.pdf", new byte[] {1}, Map.of("direction", "SIDEWAYS")))));

        assertEquals(201, created.code());
        assertEquals(FinanceRefusal.INVOICE_DIRECTION_INVALID, refusalOf(refused));
    }

    /** The file of an invoice is served with its type. */
    @Test
    void theFileIsServed() {
        var view = view();
        when(guards.requireInvoice(any(), eq(4))).thenReturn(view);
        when(invoices.file(view)).thenReturn(Optional.of(new byte[] {1, 2}));
        var session = harness.as(TestSessions.member(STATION));

        var response = harness.request(client -> client.get(PREFIX + "/finance/invoices/4/file", session));

        assertTrue(header(response, "Content-Type").startsWith("application/pdf"));
    }

    /** An invoice out of reach is not removed. */
    @Test
    void anInvoiceOutOfReachIsNotRemoved() {
        when(guards.requireInvoice(any(), eq(9))).thenThrow(FinanceRefusal.INVOICE_NOT_HERE.raise());
        var session = harness.as(TestSessions.member(STATION));

        var refused = harness.request(client -> client.delete(PREFIX + "/finance/invoices/9", null, session));

        assertEquals(FinanceRefusal.INVOICE_NOT_HERE, refusalOf(refused));
        verify(invoices, never()).delete(any(), any());
    }

    private static InvoiceView view() {
        var invoice = new FinanceInvoice(
                4,
                STATION,
                7,
                InvoiceDirection.INCOMING,
                InvoiceStatus.INBOX,
                null,
                null,
                null,
                null,
                "",
                "",
                null,
                null,
                null,
                null,
                null,
                "",
                null,
                Instant.EPOCH,
                Instant.EPOCH);
        return new InvoiceView(invoice, "Rechnung", "rechnung.pdf", "application/pdf", 2);
    }
}
