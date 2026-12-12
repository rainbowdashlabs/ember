/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.route;

import dev.chojo.ember.api.RouteHarness;
import dev.chojo.ember.api.TestSessions;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.FinanceRefusal;
import dev.chojo.ember.feature.finance.service.FederatedFinanceGuards;
import dev.chojo.ember.feature.finance.service.FederatedFinanceService;
import dev.chojo.ember.feature.finance.service.FederatedFinanceService.Forwarding;
import dev.chojo.ember.feature.finance.service.FinancePartnerService;
import io.javalin.http.HandlerType;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static dev.chojo.ember.api.RouteHarness.PREFIX;
import static dev.chojo.ember.api.RouteHarness.body;
import static dev.chojo.ember.api.RouteHarness.header;
import static dev.chojo.ember.api.RouteHarness.refusalOf;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** The routes to partner stations' finances check the partner station and hand the reader on. */
class FederatedFinanceRoutesTest {
    private static final int STATION = 33;
    private static final UUID PARTNER = UUID.fromString("00000000-0000-0000-0000-0000000000aa");
    private static final UUID ACCOUNT = UUID.fromString("00000000-0000-0000-0000-0000000000bb");

    private final FederatedFinanceService finance = mock(FederatedFinanceService.class);
    private final FinancePartnerService partners = mock(FinancePartnerService.class);
    private final FederatedFinanceGuards guards = mock(FederatedFinanceGuards.class);
    private final RouteHarness harness = RouteHarness.serving(
            new FederatedFinanceRoutes(finance, partners, guards), new FederatedFinanceForwarder(finance, guards));

    /** A member lists the shared accounts they reach and reads an invoice file as it arrives. */
    @Test
    void aMemberReadsSharedAccounts() {
        when(finance.accounts(any())).thenReturn(List.of());
        when(guards.requireSharingStation(any(), eq(PARTNER))).thenReturn(PARTNER);
        when(finance.forward(any(), eq(PARTNER), eq(ACCOUNT), eq(HandlerType.GET), eq("invoices/7/file"), any(), any()))
                .thenReturn(new Forwarding.File(
                        new FederatedFinanceService.PartnerFile("r.pdf", "application/pdf", new byte[] {1, 2})));
        var session = harness.as(TestSessions.member(STATION));

        var listed = harness.request(client -> client.get(PREFIX + "/federated/finance/accounts", session));
        var file = harness.request(client -> client.get(
                PREFIX + "/federated/finance/" + PARTNER + "/accounts/" + ACCOUNT + "/invoices/7/file", session));

        assertEquals(200, listed.code());
        assertTrue(header(file, "Content-Type").startsWith("application/pdf"));
        assertEquals(200, file.code());
    }

    /** A station that shares nothing is refused before anything is asked of it. */
    @Test
    void aStationSharingNothingIsRefused() {
        when(guards.requireSharingStation(any(), eq(PARTNER))).thenThrow(FinanceRefusal.FINANCE_NOT_SHARED.raise());
        var session = harness.as(TestSessions.member(STATION));

        var refused = harness.request(client ->
                client.get(PREFIX + "/federated/finance/" + PARTNER + "/accounts/" + ACCOUNT + "/bookings", session));

        assertEquals(FinanceRefusal.FINANCE_NOT_SHARED, refusalOf(refused));
        verify(finance, never()).forward(any(), any(), any(), any(), any(), any(), any());
    }

    /** Naming the people for a shared account takes the finance permission. */
    @Test
    void namingThePeopleTakesThePermission() {
        var member = harness.as(TestSessions.member(STATION));
        var manager = harness.as(TestSessions.member(STATION, StationPermission.FINANCE_MANAGER));

        var refused = harness.request(
                client -> client.put(PREFIX + "/federated/finance/shared-accounts/3", body("{}"), member));
        var named = harness.request(
                client -> client.put(PREFIX + "/federated/finance/shared-accounts/3", body("{}"), manager));

        assertEquals(403, refused.code());
        assertEquals(204, named.code());
        verify(partners).setRoles(eq(STATION), eq(3), any(), any());
        verify(partners, never()).setOwners(anyInt(), anyInt(), any());
    }
}
