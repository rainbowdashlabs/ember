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
import dev.chojo.ember.feature.finance.entity.BudgetSide;
import dev.chojo.ember.feature.finance.entity.BudgetView;
import dev.chojo.ember.feature.finance.entity.BudgetVisibility;
import dev.chojo.ember.feature.finance.entity.CategoryDirection;
import dev.chojo.ember.feature.finance.entity.FinanceBudget;
import dev.chojo.ember.feature.finance.entity.FinanceCategory;
import dev.chojo.ember.feature.finance.entity.FinanceSettings;
import dev.chojo.ember.feature.finance.entity.FinancialYear;
import dev.chojo.ember.feature.finance.service.FinanceAccessService;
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
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Planning is read by every member and changed with the finance permission. */
class FinancePlanningRoutesTest {
    private static final int STATION = 9;

    private final FinanceCategoryService categories = mock(FinanceCategoryService.class);
    private final FinanceBudgetService budgets = mock(FinanceBudgetService.class);
    private final RouteHarness harness =
            RouteHarness.serving(new FinancePlanningRoutes(categories, budgets, mock(FinanceAccessService.class)));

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

    /**
     * The budget some money counts against is asked for with its account, category and day, and the fund where one
     * is named; a fund that is no number is refused before the service is asked.
     */
    @Test
    void theBudgetMatchTakesAccountFundCategoryAndDay() {
        when(budgets.budgetFor(any(), eq(3), eq(null), eq(5), eq(LocalDate.of(2026, 6, 1))))
                .thenReturn(Optional.of(new FinanceBudgetService.BudgetMatch(11, null, "Ausrüstung", 2026)));
        when(budgets.budgetFor(any(), eq(3), eq(8), eq(5), eq(LocalDate.of(2026, 6, 1))))
                .thenReturn(Optional.of(new FinanceBudgetService.BudgetMatch(12, null, "Ausrüstung", 2026)));
        var session = harness.as(TestSessions.member(STATION));

        var found = json(harness.request(client ->
                client.get(PREFIX + "/finance/budgets/match?accountId=3&categoryId=5&day=2026-06-01", session)));
        var none = json(harness.request(client ->
                client.get(PREFIX + "/finance/budgets/match?accountId=3&categoryId=6&day=2026-06-01", session)));
        var ofFund = json(harness.request(client -> client.get(
                PREFIX + "/finance/budgets/match?accountId=3&fundId=8&categoryId=5&day=2026-06-01", session)));
        var malformed = harness.request(client -> client.get(
                PREFIX + "/finance/budgets/match?accountId=3&fundId=acht&categoryId=5&day=2026-06-01", session));

        assertEquals(11, found.get("budget").get("budgetId").asInt());
        assertTrue(none.get("budget").isNull());
        assertEquals(12, ofFund.get("budget").get("budgetId").asInt());
        assertEquals(FinanceRefusal.FUND_NOT_HERE, refusalOf(malformed));
    }

    /** A day that is no date is refused as no financial year. */
    @Test
    void aBudgetMatchNeedsADay() {
        var session = harness.as(TestSessions.member(STATION));

        var refused = harness.request(
                client -> client.get(PREFIX + "/finance/budgets/match?accountId=3&categoryId=5&day=morgen", session));

        assertEquals(FinanceRefusal.FINANCIAL_YEAR_INVALID, refusalOf(refused));
    }

    /** Changing the year start needs the finance permission. */
    @Test
    void changingTheYearStartNeedsThePermission() {
        var session = harness.as(TestSessions.member(STATION));

        var refused = harness.request(client ->
                client.put(PREFIX + "/finance/settings", RouteHarness.body("{\"yearStartMonth\":7}"), session));

        assertEquals(403, refused.code());
        verify(categories, never()).saveSettings(anyInt(), anyInt(), any(), any());
    }

    /** The finance manager sets the profile fields addresses are read from, and the answer shows them in order. */
    @Test
    void theAddressFieldsAreSetWithTheSettings() {
        var saved = new FinanceSettings(1, BudgetVisibility.ACCOUNT_READERS, List.of(5, 3));
        when(categories.saveSettings(STATION, 1, null, List.of(5, 3))).thenReturn(saved);
        when(categories.currentYear(STATION, saved))
                .thenReturn(new FinancialYear(2026, LocalDate.of(2026, 1, 1), LocalDate.of(2027, 1, 1)));
        var session = harness.as(TestSessions.member(STATION, StationPermission.FINANCE_MANAGER));

        var read = json(harness.request(client -> client.put(
                PREFIX + "/finance/settings",
                RouteHarness.body("{\"yearStartMonth\":1,\"addressFieldIds\":[5,3]}"),
                session)));

        assertEquals(5, read.get("addressFieldIds").get(0).asInt());
        assertEquals(3, read.get("addressFieldIds").get(1).asInt());
    }

    /** Every member asks for the budgets they read, each answered with its year and what it holds on either side. */
    @Test
    void budgetsAreListedWithWhatTheyHold() {
        var budget = budget(1, STATION);
        when(budgets.budgets(any(), any()))
                .thenReturn(List.of(new BudgetView(
                        budget,
                        null,
                        new FinancialYear(2026, LocalDate.of(2026, 1, 1), LocalDate.of(2027, 1, 1)),
                        new BudgetSide(500, 100, 400, 150L, 250L),
                        new BudgetSide(300, 0, 300, 120L, 180L),
                        RestrictionAudience.empty(),
                        false,
                        false)));
        var session = harness.as(TestSessions.member(STATION));

        var listed = json(harness.request(client -> client.get(PREFIX + "/finance/budgets?year=2026", session)));
        var refused = harness.request(client -> client.get(PREFIX + "/finance/budgets?year=zwei", session));

        verify(budgets).budgets(any(), eq(2026));
        assertEquals(FinanceRefusal.FINANCIAL_YEAR_INVALID, refusalOf(refused));

        assertEquals(500, listed.get(0).get("budget").get("spendingCents").asLong());
        assertEquals(2026, listed.get(0).get("budget").get("year").asInt());
        assertEquals(400, listed.get(0).get("spending").get("freeCents").asLong());
        assertEquals(150, listed.get(0).get("spending").get("usedCents").asLong());
        assertEquals(180, listed.get(0).get("income").get("leftCents").asLong());
        assertEquals("2026-01-01", listed.get(0).get("year").get("start").asText());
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
        verify(categories, never()).update(any(), any(), any());
        verify(categories, never()).setArchived(anyInt(), anyBoolean());
        verify(categories, never()).delete(any());
    }

    /** Every member may ask to set a budget aside; the service refuses who neither manages nor owns. */
    @Test
    void aBudgetRefusalFromTheServiceReachesTheCaller() {
        when(budgets.create(any(), any())).thenThrow(FinanceRefusal.BUDGET_NOT_YOURS.raise());
        var session = harness.as(TestSessions.member(STATION));
        String budget = "{\"categoryId\":2,\"year\":2026,\"spendingCents\":1,\"incomeCents\":0}";

        var refused =
                harness.request(client -> client.post(PREFIX + "/finance/budgets", RouteHarness.body(budget), session));

        assertEquals(FinanceRefusal.BUDGET_NOT_YOURS, refusalOf(refused));
    }

    /** A budget of another station answers as not being there and is neither changed nor removed. */
    @Test
    void aBudgetOfAnotherStationIsNotHere() {
        when(budgets.findBudget(4)).thenReturn(Optional.of(budget(4, STATION + 1)));
        var session = harness.as(TestSessions.member(STATION, StationPermission.FINANCE_MANAGER));
        String budget = "{\"categoryId\":2,\"year\":2026,\"spendingCents\":1,\"incomeCents\":0}";

        var changed = harness.request(
                client -> client.put(PREFIX + "/finance/budgets/4", RouteHarness.body(budget), session));
        var removed = harness.request(client -> client.delete(PREFIX + "/finance/budgets/4", null, session));

        assertEquals(GeneralRefusal.NOT_HERE_OR_NOT_YOURS, refusalOf(changed));
        assertEquals(GeneralRefusal.NOT_HERE_OR_NOT_YOURS, refusalOf(removed));
        verify(budgets, never()).update(any(), any(), any());
        verify(budgets, never()).delete(any(), any());
    }

    /** Only whoever sets up the finances starts a year as a copy of the one before. */
    @Test
    void onlyAFinanceManagerCopiesAYear() {
        when(budgets.copyPreviousYear(any(), eq(2027))).thenReturn(List.of(budget(9, STATION)));
        var member = harness.as(TestSessions.member(STATION));
        var manager = harness.as(TestSessions.member(STATION, StationPermission.FINANCE_MANAGER));

        var refused = harness.request(client -> client.post(PREFIX + "/finance/budgets/years/2027/copy", null, member));
        var copied = harness.request(client -> client.post(PREFIX + "/finance/budgets/years/2027/copy", null, manager));

        assertEquals(403, refused.code());
        assertEquals(201, copied.code());
        verify(budgets).copyPreviousYear(any(), eq(2027));
    }

    private static FinanceBudget budget(int id, int stationId) {
        return new FinanceBudget(id, stationId, 2, null, null, null, "", 2026, 500, 300);
    }
}
