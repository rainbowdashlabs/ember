/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.route;

import dev.chojo.ember.api.RouteHarness;
import dev.chojo.ember.api.TestSessions;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.feature.lending.entity.LoanDeposit;
import dev.chojo.ember.feature.lending.service.LoanDepositService;
import dev.chojo.ember.feature.lending.service.LoanDepositService.Settlement;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static dev.chojo.ember.api.RouteHarness.PREFIX;
import static dev.chojo.ember.api.RouteHarness.body;
import static dev.chojo.ember.api.RouteHarness.json;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** The deposit of a loan is its lending managers' to take in and settle, for the station's own loans only. */
class LendingDepositRoutesTest {
    private static final Instant TAKEN = Instant.parse("2030-07-12T08:00:00Z");

    @Test
    void aLendingManagerTakesTheDepositInAndSettlesIt() {
        var deposits = mock(LoanDepositService.class);
        var harness = RouteHarness.serving(new LendingDepositRoutes(deposits));
        var manager = harness.as(TestSessions.member(3, StationPermission.INVENTORY_LENDING_MANAGER));

        var forbidden = harness.request(client -> client.post(
                PREFIX + "/lending/requests/9/deposit/received",
                body("{\"received\": true}"),
                harness.as(TestSessions.member(3, StationPermission.INVENTORY_LENDING_MEMBER))));
        assertEquals(403, forbidden.code());
        var member = harness.as(TestSessions.member(3, StationPermission.INVENTORY_LENDING_MEMBER));
        assertEquals(
                403,
                harness.request(client -> client.get(PREFIX + "/lending/requests/9/deposit", member))
                        .code());
        assertEquals(
                403,
                harness.request(client -> client.post(
                                PREFIX + "/lending/requests/9/deposit/settle", body("{\"keptCents\": 0}"), member))
                        .code());
        verifyNoInteractions(deposits);
        int memberId = TestSessions.MEMBER_ID;
        when(deposits.receive(3, 9, memberId, true)).thenReturn(new LoanDeposit(9, 5000, TAKEN, null, null, null));
        when(deposits.settle(3, 9, memberId, 1500, "Riss"))
                .thenReturn(new Settlement(new LoanDeposit(9, 5000, TAKEN, 3500, 1500, "Riss"), false));

        var received = harness.request(client ->
                client.post(PREFIX + "/lending/requests/9/deposit/received", body("{\"received\": true}"), manager));
        assertEquals(5000, json(received).path("cents").asInt());
        assertTrue(json(received).hasNonNull("receivedAt"));

        var settled = harness.request(client -> client.post(
                PREFIX + "/lending/requests/9/deposit/settle",
                body("{\"keptCents\": 1500, \"reason\": \"Riss\"}"),
                manager));
        assertEquals(1500, json(settled).path("deposit").path("keptCents").asInt());
        verify(deposits).settle(3, 9, memberId, 1500, "Riss");
    }
}
