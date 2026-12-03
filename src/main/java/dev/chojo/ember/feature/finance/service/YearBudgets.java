/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.feature.finance.entity.BudgetPeriod;
import dev.chojo.ember.feature.finance.entity.FinanceBooking;
import dev.chojo.ember.feature.finance.entity.FinanceBudget;
import dev.chojo.ember.feature.finance.entity.FinanceCategory;
import dev.chojo.ember.feature.finance.entity.FinancialYear;
import org.jspecify.annotations.Nullable;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * The budgets of one account set against one financial year, for the year report.
 *
 * <p>Only the frames kept for the account itself are listed, the top-level budgets, the way every total counts
 * frames only; a budget for the whole station spans every account and has no place in the report of one. A
 * frame's plan for the year is its amount for every period starting within the year.
 *
 * <p>What a frame used is decided booking by booking, as everywhere else: each booking belongs to the one budget
 * {@link BudgetUsage#budgetOf} picks for it, and counts for the frame at the top of that budget's tree, when that
 * frame is one of the account's and the booking falls within one of its periods starting in the year. Of two
 * overlapping frames a booking therefore counts for one only. A frame on income counts what came in, any other
 * what went out, each net of what went the other way. Transfers count against no budget.
 */
final class YearBudgets {
    private YearBudgets() {}

    /**
     * One budget set against the year.
     *
     * @param budget       the budget
     * @param plannedCents its amount for the periods starting within the year
     * @param usedCents    what the account's bookings took within those periods
     */
    record Line(FinanceBudget budget, long plannedCents, long usedCents) {}

    /**
     * The frames of an account set against a financial year.
     *
     * @param accountId  the account
     * @param year       the financial year
     * @param budgets    every budget of the station, parts included, since a part that takes a booking passes it
     *                   on to its frame
     * @param categories every category of the station by id
     * @param bookings   the account's bookings of the year
     * @return one line per frame of the account with a period starting within the year, in the given order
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
        var periodsByFrame = new HashMap<Integer, List<BudgetPeriod>>();
        for (var budget : budgets) {
            if (budget.parentId() != null || !Objects.equals(budget.accountId(), accountId)) continue;
            var periods = periodsStartingIn(budget, year);
            if (!periods.isEmpty()) periodsByFrame.put(budget.id(), periods);
        }
        var used = new HashMap<Integer, Long>();
        for (var booking : bookings) {
            var frame =
                    usage.budgetOf(booking).map(budget -> frameOf(budget, byId)).orElse(null);
            if (frame == null) continue;
            var periods = periodsByFrame.get(frame.id());
            if (periods == null || !withinAny(periods, booking.bookedOn())) continue;
            long amount = usage.takesIncome(frame) ? booking.amountCents() : -booking.amountCents();
            used.merge(frame.id(), amount, Long::sum);
        }
        var lines = new ArrayList<Line>();
        for (var budget : budgets) {
            var periods = periodsByFrame.get(budget.id());
            if (periods == null) continue;
            lines.add(new Line(budget, budget.amountCents() * periods.size(), used.getOrDefault(budget.id(), 0L)));
        }
        return lines;
    }

    /** The periods of a budget that start within the year, one for a one-time budget at most. */
    static List<BudgetPeriod> periodsStartingIn(FinanceBudget budget, FinancialYear year) {
        var periods = new ArrayList<BudgetPeriod>();
        LocalDate day = budget.startsOn().isBefore(year.start()) ? year.start() : budget.startsOn();
        while (day.isBefore(year.end())) {
            var period = budget.periodOn(day).orElse(null);
            if (period == null) break;
            if (year.contains(period.start()) && !periods.contains(period)) periods.add(period);
            day = period.end();
        }
        return periods;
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

    private static boolean withinAny(List<BudgetPeriod> periods, LocalDate day) {
        return periods.stream().anyMatch(period -> !day.isBefore(period.start()) && day.isBefore(period.end()));
    }
}
