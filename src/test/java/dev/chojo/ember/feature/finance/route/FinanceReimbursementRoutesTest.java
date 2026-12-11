/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.route;

import dev.chojo.ember.api.RouteHarness;
import dev.chojo.ember.api.TestSessions;
import dev.chojo.ember.api.TestUploads;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.EventRefusal;
import dev.chojo.ember.api.refusal.FinanceRefusal;
import dev.chojo.ember.feature.finance.entity.FinanceReimbursement;
import dev.chojo.ember.feature.finance.entity.InvoiceView;
import dev.chojo.ember.feature.finance.entity.PartnerReimbursementTarget;
import dev.chojo.ember.feature.finance.entity.ReimbursementEvent;
import dev.chojo.ember.feature.finance.entity.ReimbursementStatus;
import dev.chojo.ember.feature.finance.entity.ReimbursementTarget;
import dev.chojo.ember.feature.finance.entity.ReimbursementTargets;
import dev.chojo.ember.feature.finance.service.FinanceEventBudgetService;
import dev.chojo.ember.feature.finance.service.FinanceReimbursementGuards;
import dev.chojo.ember.feature.finance.service.FinanceReimbursementService;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static dev.chojo.ember.api.RouteHarness.PREFIX;
import static dev.chojo.ember.api.RouteHarness.refusalOf;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Reimbursement routes: filing with a receipt and only with the permission, the member's own list before an id,
 * and checking the reimbursement first.
 */
class FinanceReimbursementRoutesTest {
    private static final int STATION = 17;

    private final FinanceReimbursementService reimbursements = mock(FinanceReimbursementService.class);
    private final FinanceReimbursementGuards guards = mock(FinanceReimbursementGuards.class);
    private final FinanceEventBudgetService eventBudgets = mock(FinanceEventBudgetService.class);
    private final RouteHarness harness =
            RouteHarness.serving(new FinanceReimbursementRoutes(reimbursements, guards, eventBudgets));

    /**
     * A reimbursement names its appointment by id, found among the appointments the member sees; an id that is no
     * number is refused before anything is filed.
     */
    @Test
    void aReimbursementNamesItsAppointment() {
        when(eventBudgets.eventsForReimbursement(any(), eq("lager")))
                .thenReturn(List.of(new ReimbursementEvent(8, "Zeltlager", Instant.EPOCH)));
        when(reimbursements.submit(any(), any(), eq("Zelt"), eq(1000L), eq(8))).thenReturn(reimbursement());
        var session = harness.as(TestSessions.member(STATION, StationPermission.FINANCE_REIMBURSE));

        var found = harness.request(client -> client.get(PREFIX + "/finance/reimbursements/events?q=lager", session));
        var filed = harness.request(client -> client.request(
                PREFIX + "/finance/reimbursements",
                session.andThen(TestUploads.multipart(
                        "beleg.pdf",
                        new byte[] {1},
                        Map.of("description", "Zelt", "amountCents", "1000", "eventId", "8")))));
        var garbled = harness.request(client -> client.request(
                PREFIX + "/finance/reimbursements",
                session.andThen(TestUploads.multipart(
                        "beleg.pdf",
                        new byte[] {1},
                        Map.of("description", "Zelt", "amountCents", "1000", "eventId", "acht")))));

        assertEquals(200, found.code());
        assertEquals(8, RouteHarness.json(found).get(0).get("id").asInt());
        assertEquals(201, filed.code());
        assertEquals(EventRefusal.EVENT_NOT_HERE, refusalOf(garbled));
    }

    /** A reimbursement is filed with its receipt and its amount in cents. */
    @Test
    void aReimbursementIsFiledWithItsReceipt() {
        when(reimbursements.submit(any(), any(), eq("Stiefel"), eq(4590L), any()))
                .thenReturn(reimbursement());
        var session = harness.as(TestSessions.member(STATION, StationPermission.FINANCE_REIMBURSE));

        var created = harness.request(client -> client.request(
                PREFIX + "/finance/reimbursements",
                session.andThen(TestUploads.multipart(
                        "beleg.pdf", new byte[] {1}, Map.of("description", "Stiefel", "amountCents", "4590")))));
        var refused = harness.request(client -> client.request(
                PREFIX + "/finance/reimbursements",
                session.andThen(TestUploads.multipart(
                        "beleg.pdf", new byte[] {1}, Map.of("description", "Stiefel", "amountCents", "viel")))));

        assertEquals(201, created.code());
        assertEquals(FinanceRefusal.INVOICE_AMOUNT_NOT_POSITIVE, refusalOf(refused));
    }

    /** Without the permission to file reimbursements a member files none, and still reads the ones they filed. */
    @Test
    void filingTakesThePermission() {
        when(reimbursements.own(any())).thenReturn(List.of(reimbursement()));
        var session = harness.as(TestSessions.member(STATION));

        var filed = harness.request(client -> client.request(
                PREFIX + "/finance/reimbursements",
                session.andThen(TestUploads.multipart(
                        "beleg.pdf", new byte[] {1}, Map.of("description", "Stiefel", "amountCents", "4590")))));
        var own = harness.request(client -> client.get(PREFIX + "/finance/reimbursements/mine", session));

        assertEquals(403, filed.code());
        verify(reimbursements, never()).submit(any(), any(), any(), any(Long.class), any());
        assertEquals(200, own.code());
    }

    /** The member's own list is its own address, not read as an id. */
    @Test
    void theOwnListIsNotAnId() {
        when(reimbursements.own(any())).thenReturn(List.of(reimbursement()));
        var session = harness.as(TestSessions.member(STATION));

        var own = harness.request(client -> client.get(PREFIX + "/finance/reimbursements/mine", session));

        assertEquals(200, own.code());
        verify(reimbursements).own(any());
        verify(guards, never()).requireReimbursement(any(), any(Integer.class));
    }

    /**
     * Assigning, returning, approving, rejecting and paying go through the reimbursement of the path; one out of reach
     * is left alone.
     */
    @Test
    void actionsCheckTheReimbursementFirst() {
        var reimbursement = reimbursement();
        when(guards.requireReimbursement(any(), eq(5))).thenReturn(reimbursement);
        when(reimbursements.approve(any(), eq(reimbursement), isNull(), eq(8), eq(4590L)))
                .thenReturn(reimbursement);
        when(reimbursements.assign(any(), eq(reimbursement), eq(2), eq(6), isNull()))
                .thenReturn(reimbursement);
        when(guards.requireReimbursement(any(), eq(9))).thenThrow(FinanceRefusal.REIMBURSEMENT_NOT_HERE.raise());
        var session = harness.as(TestSessions.member(STATION));

        var approved = harness.request(client -> client.post(
                PREFIX + "/finance/reimbursements/5/approve",
                RouteHarness.body("{\"categoryId\":8,\"amountCents\":4590}"),
                session));
        var assigned = harness.request(client -> client.post(
                PREFIX + "/finance/reimbursements/5/assignment",
                RouteHarness.body("{\"accountId\":2,\"fundId\":6}"),
                session));
        var returned = harness.request(
                client -> client.post(PREFIX + "/finance/reimbursements/5/return", RouteHarness.body("{}"), session));
        var rejected = harness.request(client -> client.post(
                PREFIX + "/finance/reimbursements/5/reject",
                RouteHarness.body("{\"reason\":\"Kein Beleg\"}"),
                session));
        var outOfReach = harness.request(client -> client.post(
                PREFIX + "/finance/reimbursements/9/reject", RouteHarness.body("{\"reason\":\"x\"}"), session));

        assertEquals(200, approved.code());
        assertEquals(200, assigned.code());
        assertEquals(204, returned.code());
        assertEquals(204, rejected.code());
        assertEquals(FinanceRefusal.REIMBURSEMENT_NOT_HERE, refusalOf(outOfReach));
        verify(reimbursements).approve(any(), eq(reimbursement), isNull(), eq(8), eq(4590L));
        verify(reimbursements).assign(any(), eq(reimbursement), eq(2), eq(6), isNull());
        verify(reimbursements).returnToSorting(any(), eq(reimbursement));
        verify(reimbursements).reject(any(), eq(reimbursement), eq("Kein Beleg"));
    }

    /** The places to assign to are the service's to give, and a payee goes only to a reader of the reimbursement. */
    @Test
    void theTargetsComeFromTheService() {
        when(guards.requireReimbursement(any(), eq(9))).thenThrow(FinanceRefusal.REIMBURSEMENT_NOT_HERE.raise());
        when(reimbursements.targets(any()))
                .thenReturn(new ReimbursementTargets(
                        List.of(new ReimbursementTarget(
                                2, "Kasse", List.of(new ReimbursementTarget.TargetFund(6, "Kasse")))),
                        List.of(new PartnerReimbursementTarget(
                                4, "Girokonto", "Förderverein", UUID.randomUUID(), UUID.randomUUID()))));
        var session = harness.as(TestSessions.member(STATION));

        var targets = harness.request(client -> client.get(PREFIX + "/finance/reimbursements/targets", session));
        var payee = harness.request(client -> client.get(PREFIX + "/finance/reimbursements/9/payee", session));

        assertEquals(200, targets.code());
        assertEquals(FinanceRefusal.REIMBURSEMENT_NOT_HERE, refusalOf(payee));
        verify(reimbursements, never()).payee(any(), any());
    }

    /** The receipt's file goes to whoever reads the reimbursement; for anybody else it is not there. */
    @Test
    void theFileGoesOnlyToAReader() {
        var reimbursement = reimbursement();
        var view = mock(InvoiceView.class);
        when(view.mimeType()).thenReturn("application/pdf");
        when(view.fileName()).thenReturn("beleg.pdf");
        when(guards.requireReimbursement(any(), eq(5))).thenReturn(reimbursement);
        when(reimbursements.receipt(reimbursement))
                .thenReturn(Optional.of(new FinanceReimbursementService.ReceiptFile(view, new byte[] {7})));
        when(guards.requireReimbursement(any(), eq(9))).thenThrow(FinanceRefusal.REIMBURSEMENT_NOT_HERE.raise());
        var session = harness.as(TestSessions.member(STATION));

        var own = harness.request(client -> client.get(PREFIX + "/finance/reimbursements/5/file", session));
        var stranger = harness.request(client -> client.get(PREFIX + "/finance/reimbursements/9/file", session));

        assertEquals(200, own.code());
        assertEquals(FinanceRefusal.REIMBURSEMENT_NOT_HERE, refusalOf(stranger));
        verify(reimbursements, never()).receipt(argThat(found -> found.id() == 9));
    }

    private static FinanceReimbursement reimbursement() {
        return new FinanceReimbursement(
                5,
                STATION,
                11,
                "Ina Member",
                "Stiefel",
                4590,
                ReimbursementStatus.SUBMITTED,
                "",
                4,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                "beleg.pdf",
                "application/pdf",
                Instant.EPOCH,
                Instant.EPOCH,
                0L,
                null,
                null,
                null,
                false,
                null,
                null,
                null,
                null,
                null,
                false,
                false,
                List.of());
    }
}
