/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.route;

import dev.chojo.ember.api.RouteHarness;
import dev.chojo.ember.api.TestSessions;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.feature.finance.entity.AccountKind;
import dev.chojo.ember.feature.finance.entity.FinanceAccount;
import dev.chojo.ember.feature.finance.entity.FinanceShareLevel;
import dev.chojo.ember.feature.finance.service.FinanceBookingGuards;
import dev.chojo.ember.feature.finance.service.FinanceBudgetService;
import dev.chojo.ember.feature.finance.service.FinanceSetupService;
import dev.chojo.ember.feature.finance.service.FinanceShareService;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static dev.chojo.ember.api.RouteHarness.PREFIX;
import static dev.chojo.ember.api.RouteHarness.body;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Sharing finances with partner stations takes the finance permission and an account of the station. */
class FinanceShareRoutesTest {
    private static final int STATION = 31;

    private final FinanceShareService shares = mock(FinanceShareService.class);
    private final FinanceSetupService setup = mock(FinanceSetupService.class);
    private final FinanceBookingGuards guards = mock(FinanceBookingGuards.class);
    private final RouteHarness harness =
            RouteHarness.serving(new FinanceShareRoutes(shares, setup, mock(FinanceBudgetService.class), guards));

    /** A finance manager shares an account of the station; the level defaults to viewer. */
    @Test
    void aManagerSharesAnAccount() {
        var account = account(4, STATION);
        when(setup.findAccount(4)).thenReturn(Optional.of(account));
        when(shares.share(any(), anyInt(), any(), any())).thenReturn(List.of());
        var session = harness.as(TestSessions.member(STATION, StationPermission.FINANCE_MANAGER));

        var shared =
                harness.request(client -> client.put(PREFIX + "/finance/accounts/4/shares/9", body("{}"), session));

        assertEquals(200, shared.code());
        verify(shares).share(eq(account), eq(9), eq(FinanceShareLevel.VIEWER), any());
    }

    /** Without the permission nothing is shared, and an account of another station is not there. */
    @Test
    void sharingTakesThePermissionAndAnAccountHere() {
        when(setup.findAccount(5)).thenReturn(Optional.of(account(5, STATION + 1)));
        var member = harness.as(TestSessions.member(STATION));
        var manager = harness.as(TestSessions.member(STATION, StationPermission.FINANCE_MANAGER));

        var refused = harness.request(
                client -> client.put(PREFIX + "/finance/accounts/5/shares/9", body("{\"level\":\"MANAGER\"}"), member));
        var elsewhere = harness.request(client ->
                client.put(PREFIX + "/finance/accounts/5/shares/9", body("{\"level\":\"MANAGER\"}"), manager));

        assertEquals(403, refused.code());
        assertEquals(404, elsewhere.code());
        verify(shares, never()).share(any(), eq(9), any(), any());
    }

    private static FinanceAccount account(int id, int stationId) {
        return new FinanceAccount(
                id, stationId, 1, "Giro", AccountKind.BANK, null, null, null, false, false, Instant.EPOCH);
    }
}
