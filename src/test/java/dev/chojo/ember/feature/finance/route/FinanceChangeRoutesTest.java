/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.route;

import dev.chojo.ember.api.RouteHarness;
import dev.chojo.ember.api.TestSessions;
import dev.chojo.ember.api.refusal.FinanceRefusal;
import dev.chojo.ember.feature.finance.entity.AccountAccess;
import dev.chojo.ember.feature.finance.entity.AccountKind;
import dev.chojo.ember.feature.finance.entity.ChangeSubject;
import dev.chojo.ember.feature.finance.entity.FinanceAccount;
import dev.chojo.ember.feature.finance.entity.ReadableAccount;
import dev.chojo.ember.feature.finance.service.FinanceBookingGuards;
import dev.chojo.ember.feature.finance.service.FinanceChangeService;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static dev.chojo.ember.api.RouteHarness.PREFIX;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** The change log over HTTP: the activity and the removed bookings as the guards grant the account, the history of one thing. */
class FinanceChangeRoutesTest {
    private static final int STATION = 21;

    private final FinanceChangeService changes = mock(FinanceChangeService.class);
    private final FinanceBookingGuards guards = mock(FinanceBookingGuards.class);
    private final RouteHarness harness = RouteHarness.serving(new FinanceChangeRoutes(changes, guards));

    /**
     * The activity of an account is read as the guards grant it: the whole account without a fund, the one fund named
     * otherwise, and nothing where the guards refuse the account.
     */
    @Test
    void theActivityIsReadAsTheGuardsGrantIt() {
        var whole = new ReadableAccount(account(), AccountAccess.VIEWER);
        var fund = new ReadableAccount(account(), AccountAccess.VIEWER, 7);
        grant(whole, fund);
        when(changes.activityOf(any(), any())).thenReturn(List.of());
        var session = harness.as(TestSessions.member(STATION));

        var all = harness.request(client -> client.get(PREFIX + "/finance/accounts/4/activity", session));
        var ofFund = harness.request(client -> client.get(PREFIX + "/finance/accounts/4/activity?fundId=7", session));
        var elsewhere = harness.request(client -> client.get(PREFIX + "/finance/accounts/5/activity", session));
        var badFund = harness.request(client -> client.get(PREFIX + "/finance/accounts/4/activity?fundId=x", session));

        assertEquals(200, all.code());
        assertEquals(200, ofFund.code());
        assertEquals(404, elsewhere.code());
        assertEquals(404, badFund.code());
        verify(changes).activityOf(any(), eq(whole));
        verify(changes).activityOf(any(), eq(fund));
        verify(changes, times(2)).activityOf(any(), any());
    }

    /** The removed bookings of a year need the year and are read on the account as the guards grant it. */
    @Test
    void theRemovedBookingsNeedAYear() {
        var whole = new ReadableAccount(account(), AccountAccess.VIEWER);
        var fund = new ReadableAccount(account(), AccountAccess.VIEWER, 7);
        grant(whole, fund);
        when(changes.deletedBookings(any(), any(), anyInt())).thenReturn(List.of());
        var session = harness.as(TestSessions.member(STATION));

        var ofYear = harness.request(
                client -> client.get(PREFIX + "/finance/accounts/4/deleted-bookings?year=2026&fundId=7", session));
        var noYear = harness.request(client -> client.get(PREFIX + "/finance/accounts/4/deleted-bookings", session));
        var elsewhere = harness.request(
                client -> client.get(PREFIX + "/finance/accounts/5/deleted-bookings?year=2026", session));

        assertEquals(200, ofYear.code());
        assertEquals(400, noYear.code());
        assertEquals(404, elsewhere.code());
        verify(changes).deletedBookings(any(), eq(fund), eq(2026));
        verify(changes, times(1)).deletedBookings(any(), any(), anyInt());
    }

    /** The history of one thing is asked for by its kind and id; an unknown kind or a broken id reads as no history. */
    @Test
    void theHistoryIsAskedForByKindAndId() {
        when(changes.historyOf(any(), any(), anyInt())).thenReturn(List.of());
        var session = harness.as(TestSessions.member(STATION));

        var known = harness.request(client -> client.get(PREFIX + "/finance/changes?subject=BOOKING&id=9", session));
        var unknown = harness.request(client -> client.get(PREFIX + "/finance/changes?subject=NOTHING&id=9", session));
        var badId = harness.request(client -> client.get(PREFIX + "/finance/changes?subject=INVOICE&id=x", session));

        assertEquals(200, known.code());
        assertEquals(200, unknown.code());
        assertEquals("[]", unknown.body().string());
        assertEquals(200, badId.code());
        assertEquals("[]", badId.body().string());
        verify(changes).historyOf(any(), eq(ChangeSubject.BOOKING), eq(9));
        verify(changes, never()).historyOf(any(), isNull(), anyInt());
    }

    private void grant(ReadableAccount whole, ReadableAccount fund) {
        when(guards.requireAccount(any(), eq(4), isNull())).thenReturn(whole);
        when(guards.requireAccount(any(), eq(4), eq(7))).thenReturn(fund);
        when(guards.requireAccount(any(), eq(5), any())).thenAnswer(invocation -> {
            throw FinanceRefusal.ACCOUNT_NOT_HERE.raise();
        });
    }

    private static FinanceAccount account() {
        return new FinanceAccount(
                4, STATION, 1, "Giro", AccountKind.BANK, null, null, null, false, false, Instant.EPOCH);
    }
}
