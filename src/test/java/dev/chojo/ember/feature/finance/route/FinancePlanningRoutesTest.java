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
import dev.chojo.ember.feature.finance.entity.BudgetInterval;
import dev.chojo.ember.feature.finance.entity.BudgetPeriod;
import dev.chojo.ember.feature.finance.entity.BudgetView;
import dev.chojo.ember.feature.finance.entity.BudgetVisibility;
import dev.chojo.ember.feature.finance.entity.CategoryDirection;
import dev.chojo.ember.feature.finance.entity.FinanceBudget;
import dev.chojo.ember.feature.finance.entity.FinanceCategory;
import dev.chojo.ember.feature.finance.entity.FinanceSettings;
import dev.chojo.ember.feature.finance.entity.FinancialYear;
import dev.chojo.ember.feature.finance.service.FinanceBudgetService;
import dev.chojo.ember.feature.finance.service.FinanceCategoryService;
import dev.chojo.ember.feature.restriction.RestrictionAudience;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static dev.chojo.ember.api.RouteHarness.PREFIX;
import static dev.chojo.ember.api.RouteHarness.json;
import static dev.chojo.ember.api.RouteHarness.refusalOf;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Planning is read by every member and changed with the finance permission. */
class FinancePlanningRoutesTest {
    private static final int STATION = 9;

    private final FinanceCategoryService categories = mock(FinanceCategoryService.class);
    private final FinanceBudgetService budgets = mock(FinanceBudgetService.class);
    private final RouteHarness harness = RouteHarness.serving(new FinancePlanningRoutes(categories, budgets));

    /** Every member reads the settings with the financial year today falls in. */
    @Test
    void everyMemberReadsTheSettings() {
        var settings = new FinanceSettings(7, BudgetVisibility.ACCOUNT_READERS);
        when(categories.settings(STATION)).thenReturn(settings);
        when(categories.currentYear(STATION, settings))
                .thenReturn(new FinancialYear(2026, LocalDate.of(2026, 7, 1), LocalDate.of(2027, 7, 1)));
        var session = harness.as(TestSessions.member(STATION));

        var read = json(harness.request(client -> client.get(PREFIX + "/finance/settings", session)));

        assertEquals(7, read.get("yearStartMonth").asInt());
        assertEquals(2026, read.get("currentYear").asInt());
        assertEquals("2026-07-01", read.get("currentStart").asText());
    }

    /** Changing the year start needs the finance permission. */
    @Test
    void changingTheYearStartNeedsThePermission() {
        var session = harness.as(TestSessions.member(STATION));

        var refused = harness.request(client ->
                client.put(PREFIX + "/finance/settings", RouteHarness.body("{\"yearStartMonth\":7}"), session));

        assertEquals(403, refused.code());
        verify(categories, never()).saveSettings(anyInt(), anyInt(), any());
    }

    /** Every member asks for the budgets they read, each answered with what it holds today. */
    @Test
    void budgetsAreListedWithWhatTheyHold() {
        var budget = budget(1, STATION);
        when(budgets.budgets(any()))
                .thenReturn(List.of(new BudgetView(
                        budget,
                        null,
                        new BudgetPeriod(budget.startsOn(), LocalDate.of(2027, 1, 1)),
                        100,
                        400,
                        150L,
                        250L,
                        RestrictionAudience.empty(),
                        false,
                        false)));
        var session = harness.as(TestSessions.member(STATION));

        var listed = json(harness.request(client -> client.get(PREFIX + "/finance/budgets", session)));

        assertEquals(500, listed.get(0).get("budget").get("amountCents").asLong());
        assertEquals(400, listed.get(0).get("freeCents").asLong());
        assertEquals(150, listed.get(0).get("usedCents").asLong());
        assertEquals(250, listed.get(0).get("leftCents").asLong());
        assertEquals("YEARLY", listed.get(0).get("budget").get("repeatInterval").asText());
    }

    /** Changing categories needs the finance permission; budgets are decided by the service. */
    @Test
    void categoriesAreChangedWithThePermissionOnly() {
        var session = harness.as(TestSessions.member(STATION));
        String category = "{\"name\":\"Gear\",\"direction\":\"EXPENSE\"}";

        assertEquals(
                403,
                harness.request(client ->
                                client.post(PREFIX + "/finance/categories", RouteHarness.body(category), session))
                        .code());
        assertEquals(
                403,
                harness.request(client ->
                                client.put(PREFIX + "/finance/categories/2", RouteHarness.body(category), session))
                        .code());
        assertEquals(
                403,
                harness.request(client -> client.delete(PREFIX + "/finance/categories/2", null, session))
                        .code());
        verify(categories, never()).create(anyInt(), any());
    }

    /** A category of another station is neither changed, archived nor removed. */
    @Test
    void aCategoryOfAnotherStationIsNotHere() {
        when(categories.findCategory(2))
                .thenReturn(Optional.of(
                        new FinanceCategory(2, STATION + 1, null, "Fremd", CategoryDirection.EXPENSE, false)));
        var session = harness.as(TestSessions.member(STATION, StationPermission.FINANCE_MANAGER));
        String category = "{\"name\":\"Gear\",\"direction\":\"EXPENSE\"}";

        var changed = harness.request(
                client -> client.put(PREFIX + "/finance/categories/2", RouteHarness.body(category), session));
        var archived = harness.request(client -> client.put(
                PREFIX + "/finance/categories/2/archived", RouteHarness.body("{\"archived\":true}"), session));
        var removed = harness.request(client -> client.delete(PREFIX + "/finance/categories/2", null, session));

        assertEquals(GeneralRefusal.NOT_HERE_OR_NOT_YOURS, refusalOf(changed));
        assertEquals(GeneralRefusal.NOT_HERE_OR_NOT_YOURS, refusalOf(archived));
        assertEquals(GeneralRefusal.NOT_HERE_OR_NOT_YOURS, refusalOf(removed));
        verify(categories, never()).update(any(), any());
        verify(categories, never()).setArchived(anyInt(), anyBoolean());
        verify(categories, never()).delete(any());
    }

    /** Every member may ask to set a budget aside; the service refuses who neither manages nor owns. */
    @Test
    void aBudgetRefusalFromTheServiceReachesTheCaller() {
        when(budgets.create(any(), any())).thenThrow(FinanceRefusal.BUDGET_NOT_YOURS.raise());
        var session = harness.as(TestSessions.member(STATION));
        String budget =
                "{\"categoryId\":2,\"amountCents\":1,\"startsOn\":\"2026-01-01\",\"repeatInterval\":\"YEARLY\"}";

        var refused =
                harness.request(client -> client.post(PREFIX + "/finance/budgets", RouteHarness.body(budget), session));

        assertEquals(FinanceRefusal.BUDGET_NOT_YOURS, refusalOf(refused));
    }

    /** A budget of another station answers as not being there and is neither changed nor removed. */
    @Test
    void aBudgetOfAnotherStationIsNotHere() {
        when(budgets.findBudget(4)).thenReturn(Optional.of(budget(4, STATION + 1)));
        var session = harness.as(TestSessions.member(STATION, StationPermission.FINANCE_MANAGER));
        String budget =
                "{\"categoryId\":2,\"amountCents\":1,\"startsOn\":\"2026-01-01\",\"repeatInterval\":\"YEARLY\"}";

        var changed = harness.request(
                client -> client.put(PREFIX + "/finance/budgets/4", RouteHarness.body(budget), session));
        var removed = harness.request(client -> client.delete(PREFIX + "/finance/budgets/4", null, session));

        assertEquals(GeneralRefusal.NOT_HERE_OR_NOT_YOURS, refusalOf(changed));
        assertEquals(GeneralRefusal.NOT_HERE_OR_NOT_YOURS, refusalOf(removed));
        verify(budgets, never()).update(any(), any(), any());
        verify(budgets, never()).delete(any(), any());
    }

    private static FinanceBudget budget(int id, int stationId) {
        return new FinanceBudget(
                id, stationId, 2, null, null, "", 500, LocalDate.of(2026, 1, 1), null, BudgetInterval.YEARLY);
    }
}
