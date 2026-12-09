/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.route;

import dev.chojo.ember.api.RouteHarness;
import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.TestSessions;
import dev.chojo.ember.api.TestUploads;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.FinanceRefusal;
import dev.chojo.ember.feature.finance.entity.ChangeActor;
import dev.chojo.ember.feature.finance.entity.FinanceActor;
import dev.chojo.ember.feature.finance.entity.FinanceBooking;
import dev.chojo.ember.feature.finance.entity.FinanceInvoice;
import dev.chojo.ember.feature.finance.entity.FinanceInvoicePosition;
import dev.chojo.ember.feature.finance.entity.InvoiceDirection;
import dev.chojo.ember.feature.finance.entity.InvoiceStatus;
import dev.chojo.ember.feature.finance.entity.InvoiceView;
import dev.chojo.ember.feature.finance.service.FinanceAccessService;
import dev.chojo.ember.feature.finance.service.FinanceInvoiceGuards;
import dev.chojo.ember.feature.finance.service.FinanceInvoicePaymentService;
import dev.chojo.ember.feature.finance.service.FinanceInvoiceService;
import dev.chojo.ember.feature.finance.service.InvoicePaymentCodes;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static dev.chojo.ember.api.RouteHarness.PREFIX;
import static dev.chojo.ember.api.RouteHarness.header;
import static dev.chojo.ember.api.RouteHarness.refusalOf;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.ArgumentMatchers.nullable;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Invoice routes check the invoice first, take uploads with a direction and serve the file. */
class FinanceInvoiceRoutesTest {
    private static final int STATION = 15;

    private final FinanceInvoiceService invoices = mock(FinanceInvoiceService.class);
    private final FinanceInvoicePaymentService payments = mock(FinanceInvoicePaymentService.class);
    private final FinanceInvoiceGuards guards = mock(FinanceInvoiceGuards.class);
    private final InvoicePaymentCodes codes = mock(InvoicePaymentCodes.class);
    private final FinanceAccessService access = mock(FinanceAccessService.class);
    private final RouteHarness harness =
            RouteHarness.serving(new FinanceInvoiceRoutes(invoices, payments, guards, codes, access));

    /** An upload without a direction is an incoming invoice; one with an unknown direction is refused. */
    @Test
    void anUploadTakesItsDirection() {
        when(invoices.upload(any(), isNull(), isNull(), any(), isNull(), eq(InvoiceDirection.INCOMING)))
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

    /** The payment code goes through the checked invoice and takes the amount and purpose asked for. */
    @Test
    void thePaymentCodeIsDrawnForTheCheckedInvoice() {
        var view = view();
        when(guards.requireInvoice(any(StationSession.class), eq(4))).thenReturn(view);
        when(guards.requireInvoice(nullable(FinanceActor.class), eq(4))).thenReturn(view);
        when(codes.codeFor(any(), eq(view), eq(500L), eq("Rechnung"))).thenReturn(new byte[] {1});
        var session = harness.as(TestSessions.member(STATION));

        var response = harness.request(client ->
                client.get(PREFIX + "/finance/invoices/4/payment-code?amountCents=500&text=Rechnung", session));

        assertTrue(header(response, "Content-Type").startsWith("image/png"));
        verify(codes).codeFor(any(), eq(view), eq(500L), eq("Rechnung"));
    }

    /** An amount that is no number is refused before any code is drawn. */
    @Test
    void aPaymentCodeNeedsANumberAsAmount() {
        when(guards.requireInvoice(any(StationSession.class), eq(4))).thenReturn(view());
        when(guards.requireInvoice(nullable(FinanceActor.class), eq(4))).thenReturn(view());
        var session = harness.as(TestSessions.member(STATION));

        var refused = harness.request(
                client -> client.get(PREFIX + "/finance/invoices/4/payment-code?amountCents=viel", session));

        assertEquals(FinanceRefusal.PAYMENT_AMOUNT_NOT_POSITIVE, refusalOf(refused));
    }

    /**
     * The positions of an invoice are read through the invoice's own read check: a viewer of its account reads them,
     * a member who reads no account of it and a member of another station are refused as for the invoice itself. The
     * check is the real guard over a reading that only the viewer's actor gets the invoice from.
     */
    @Test
    void thePositionsAreReadLikeTheInvoice() {
        var realInvoices = mock(FinanceInvoiceService.class);
        var realAccess = mock(FinanceAccessService.class);
        var viewer = mock(FinanceActor.class);
        var stranger = mock(FinanceActor.class);
        when(realAccess.actorOf(any())).thenAnswer(call -> {
            StationSession asking = call.getArgument(0);
            return asking.stationId() == STATION && asking.hasPermission(StationPermission.FINANCE_BUDGET_READ)
                    ? viewer
                    : stranger;
        });
        var invoice = view();
        when(realInvoices.findReadable(viewer, 4)).thenReturn(Optional.of(invoice));
        when(realInvoices.findReadable(stranger, 4)).thenReturn(Optional.empty());
        var position = new FinanceInvoicePosition("Saalmiete", BigDecimal.valueOf(2), "Tag", 4000, 19);
        when(realInvoices.positions(invoice)).thenReturn(List.of(position));
        var guarded = RouteHarness.serving(new FinanceInvoiceRoutes(
                realInvoices, payments, new FinanceInvoiceGuards(realInvoices, realAccess), codes, realAccess));
        String path = PREFIX + "/finance/invoices/4/positions";

        var read = guarded.request(client ->
                client.get(path, guarded.as(TestSessions.member(STATION, StationPermission.FINANCE_BUDGET_READ))));
        var refused = guarded.request(client -> client.get(path, guarded.as(TestSessions.member(STATION))));
        var elsewhere = guarded.request(client -> client.get(path, guarded.as(TestSessions.member(STATION + 1))));

        assertEquals(200, read.code());
        assertEquals("Saalmiete", RouteHarness.json(read).get(0).get("text").asString());
        assertEquals(FinanceRefusal.INVOICE_NOT_HERE, refusalOf(refused));
        assertEquals(FinanceRefusal.INVOICE_NOT_HERE, refusalOf(elsewhere));
        verify(realInvoices).positions(invoice);
    }

    /** The file of an invoice is served with its type. */
    @Test
    void theFileIsServed() {
        var view = view();
        when(guards.requireInvoice(any(StationSession.class), eq(4))).thenReturn(view);
        when(guards.requireInvoice(nullable(FinanceActor.class), eq(4))).thenReturn(view);
        when(guards.requireInvoiceFile(any(), eq(4))).thenReturn(view);
        when(payments.file(view, false)).thenReturn(Optional.of(new byte[] {1, 2}));
        var session = harness.as(TestSessions.member(STATION));

        var response = harness.request(client -> client.get(PREFIX + "/finance/invoices/4/file", session));

        assertTrue(header(response, "Content-Type").startsWith("application/pdf"));
    }

    /** Paying takes the day and purpose from the body; undoing answers no content; the original is served on request. */
    @Test
    void paymentsGoToTheService() {
        var view = view();
        when(guards.requireInvoice(any(StationSession.class), eq(4))).thenReturn(view);
        when(guards.requireInvoice(nullable(FinanceActor.class), eq(4))).thenReturn(view);
        when(guards.requireInvoiceFile(any(), eq(4))).thenReturn(view);
        when(payments.file(view, true)).thenReturn(Optional.of(new byte[] {3}));
        when(payments.pay(any(), eq(view), eq(LocalDate.of(2026, 3, 1)), isNull(), eq("R-1")))
                .thenReturn(new FinanceBooking(
                        1,
                        STATION,
                        2,
                        null,
                        2026,
                        1,
                        LocalDate.of(2026, 3, 1),
                        -100,
                        3,
                        null,
                        null,
                        "",
                        "R-1",
                        null,
                        null,
                        Instant.EPOCH,
                        Instant.EPOCH));
        var session = harness.as(TestSessions.member(STATION));

        var paid = harness.request(client -> client.post(
                PREFIX + "/finance/invoices/4/payment",
                RouteHarness.body("{\"paidOn\":\"2026-03-01\",\"purpose\":\"R-1\"}"),
                session));
        var undone = harness.request(client -> client.delete(PREFIX + "/finance/invoices/4/payments/9", null, session));
        var original =
                harness.request(client -> client.get(PREFIX + "/finance/invoices/4/file?original=true", session));

        assertEquals(201, paid.code());
        assertEquals(204, undone.code());
        assertEquals(200, original.code());
        verify(payments).pay(any(), eq(view), eq(LocalDate.of(2026, 3, 1)), isNull(), eq("R-1"));
        verify(payments).undo(any(), eq(view), eq(9));
        verify(payments).file(view, true);
    }

    /** One actor is built for a write and reaches both the guard and the service. */
    @Test
    void oneActorReachesTheGuardAndTheService() {
        var actor = new FinanceActor(
                STATION, 1, false, List.of(), List.of(), Set.of(), false, false, new ChangeActor.Member(1, "Member"));
        var view = view();
        when(access.actorOf(any())).thenReturn(actor);
        when(guards.requireInvoice(same(actor), eq(4))).thenReturn(view);
        when(invoices.approve(same(actor), eq(view))).thenReturn(view);
        var session = harness.as(TestSessions.member(STATION));

        var approved = harness.request(client -> client.post(PREFIX + "/finance/invoices/4/approve", null, session));

        assertEquals(200, approved.code());
        verify(access).actorOf(any());
        verify(invoices).approve(same(actor), eq(view));
    }

    /** An invoice out of reach is not removed. */
    @Test
    void anInvoiceOutOfReachIsNotRemoved() {
        when(guards.requireInvoice(any(StationSession.class), eq(9)))
                .thenThrow(FinanceRefusal.INVOICE_NOT_HERE.raise());
        when(guards.requireInvoice(nullable(FinanceActor.class), eq(9)))
                .thenThrow(FinanceRefusal.INVOICE_NOT_HERE.raise());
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
                null,
                false,
                null,
                Instant.EPOCH,
                Instant.EPOCH,
                1,
                0,
                false);
        return new InvoiceView(
                invoice, "Rechnung", "rechnung.pdf", "application/pdf", 2, null, null, null, false, false, List.of());
    }
}
