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
import dev.chojo.ember.api.refusal.GeneralRefusal;
import dev.chojo.ember.feature.finance.entity.AccountAccess;
import dev.chojo.ember.feature.finance.entity.AccountKind;
import dev.chojo.ember.feature.finance.entity.FinanceAccount;
import dev.chojo.ember.feature.finance.entity.FinanceClosedYear;
import dev.chojo.ember.feature.finance.entity.FinanceYearState;
import dev.chojo.ember.feature.finance.entity.ReadableAccount;
import dev.chojo.ember.feature.finance.service.FinanceBookingGuards;
import dev.chojo.ember.feature.finance.service.FinanceHolderReportService;
import dev.chojo.ember.feature.finance.service.FinanceYearReportService;
import dev.chojo.ember.feature.finance.service.FinanceYearService;
import dev.chojo.ember.util.ExportedDocument;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static dev.chojo.ember.api.RouteHarness.PREFIX;
import static dev.chojo.ember.api.RouteHarness.body;
import static dev.chojo.ember.api.RouteHarness.json;
import static dev.chojo.ember.api.RouteHarness.refusalOf;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** The year routes check the account first; reopening takes the right to set up the finances. */
class FinanceYearRoutesTest {
    private static final int STATION = 13;

    private final FinanceYearService years = mock(FinanceYearService.class);
    private final FinanceYearReportService reports = mock(FinanceYearReportService.class);
    private final FinanceBookingGuards guards = mock(FinanceBookingGuards.class);
    private final FinanceHolderReportService holderReports = mock(FinanceHolderReportService.class);
    private final RouteHarness harness =
            RouteHarness.serving(new FinanceYearRoutes(years, reports, guards, holderReports));

    /** Closing hands the counted balance on and answers the year as it stands now. */
    @Test
    void closingTakesTheCountedBalance() {
        var account = readable();
        when(guards.requireAccount(any(), eq(3))).thenReturn(account);
        when(years.close(any(), eq(account), eq(2025), eq(15_000L))).thenReturn(state());
        var session = harness.as(TestSessions.member(STATION));

        var closed = json(harness.request(client -> client.post(
                PREFIX + "/finance/accounts/3/years/2025/close", body("{\"countedCents\": 15000}"), session)));

        assertTrue(closed.get("closed").asBoolean());
    }

    /** Reopening is refused without the right to set up the finances, and passes the reason on with it. */
    @Test
    void reopeningNeedsTheFinanceManager() {
        when(years.requireManaged(STATION, 3)).thenReturn(readable().account());
        var member = harness.as(TestSessions.member(STATION));
        var manager = harness.as(TestSessions.member(STATION, StationPermission.FINANCE_MANAGER));

        var refused = harness.request(client -> client.post(
                PREFIX + "/finance/accounts/3/years/2025/reopen", body("{\"reason\": \"Beleg vergessen\"}"), member));
        verify(years, never()).reopen(any(), any(), anyInt(), anyString());
        var reopened = harness.request(client -> client.post(
                PREFIX + "/finance/accounts/3/years/2025/reopen", body("{\"reason\": \"Beleg vergessen\"}"), manager));

        assertEquals(GeneralRefusal.ROUTE_PERMISSION_MISSING, refusalOf(refused));
        assertEquals(204, reopened.code());
        verify(years).reopen(any(), eq(readable().account()), eq(2025), eq("Beleg vergessen"));
    }

    /**
     * The closed years of an account are listed for whoever sets up the finances, without reading the account, and
     * refused to everybody else.
     */
    @Test
    void theClosedYearsAreListedForTheFinanceManagerOnly() {
        var account = readable().account();
        when(years.requireManaged(STATION, 3)).thenReturn(account);
        when(years.closedYears(account))
                .thenReturn(List.of(new FinanceClosedYear(
                        2025, LocalDate.of(2025, 1, 1), LocalDate.of(2026, 1, 1), Instant.EPOCH, "Kai Kasse", true)));
        var member = harness.as(TestSessions.member(STATION));
        var manager = harness.as(TestSessions.member(STATION, StationPermission.FINANCE_MANAGER));

        var refused = harness.request(client -> client.get(PREFIX + "/finance/accounts/3/closed-years", member));
        var listed = json(harness.request(client -> client.get(PREFIX + "/finance/accounts/3/closed-years", manager)));

        assertEquals(GeneralRefusal.ROUTE_PERMISSION_MISSING, refusalOf(refused));
        assertEquals(2025, listed.get(0).get("year").asInt());
        assertTrue(listed.get(0).get("latest").asBoolean());
        assertFalse(listed.get(0).has("closingCents"));
        verify(guards, never()).requireAccount(any(), anyInt());
    }

    /** A close without a counted balance hands null on, which the service refuses. */
    @Test
    void aCloseWithoutACountHandsNullOn() {
        var account = readable();
        when(guards.requireAccount(any(), eq(3))).thenReturn(account);
        when(years.close(any(), eq(account), eq(2025), isNull())).thenThrow(FinanceRefusal.YEAR_COUNT_MISSING.raise());
        var session = harness.as(TestSessions.member(STATION));

        var refused = harness.request(
                client -> client.post(PREFIX + "/finance/accounts/3/years/2025/close", body("{}"), session));

        assertEquals(FinanceRefusal.YEAR_COUNT_MISSING, refusalOf(refused));
    }

    /** The report is served as a PDF download, the archive as a ZIP. */
    @Test
    void theReportAndTheArchiveAreDownloads() {
        var account = readable();
        when(guards.requireAccount(any(), eq(3), isNull())).thenReturn(account);
        when(guards.requireAccount(any(), eq(3), eq(8))).thenReturn(account);
        when(reports.report(any(), eq(account), eq(2025), anyString()))
                .thenReturn(new ExportedDocument(new byte[] {'%', 'P', 'D', 'F'}, "Kasse_Jahresbericht_2025.pdf"));
        when(reports.archive(any(), eq(account), eq(2025), anyString()))
                .thenReturn(new ExportedDocument(new byte[] {'P', 'K'}, "Kasse_Jahresbericht_2025.zip"));
        var session = harness.as(TestSessions.member(STATION));

        var report = harness.request(client -> client.get(PREFIX + "/finance/accounts/3/years/2025/report", session));
        var archive = harness.request(client -> client.get(PREFIX + "/finance/accounts/3/years/2025/archive", session));
        var ofFund = harness.request(
                client -> client.get(PREFIX + "/finance/accounts/3/years/2025/report?fundId=8", session));
        assertEquals(200, ofFund.code());
        verify(guards).requireAccount(any(), eq(3), eq(8));

        assertTrue(String.valueOf(report.headers().get("Content-Type")).contains("application/pdf"));
        assertTrue(String.valueOf(report.headers().get("Content-Disposition")).contains("Jahresbericht_2025.pdf"));
        assertTrue(String.valueOf(archive.headers().get("Content-Type")).contains("application/zip"));
    }

    /** A holder's report is a PDF download of the holder and year of the path, and the readable holders are listed. */
    @Test
    void theHolderReportIsADownload() {
        when(holderReports.report(any(), eq(4), eq(2025), anyString()))
                .thenReturn(new ExportedDocument(new byte[] {'%', 'P', 'D', 'F'}, "Verein_Jahresbericht_2025.pdf"));
        when(holderReports.reportable(any()))
                .thenReturn(List.of(new FinanceHolderReportService.ReportableHolder(4, "Verein")));
        var session = harness.as(TestSessions.member(STATION));

        var report = harness.request(client -> client.get(PREFIX + "/finance/holders/4/year/2025/report", session));
        var holders = json(harness.request(client -> client.get(PREFIX + "/finance/holder-reports", session)));

        assertTrue(String.valueOf(report.headers().get("Content-Type")).contains("application/pdf"));
        assertTrue(String.valueOf(report.headers().get("Content-Disposition")).contains("Jahresbericht_2025.pdf"));
        assertEquals(4, holders.get(0).get("id").asInt());
    }

    private static FinanceYearState state() {
        return new FinanceYearState(
                2025,
                LocalDate.of(2025, 1, 1),
                LocalDate.of(2026, 1, 1),
                true,
                true,
                Instant.EPOCH,
                "Kai Kasse",
                15_000L,
                15_000,
                0,
                null,
                false,
                List.of());
    }

    private static ReadableAccount readable() {
        return new ReadableAccount(
                new FinanceAccount(
                        3, STATION, 1, "Kasse", AccountKind.CASH, null, null, null, false, false, Instant.EPOCH),
                AccountAccess.BOOKKEEPER);
    }
}
