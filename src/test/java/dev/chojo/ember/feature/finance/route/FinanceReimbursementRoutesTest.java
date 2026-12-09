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
import dev.chojo.ember.api.refusal.FinanceRefusal;
import dev.chojo.ember.feature.finance.entity.FinanceReimbursement;
import dev.chojo.ember.feature.finance.entity.InvoiceView;
import dev.chojo.ember.feature.finance.entity.ReimbursementStatus;
import dev.chojo.ember.feature.finance.service.FinanceReimbursementGuards;
import dev.chojo.ember.feature.finance.service.FinanceReimbursementService;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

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
    private final RouteHarness harness = RouteHarness.serving(new FinanceReimbursementRoutes(reimbursements, guards));

    /** A reimbursement is filed with its receipt, its amount in cents and the account suggested. */
    @Test
    void aReimbursementIsFiledWithItsReceipt() {
        when(reimbursements.submit(any(), any(), eq("Stiefel"), eq(4590L), eq(3)))
                .thenReturn(reimbursement());
        var session = harness.as(TestSessions.member(STATION, StationPermission.FINANCE_REIMBURSE));

        var created = harness.request(client -> client.request(
                PREFIX + "/finance/reimbursements",
                session.andThen(TestUploads.multipart(
                        "beleg.pdf",
                        new byte[] {1},
                        Map.of("description", "Stiefel", "amountCents", "4590", "accountId", "3")))));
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

    /** Approving, rejecting and paying go through the reimbursement of the path; one out of reach is left alone. */
    @Test
    void actionsCheckTheReimbursementFirst() {
        var reimbursement = reimbursement();
        when(guards.requireReimbursement(any(), eq(5))).thenReturn(reimbursement);
        when(reimbursements.approve(any(), eq(reimbursement), eq(2), isNull(), eq(8), eq(4590L)))
                .thenReturn(reimbursement);
        when(guards.requireReimbursement(any(), eq(9))).thenThrow(FinanceRefusal.REIMBURSEMENT_NOT_HERE.raise());
        var session = harness.as(TestSessions.member(STATION));

        var approved = harness.request(client -> client.post(
                PREFIX + "/finance/reimbursements/5/approve",
                RouteHarness.body("{\"accountId\":2,\"categoryId\":8,\"amountCents\":4590}"),
                session));
        var rejected = harness.request(client -> client.post(
                PREFIX + "/finance/reimbursements/5/reject",
                RouteHarness.body("{\"reason\":\"Kein Beleg\"}"),
                session));
        var outOfReach = harness.request(client -> client.post(
                PREFIX + "/finance/reimbursements/9/reject", RouteHarness.body("{\"reason\":\"x\"}"), session));

        assertEquals(200, approved.code());
        assertEquals(204, rejected.code());
        assertEquals(FinanceRefusal.REIMBURSEMENT_NOT_HERE, refusalOf(outOfReach));
        verify(reimbursements).approve(any(), eq(reimbursement), eq(2), isNull(), eq(8), eq(4590L));
        verify(reimbursements).reject(any(), eq(reimbursement), eq("Kein Beleg"));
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
                "beleg.pdf",
                "application/pdf",
                Instant.EPOCH,
                Instant.EPOCH,
                0L);
    }
}
