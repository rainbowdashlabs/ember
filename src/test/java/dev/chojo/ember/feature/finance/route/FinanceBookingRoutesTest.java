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
import dev.chojo.ember.feature.finance.entity.FinanceAccount;
import dev.chojo.ember.feature.finance.entity.ReadableAccount;
import dev.chojo.ember.feature.finance.entity.TransferDraft;
import dev.chojo.ember.feature.finance.service.FinanceBookingGuards;
import dev.chojo.ember.feature.finance.service.FinanceBookingService;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static dev.chojo.ember.api.RouteHarness.PREFIX;
import static dev.chojo.ember.api.RouteHarness.json;
import static dev.chojo.ember.api.RouteHarness.refusalOf;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Booking routes check the account or booking first and read the year from the query. */
class FinanceBookingRoutesTest {
    private static final int STATION = 13;

    private final FinanceBookingService bookings = mock(FinanceBookingService.class);
    private final FinanceBookingGuards guards = mock(FinanceBookingGuards.class);
    private final RouteHarness harness = RouteHarness.serving(new FinanceBookingRoutes(bookings, guards));

    /** Without a year the current financial year is listed; a year given is taken. */
    @Test
    void bookingsAreListedByYear() {
        var account = readable();
        when(guards.requireAccount(any(), eq(3), isNull())).thenReturn(account);
        when(bookings.currentYear(any())).thenReturn(2026);
        when(bookings.bookings(any(), eq(account), eq(2026))).thenReturn(List.of());
        when(bookings.bookings(any(), eq(account), eq(2025))).thenReturn(List.of());
        var session = harness.as(TestSessions.member(STATION));

        assertEquals(
                0,
                json(harness.request(client -> client.get(PREFIX + "/finance/accounts/3/bookings", session)))
                        .size());
        assertEquals(
                0,
                json(harness.request(client -> client.get(PREFIX + "/finance/accounts/3/bookings?year=2025", session)))
                        .size());
        verify(bookings).bookings(any(), eq(account), eq(2025));
    }

    /** A fund named in the query narrows the account to it; a fund that is not a number is refused. */
    @Test
    void aFundNarrowsTheBookings() {
        var account = readable();
        when(guards.requireAccount(any(), eq(3), eq(7))).thenReturn(account);
        when(bookings.currentYear(any())).thenReturn(2026);
        when(bookings.bookings(any(), eq(account), eq(2026))).thenReturn(List.of());
        var session = harness.as(TestSessions.member(STATION));

        var listed = harness.request(client -> client.get(PREFIX + "/finance/accounts/3/bookings?fundId=7", session));
        var refused =
                harness.request(client -> client.get(PREFIX + "/finance/accounts/3/bookings?fundId=abc", session));

        assertEquals(200, listed.code());
        assertEquals(FinanceRefusal.FUND_NOT_HERE, refusalOf(refused));
        verify(guards).requireAccount(any(), eq(3), eq(7));
    }

    /** A year far outside any kept one is refused rather than failing. */
    @Test
    void aYearFarOutIsRefused() {
        when(guards.requireAccount(any(), eq(3), isNull())).thenReturn(readable());
        when(bookings.summary(any(), eq(1_000_000_000))).thenThrow(FinanceRefusal.FINANCIAL_YEAR_INVALID.raise());
        var session = harness.as(TestSessions.member(STATION));

        var refused =
                harness.request(client -> client.get(PREFIX + "/finance/accounts/3/summary?year=1000000000", session));

        assertEquals(FinanceRefusal.FINANCIAL_YEAR_INVALID, refusalOf(refused));
    }

    /** A year that is not a number is refused. */
    @Test
    void aYearThatIsNoNumberIsRefused() {
        when(guards.requireAccount(any(), eq(3), isNull())).thenReturn(readable());
        var session = harness.as(TestSessions.member(STATION));

        var refused = harness.request(client -> client.get(PREFIX + "/finance/accounts/3/summary?year=abc", session));

        assertEquals(FinanceRefusal.FINANCIAL_YEAR_INVALID, refusalOf(refused));
    }

    /** A booking the reader does not reach is not changed. */
    @Test
    void aBookingOutOfReachIsNotChanged() {
        when(guards.requireBooking(any(), eq(9))).thenThrow(FinanceRefusal.BOOKING_NOT_HERE.raise());
        var session = harness.as(TestSessions.member(STATION));

        var refused = harness.request(client -> client.delete(PREFIX + "/finance/bookings/9", null, session));

        assertEquals(FinanceRefusal.BOOKING_NOT_HERE, refusalOf(refused));
        verify(bookings, never()).delete(any(), any());
    }

    /** A transfer is handed to the service with both accounts and the funds it leaves and reaches. */
    @Test
    void aTransferGoesToTheService() {
        when(bookings.transfer(any(), any())).thenReturn(List.of());
        var session = harness.as(TestSessions.member(STATION));
        String body = "{\"fromAccountId\":1,\"toAccountId\":2,\"bookedOn\":\"2026-03-01\",\"amountCents\":500,"
                + "\"fromFundId\":7,\"toFundId\":8}";

        var response =
                harness.request(client -> client.post(PREFIX + "/finance/transfers", RouteHarness.body(body), session));

        assertEquals(201, response.code());
        verify(bookings).transfer(any(), eq(new TransferDraft(1, 2, LocalDate.of(2026, 3, 1), 500, null, 7, 8)));
    }

    private static ReadableAccount readable() {
        return new ReadableAccount(
                new FinanceAccount(
                        3, STATION, 1, "Kasse", AccountKind.CASH, null, null, null, false, false, Instant.EPOCH),
                AccountAccess.BOOKKEEPER);
    }
}
