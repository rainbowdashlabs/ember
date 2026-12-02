/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Which period of a budget a day falls in. */
class FinanceBudgetTest {

    /** A one-time budget runs from its start to its use-by date, both included. */
    @Test
    void aOneTimeBudgetRunsUntilItsUseByDate() {
        var budget = budget(LocalDate.of(2026, 3, 1), LocalDate.of(2026, 6, 30), null);

        assertTrue(budget.periodOn(LocalDate.of(2026, 2, 28)).isEmpty());
        assertEquals(
                new BudgetPeriod(LocalDate.of(2026, 3, 1), LocalDate.of(2026, 7, 1)),
                budget.periodOn(LocalDate.of(2026, 6, 30)).orElseThrow());
        assertTrue(budget.periodOn(LocalDate.of(2026, 7, 1)).isEmpty());
    }

    /** A quarterly budget is topped up every three months from its start, and its last period stops at its end. */
    @Test
    void aRecurringBudgetIsToppedUpEveryPeriod() {
        var budget = budget(LocalDate.of(2026, 1, 15), LocalDate.of(2026, 8, 31), BudgetInterval.QUARTERLY);

        assertEquals(
                new BudgetPeriod(LocalDate.of(2026, 1, 15), LocalDate.of(2026, 4, 15)),
                budget.periodOn(LocalDate.of(2026, 4, 14)).orElseThrow());
        assertEquals(
                new BudgetPeriod(LocalDate.of(2026, 4, 15), LocalDate.of(2026, 7, 15)),
                budget.periodOn(LocalDate.of(2026, 4, 15)).orElseThrow());
        assertEquals(
                new BudgetPeriod(LocalDate.of(2026, 7, 15), LocalDate.of(2026, 9, 1)),
                budget.periodOn(LocalDate.of(2026, 8, 1)).orElseThrow());
        assertTrue(budget.periodOn(LocalDate.of(2026, 9, 1)).isEmpty());
    }

    /** A monthly budget starting on the 31st keeps counting from its start, not from the shortened month. */
    @Test
    void aMonthlyBudgetFromTheEndOfAMonthKeepsItsDay() {
        var budget = budget(LocalDate.of(2026, 1, 31), null, BudgetInterval.MONTHLY);

        assertEquals(
                new BudgetPeriod(LocalDate.of(2026, 2, 28), LocalDate.of(2026, 3, 31)),
                budget.periodOn(LocalDate.of(2026, 3, 1)).orElseThrow());
        assertEquals(
                LocalDate.of(2026, 3, 31),
                budget.periodOn(LocalDate.of(2026, 3, 31)).orElseThrow().start());
    }

    private static FinanceBudget budget(LocalDate start, LocalDate end, BudgetInterval interval) {
        return new FinanceBudget(1, 1, 1, null, null, "", 100, start, end, interval);
    }
}
