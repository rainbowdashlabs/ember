/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.feature.finance.entity.FinanceBooking;
import dev.chojo.ember.feature.finance.entity.FinanceBudget;
import dev.chojo.ember.feature.finance.entity.FinanceCategory;
import dev.chojo.ember.feature.finance.entity.FinancialYear;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * The budgets of one account set against one financial year, for the year report.
 *
 * <p>Only the frames of the year kept for the account itself are listed, the top-level budgets, the way every
 * total counts frames only; a budget for the whole station spans every account and has no place in the report of
 * one.
 *
 * <p>What a frame used is decided booking by booking, as everywhere else: each booking belongs to the one budget
 * {@link BudgetUsage#budgetOf} picks for it, and counts for the frame at the top of that budget's tree, on the
 * side the category of that budget counts it on, as the budget plan does. Transfers count against no budget.
 */
final class YearBudgets {
    private YearBudgets() {}

    /**
     * One budget set against the year.
     *
     * @param budget the budget, with what it plans on either side
     * @param used   what the account's bookings took from it within the year
     */
    record Line(FinanceBudget budget, BudgetUsage.Use used) {}

    /**
     * The frames of an account set against a financial year.
     *
     * @param accountId  the account
     * @param year       the financial year
     * @param budgets    every budget of the station, parts included, since a part that takes a booking passes it
     *                   on to its frame
     * @param categories every category of the station by id
     * @param bookings   the account's bookings of the year
     * @return one line per frame of the account in the year, in the given order
     */
    static List<Line> of(
            int accountId,
            FinancialYear year,
            Collection<FinanceBudget> budgets,
            Map<Integer, FinanceCategory> categories,
            Collection<FinanceBooking> bookings) {
        var usage = new BudgetUsage(budgets, categories);
        var byId = new HashMap<Integer, FinanceBudget>();
        budgets.forEach(budget -> byId.put(budget.id(), budget));
        var used = new HashMap<Integer, BudgetUsage.Use>();
        for (var booking : bookings) {
            var taker = usage.budgetOf(booking).orElse(null);
            if (taker == null) continue;
            var frame = frameOf(taker, byId);
            if (!isFrameOf(frame, accountId, year)) continue;
            used.merge(frame.id(), usage.useOf(taker, booking), BudgetUsage.Use::plus);
        }
        var lines = new ArrayList<Line>();
        for (var budget : budgets) {
            if (budget.parentId() != null || !isFrameOf(budget, accountId, year)) continue;
            lines.add(new Line(budget, used.getOrDefault(budget.id(), BudgetUsage.Use.NONE)));
        }
        return lines;
    }

    private static boolean isFrameOf(FinanceBudget budget, int accountId, FinancialYear year) {
        return budget.year() == year.year() && Objects.equals(budget.accountId(), accountId);
    }

    /** The top-level budget a budget belongs to, itself for a frame. */
    private static FinanceBudget frameOf(FinanceBudget budget, Map<Integer, FinanceBudget> byId) {
        FinanceBudget current = budget;
        for (int steps = 0; steps <= byId.size(); steps++) {
            Integer parentId = current.parentId();
            @Nullable FinanceBudget parent = parentId == null ? null : byId.get(parentId);
            if (parent == null) return current;
            current = parent;
        }
        return current;
    }
}
