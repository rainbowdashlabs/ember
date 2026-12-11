/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Which days a budget covers, and what it plans on either side. */
class FinanceBudgetTest {

    /** A budget covers its financial year, placed by the month the station's year starts in. */
    @Test
    void aBudgetCoversItsFinancialYear() {
        var budget = budget(2026, 1000, 400);

        assertEquals(
                new FinancialYear(2026, LocalDate.of(2026, 1, 1), LocalDate.of(2027, 1, 1)),
                budget.yearIn(new FinanceSettings(1, BudgetVisibility.ACCOUNT_READERS)));
        assertEquals(
                new FinancialYear(2026, LocalDate.of(2026, 9, 1), LocalDate.of(2027, 9, 1)),
                budget.yearIn(new FinanceSettings(9, BudgetVisibility.ACCOUNT_READERS)));
    }

    /** Spending and income are planned apart. */
    @Test
    void aBudgetPlansEitherSide() {
        var budget = budget(2026, 1200, 800);

        assertEquals(1200, budget.plannedOn(BudgetSide.Kind.SPENDING));
        assertEquals(800, budget.plannedOn(BudgetSide.Kind.INCOME));
    }

    private static FinanceBudget budget(int year, long spending, long income) {
        return new FinanceBudget(1, 1, 1, null, null, null, "", year, spending, income);
    }
}
