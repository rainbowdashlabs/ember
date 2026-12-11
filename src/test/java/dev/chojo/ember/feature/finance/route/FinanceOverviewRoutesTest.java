/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.route;

import dev.chojo.ember.api.RouteHarness;
import dev.chojo.ember.api.TestSessions;
import dev.chojo.ember.api.refusal.PageRefusal;
import dev.chojo.ember.feature.finance.entity.BudgetSide;
import dev.chojo.ember.feature.finance.entity.FinanceOverview;
import dev.chojo.ember.feature.finance.entity.FinanceOverview.FinanceOverviewInvoices;
import dev.chojo.ember.feature.finance.entity.FinanceOverview.FinancePublicBudget;
import dev.chojo.ember.feature.finance.service.FinanceOverviewService;
import dev.chojo.ember.feature.page.service.PublicSiteService;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static dev.chojo.ember.api.RouteHarness.PREFIX;
import static dev.chojo.ember.api.RouteHarness.json;
import static dev.chojo.ember.api.RouteHarness.refusalOf;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** The overview is read by every member; the public budget list follows the station's public pages. */
class FinanceOverviewRoutesTest {
    private static final int STATION = 9;

    private final FinanceOverviewService overview = mock(FinanceOverviewService.class);
    private final PublicSiteService site = mock(PublicSiteService.class);
    private final RouteHarness harness = RouteHarness.serving(new FinanceOverviewRoutes(overview, site));

    /** Every member reads their overview. */
    @Test
    void everyMemberReadsTheirOverview() {
        when(overview.overview(any()))
                .thenReturn(new FinanceOverview(
                        2026,
                        LocalDate.of(2026, 1, 1),
                        LocalDate.of(2027, 1, 1),
                        List.of(),
                        new FinanceOverviewInvoices(0, 0, 0, List.of()),
                        new FinanceOverview.FinanceOverviewReimbursements(0, 0, List.of()),
                        new FinanceOverview.FinanceOverviewReimbursements(0, 0, List.of()),
                        new FinanceOverview.FinanceOverviewDues(0, 0, List.of()),
                        List.of(),
                        List.of(),
                        true));
        var session = harness.as(TestSessions.member(STATION));

        var read = json(harness.request(client -> client.get(PREFIX + "/finance/overview", session)));

        assertEquals(2026, read.get("year").asInt());
        assertEquals(true, read.get("ownBank").asBoolean());
    }

    /** The public budget list answers for a station with open pages and is refused for one with closed pages. */
    @Test
    void publicBudgetsFollowThePublicPages() {
        when(site.openStation("wache")).thenReturn(3);
        when(site.openStation("closed")).thenThrow(PageRefusal.PUBLIC_PAGES_SWITCHED_OFF.raise());
        when(overview.publicBudgets(3))
                .thenReturn(List.of(new FinancePublicBudget(
                        "Ausrüstung",
                        "",
                        new BudgetSide(1000, 0, 1000, 400L, 600L),
                        new BudgetSide(0, 0, 0, 0L, 0L),
                        LocalDate.of(2026, 1, 1),
                        LocalDate.of(2027, 1, 1))));

        harness.run((server, client) -> {
            var listed = json(client.get(PREFIX + "/public/pages/wache/finance-budgets"));
            assertEquals("Ausrüstung", listed.get(0).path("categoryName").asString());
            assertEquals(600, listed.get(0).path("spending").path("leftCents").asLong());
            assertEquals(
                    PageRefusal.PUBLIC_PAGES_SWITCHED_OFF,
                    refusalOf(client.get(PREFIX + "/public/pages/closed/finance-budgets")));
        });
    }
}
