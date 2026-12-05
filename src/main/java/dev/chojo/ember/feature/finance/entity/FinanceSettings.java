/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import java.time.LocalDate;

/**
 * How a station keeps its finances.
 *
 * @param yearStartMonth   the month its financial year starts in, 1 for January
 * @param budgetVisibility who sees its budgets
 */
public record FinanceSettings(int yearStartMonth, BudgetVisibility budgetVisibility) {
    /**
     * The settings of a station that never changed them: the financial year is the calendar year, and the
     * budgets are seen by the people who read an account.
     */
    public static final FinanceSettings DEFAULTS = new FinanceSettings(1, BudgetVisibility.ACCOUNT_READERS);

    /**
     * The financial year a day falls in.
     *
     * @param day the day
     * @return the year, named after the calendar year it starts in
     */
    public FinancialYear yearOf(LocalDate day) {
        int startYear = day.getMonthValue() >= yearStartMonth ? day.getYear() : day.getYear() - 1;
        return yearNamed(startYear);
    }

    /**
     * The financial year with a name.
     *
     * @param year the calendar year it starts in
     * @return the year with its first and its following day
     */
    public FinancialYear yearNamed(int year) {
        var start = LocalDate.of(year, yearStartMonth, 1);
        return new FinancialYear(year, start, start.plusYears(1));
    }
}
