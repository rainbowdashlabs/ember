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
import dev.chojo.ember.feature.finance.entity.AccountKind;
import dev.chojo.ember.feature.finance.entity.FinanceAccount;
import dev.chojo.ember.feature.finance.entity.FinanceFund;
import dev.chojo.ember.feature.finance.entity.FinanceShareLevel;
import dev.chojo.ember.feature.finance.entity.FundDraft;
import dev.chojo.ember.feature.finance.entity.FundSetup;
import dev.chojo.ember.feature.finance.service.FinanceAccessService;
import dev.chojo.ember.feature.finance.service.FinanceFundService;
import dev.chojo.ember.feature.finance.service.FinanceSetupService;
import dev.chojo.ember.feature.finance.service.FinanceShareService;
import dev.chojo.ember.feature.restriction.RestrictionAudience;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static dev.chojo.ember.api.RouteHarness.PREFIX;
import static dev.chojo.ember.api.RouteHarness.body;
import static dev.chojo.ember.api.RouteHarness.json;
import static dev.chojo.ember.api.RouteHarness.refusalOf;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Fund routes: setting funds up takes the finance manager's permission and an account of the station, a fund of
 * another station is not reached, and moving bookings hands the account, fund and bookings to the service.
 */
class FinanceFundRoutesTest {
    private static final int STATION = 23;

    private final FinanceFundService funds = mock(FinanceFundService.class);
    private final FinanceSetupService setup = mock(FinanceSetupService.class);
    private final FinanceAccessService access = mock(FinanceAccessService.class);
    private final FinanceShareService shares = mock(FinanceShareService.class);
    private final RouteHarness harness = RouteHarness.serving(new FinanceFundRoutes(funds, setup, access, shares));

    /** Adding a fund needs the finance manager's permission, and an account of another station is not found. */
    @Test
    void addingAFundIsForTheFinanceManagerOnAnAccountOfTheStation() {
        var own = account(4, STATION);
        when(setup.findAccount(4)).thenReturn(Optional.of(own));
        when(setup.findAccount(5)).thenReturn(Optional.of(account(5, STATION + 1)));
        when(funds.create(eq(own), any(), any(), any(), any())).thenReturn(setupOf(fund(9, 4)));
        var member = harness.as(TestSessions.member(STATION));
        var manager = harness.as(TestSessions.member(STATION, StationPermission.FINANCE_MANAGER));
        var request = "{\"name\": \"Jugend\", \"holderId\": 1}";

        var plain = harness.request(
                client -> client.post(PREFIX + "/finance/setup/accounts/4/funds", body(request), member));
        var added = harness.request(
                client -> client.post(PREFIX + "/finance/setup/accounts/4/funds", body(request), manager));
        var foreign = harness.request(
                client -> client.post(PREFIX + "/finance/setup/accounts/5/funds", body(request), manager));

        assertEquals(403, plain.code());
        assertEquals(201, added.code());
        assertEquals(404, foreign.code());
        verify(funds).create(eq(own), eq(new FundDraft("Jugend", 1, null)), any(), any(), any());
    }

    /** A fund of another station is refused before anything changes. */
    @Test
    void aFundOfAnotherStationIsNotReached() {
        when(funds.requireFund(STATION, 77)).thenThrow(FinanceRefusal.FUND_NOT_HERE.raise());
        var manager = harness.as(TestSessions.member(STATION, StationPermission.FINANCE_MANAGER));

        var removed = harness.request(client -> client.delete(PREFIX + "/finance/setup/funds/77", null, manager));
        var archived = harness.request(client ->
                client.put(PREFIX + "/finance/setup/funds/77/archived", body("{\"archived\": true}"), manager));

        assertEquals(FinanceRefusal.FUND_NOT_HERE, refusalOf(removed));
        assertEquals(FinanceRefusal.FUND_NOT_HERE, refusalOf(archived));
        verify(funds, never()).delete(any(), any());
        verify(funds, never()).setArchived(any(), eq(true), any());
    }

    /** Moving bookings hands the account, the fund and the bookings to the service, which decides who may. */
    @Test
    void bookingsMoveThroughTheService() {
        when(setup.findAccount(4)).thenReturn(Optional.of(account(4, STATION)));
        when(funds.moveBookings(any(), eq(4), eq(9), eq(List.of(1, 2)))).thenReturn(2);
        var member = harness.as(TestSessions.member(STATION));

        var moved = harness.request(client ->
                client.put(PREFIX + "/finance/accounts/4/funds/9/bookings", body("{\"bookingIds\": [1, 2]}"), member));

        assertEquals(2, json(moved).path("moved").asInt());
    }

    /**
     * Sharing a fund needs the finance manager's permission and a fund of the station; the station, the fund, the
     * partner and the level reach the service.
     */
    @Test
    void sharingAFundTakesThePermissionAndAFundHere() {
        var own = fund(9, 4);
        when(funds.requireFund(STATION, 9)).thenReturn(own);
        when(funds.requireFund(STATION, 77)).thenThrow(FinanceRefusal.FUND_NOT_HERE.raise());
        var member = harness.as(TestSessions.member(STATION));
        var manager = harness.as(TestSessions.member(STATION, StationPermission.FINANCE_MANAGER));

        var refused = harness.request(client ->
                client.put(PREFIX + "/finance/setup/funds/9/shares/3", body("{\"level\":\"MANAGER\"}"), member));
        var elsewhere = harness.request(client ->
                client.put(PREFIX + "/finance/setup/funds/77/shares/3", body("{\"level\":\"MANAGER\"}"), manager));
        var listed = harness.request(client -> client.get(PREFIX + "/finance/setup/funds/77/shares", manager));
        var removed =
                harness.request(client -> client.delete(PREFIX + "/finance/setup/funds/77/shares/3", null, manager));
        var shared = harness.request(client ->
                client.put(PREFIX + "/finance/setup/funds/9/shares/3", body("{\"level\":\"MANAGER\"}"), manager));

        assertEquals(403, refused.code());
        assertEquals(FinanceRefusal.FUND_NOT_HERE, refusalOf(elsewhere));
        assertEquals(FinanceRefusal.FUND_NOT_HERE, refusalOf(listed));
        assertEquals(FinanceRefusal.FUND_NOT_HERE, refusalOf(removed));
        assertEquals(200, shared.code());
        verify(shares).shareFund(eq(STATION), eq(own), eq(3), eq(FinanceShareLevel.MANAGER), any());
        verify(shares, never()).unshareFund(anyInt(), any(), eq(3), any());
    }

    private static FinanceAccount account(int id, int stationId) {
        return new FinanceAccount(
                id, stationId, 1, "Girokonto", AccountKind.BANK, null, null, null, false, false, Instant.EPOCH);
    }

    private static FinanceFund fund(int id, int accountId) {
        return new FinanceFund(id, accountId, 1, "Förderverein", 0, false, Instant.EPOCH);
    }

    private static FundSetup setupOf(FinanceFund fund) {
        return new FundSetup(fund, RestrictionAudience.empty(), RestrictionAudience.empty());
    }
}
