/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.route;

import dev.chojo.ember.api.RouteHarness;
import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.TestSessions;
import dev.chojo.ember.feature.finance.entity.AccountAccess;
import dev.chojo.ember.feature.finance.entity.AccountKind;
import dev.chojo.ember.feature.finance.entity.FinanceAccount;
import dev.chojo.ember.feature.finance.entity.FinanceBooking;
import dev.chojo.ember.feature.finance.entity.FinanceClaim;
import dev.chojo.ember.feature.finance.entity.ReadableAccount;
import dev.chojo.ember.feature.finance.service.FinanceAccessService;
import dev.chojo.ember.feature.finance.service.FinanceClaimPayments;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static dev.chojo.ember.api.RouteHarness.PREFIX;
import static dev.chojo.ember.api.RouteHarness.body;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** The open items of an account: listed for the account or one fund, paid and taken back by the fund's bookkeepers. */
class FinanceClaimRoutesTest {
    private static final int STATION = 21;

    private final FinanceClaimPayments claims = mock(FinanceClaimPayments.class);
    private final FinanceAccessService access = mock(FinanceAccessService.class);
    private final RouteHarness harness = RouteHarness.serving(new FinanceClaimRoutes(claims, access));

    /** The list of the whole account reads the account; with a fund named it reads that fund only. */
    @Test
    void theListReadsTheAccountOrItsFund() {
        var whole = account(null);
        var fund = account(8);
        when(access.requireReadable(any(StationSession.class), eq(3))).thenReturn(whole);
        when(access.requireReadableFund(any(StationSession.class), eq(3), eq(8)))
                .thenReturn(fund);
        when(claims.openViews(any(), any())).thenReturn(List.of());
        var session = harness.as(TestSessions.member(STATION));

        var all = harness.request(client -> client.get(PREFIX + "/finance/accounts/3/claims", session));
        var one = harness.request(client -> client.get(PREFIX + "/finance/accounts/3/claims?fundId=8", session));

        assertEquals(200, all.code());
        assertEquals(200, one.code());
        verify(claims).openViews(any(), eq(whole));
        verify(claims).openViews(any(), eq(fund));
    }

    /** Paying and taking back resolve the account through the books of the item's own fund. */
    @Test
    void payingGoesThroughTheBooksOfTheItemsFund() {
        var fund = account(8);
        var claim = mock(FinanceClaim.class);
        when(claims.fundOf(STATION, 3, 5)).thenReturn(8);
        when(access.requireBookkeeperOfFund(any(StationSession.class), eq(3), eq(8)))
                .thenReturn(fund);
        when(claims.require(any(), eq(fund), eq(5))).thenReturn(claim);
        when(claims.pay(any(), eq(fund), eq(claim), eq(1000L), eq(LocalDate.of(2026, 3, 1)), isNull()))
                .thenReturn(new FinanceBooking(
                        1,
                        STATION,
                        3,
                        8,
                        2026,
                        1,
                        LocalDate.of(2026, 3, 1),
                        1000,
                        2,
                        null,
                        null,
                        "",
                        "",
                        null,
                        null,
                        Instant.EPOCH,
                        Instant.EPOCH));
        var session = harness.as(TestSessions.member(STATION));

        var paid = harness.request(client -> client.post(
                PREFIX + "/finance/accounts/3/claims/5/payments",
                body("{\"paidOn\":\"2026-03-01\",\"amountCents\":1000}"),
                session));
        var undone = harness.request(
                client -> client.delete(PREFIX + "/finance/accounts/3/claims/5/payments/9", null, session));

        assertEquals(201, paid.code());
        assertEquals(204, undone.code());
        verify(claims).pay(any(), eq(fund), eq(claim), eq(1000L), eq(LocalDate.of(2026, 3, 1)), isNull());
        verify(claims).undo(any(), eq(fund), eq(claim), eq(9));
    }

    private static ReadableAccount account(Integer fundId) {
        var account = new FinanceAccount(
                3, STATION, 1, "Giro", AccountKind.BANK, null, null, null, false, false, Instant.EPOCH);
        return fundId == null
                ? new ReadableAccount(account, AccountAccess.BOOKKEEPER)
                : new ReadableAccount(account, AccountAccess.BOOKKEEPER, fundId);
    }
}
