/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.feature.finance.entity.BudgetInterval;
import dev.chojo.ember.feature.finance.entity.CategoryDirection;
import dev.chojo.ember.feature.finance.entity.FinanceBooking;
import dev.chojo.ember.feature.finance.entity.FinanceBudget;
import dev.chojo.ember.feature.finance.entity.FinanceCategory;
import dev.chojo.ember.feature.finance.entity.FinancialYear;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The budgets of an account set against one financial year for its report. */
class YearBudgetsTest {
    private static final int ACCOUNT = 7;
    private static final FinancialYear YEAR =
            new FinancialYear(2025, LocalDate.of(2025, 1, 1), LocalDate.of(2026, 1, 1));
    private static final FinanceCategory GEAR =
            new FinanceCategory(1, 1, null, "Gear", CategoryDirection.EXPENSE, false);
    private static final FinanceCategory BOOTS =
            new FinanceCategory(2, 1, 1, "Boots", CategoryDirection.EXPENSE, false);
    private static final FinanceCategory DUES =
            new FinanceCategory(3, 1, null, "Dues", CategoryDirection.INCOME, false);
    private static final Map<Integer, FinanceCategory> CATEGORIES = Map.of(1, GEAR, 2, BOOTS, 3, DUES);

    /**
     * A monthly budget plans twelve amounts for a year it runs through, and counts the spending of its category and
     * the categories below it, net of refunds; transfers and other accounts' budgets stay out.
     */
    @Test
    void aMonthlyBudgetPlansTwelveAmountsAndCountsItsCategoryAndBelow() {
        var monthly = budget(1, GEAR, ACCOUNT, null, 1_000, LocalDate.of(2024, 7, 1), null, BudgetInterval.MONTHLY);
        var elsewhere = budget(2, GEAR, 99, null, 1_000, LocalDate.of(2024, 7, 1), null, BudgetInterval.MONTHLY);
        var part = budget(3, BOOTS, ACCOUNT, 1, 200, LocalDate.of(2025, 1, 1), null, BudgetInterval.MONTHLY);
        var bookings = List.of(
                booking(GEAR, -3_000, LocalDate.of(2025, 3, 1), null),
                booking(BOOTS, -500, LocalDate.of(2025, 4, 1), null),
                booking(GEAR, 400, LocalDate.of(2025, 5, 1), null),
                booking(null, -9_000, LocalDate.of(2025, 6, 1), UUID.randomUUID()));

        var lines = YearBudgets.of(ACCOUNT, YEAR, List.of(monthly, elsewhere, part), CATEGORIES, bookings);

        assertEquals(1, lines.size());
        assertEquals(12_000, lines.getFirst().plannedCents());
        assertEquals(3_100, lines.getFirst().usedCents());
    }

    /**
     * A one-time budget counts in the year it starts in, an income budget counts what came in, and a budget that
     * starts no period within the year has no line.
     */
    @Test
    void aOneTimeBudgetCountsInTheYearItStarts() {
        var once = budget(1, DUES, ACCOUNT, null, 5_000, LocalDate.of(2025, 3, 1), LocalDate.of(2026, 2, 28), null);
        var later = budget(2, GEAR, ACCOUNT, null, 5_000, LocalDate.of(2026, 3, 1), LocalDate.of(2026, 12, 31), null);
        var bookings = List.of(booking(DUES, 4_200, LocalDate.of(2025, 4, 1), null));

        var lines = YearBudgets.of(ACCOUNT, YEAR, List.of(once, later), CATEGORIES, bookings);

        assertEquals(1, lines.size());
        assertEquals(5_000, lines.getFirst().plannedCents());
        assertEquals(4_200, lines.getFirst().usedCents());
    }

    /** Of two overlapping frames on the account a booking counts for one only, the one set aside first. */
    @Test
    void aBookingCountsForOneOfTwoOverlappingFrames() {
        var first = budget(1, GEAR, ACCOUNT, null, 10_000, LocalDate.of(2025, 1, 1), null, BudgetInterval.YEARLY);
        var second = budget(4, GEAR, ACCOUNT, null, 3_000, LocalDate.of(2025, 1, 1), null, BudgetInterval.YEARLY);
        var bookings = List.of(booking(GEAR, -2_500, LocalDate.of(2025, 5, 1), null));

        var lines = YearBudgets.of(ACCOUNT, YEAR, List.of(first, second), CATEGORIES, bookings);

        assertEquals(2, lines.size());
        assertEquals(2_500, lines.get(0).usedCents());
        assertEquals(0, lines.get(1).usedCents());
    }

    /** A budget for the whole station has no line in the report of one account. */
    @Test
    void aStationWideBudgetStaysOut() {
        var station = budget(1, GEAR, null, null, 10_000, LocalDate.of(2025, 1, 1), null, BudgetInterval.YEARLY);
        var bookings = List.of(booking(GEAR, -2_500, LocalDate.of(2025, 5, 1), null));

        assertTrue(YearBudgets.of(ACCOUNT, YEAR, List.of(station), CATEGORIES, bookings)
                .isEmpty());
    }

    private static FinanceBudget budget(
            int id,
            FinanceCategory category,
            @Nullable Integer accountId,
            @Nullable Integer parentId,
            long amount,
            LocalDate startsOn,
            @Nullable LocalDate endsOn,
            @Nullable BudgetInterval interval) {
        return new FinanceBudget(id, 1, category.id(), accountId, parentId, "", amount, startsOn, endsOn, interval);
    }

    private static FinanceBooking booking(
            @Nullable FinanceCategory category, long amount, LocalDate day, @Nullable UUID transferId) {
        return new FinanceBooking(
                0,
                1,
                ACCOUNT,
                day.getYear(),
                1,
                day,
                amount,
                category == null ? null : category.id(),
                null,
                null,
                "",
                "",
                transferId,
                null,
                Instant.EPOCH,
                Instant.EPOCH);
    }
}
