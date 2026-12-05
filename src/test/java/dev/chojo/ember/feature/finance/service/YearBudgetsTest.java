/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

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
     * A frame of the account and the year counts the spending of its category and the categories below it, its
     * parts included, net of refunds; transfers, other accounts' frames and other years stay out.
     */
    @Test
    void aFrameCountsItsCategoryAndBelow() {
        var frame = budget(1, GEAR, ACCOUNT, null, 2025, 12_000, 0);
        var elsewhere = budget(2, GEAR, 99, null, 2025, 1_000, 0);
        var part = budget(3, BOOTS, ACCOUNT, 1, 2025, 2_400, 0);
        var nextYear = budget(5, GEAR, ACCOUNT, null, 2026, 5_000, 0);
        var bookings = List.of(
                booking(GEAR, -3_000, LocalDate.of(2025, 3, 1), null),
                booking(BOOTS, -500, LocalDate.of(2025, 4, 1), null),
                booking(GEAR, 400, LocalDate.of(2025, 5, 1), null),
                booking(null, -9_000, LocalDate.of(2025, 6, 1), UUID.randomUUID()));

        var lines = YearBudgets.of(ACCOUNT, YEAR, List.of(frame, elsewhere, part, nextYear), CATEGORIES, bookings);

        assertEquals(1, lines.size());
        assertEquals(12_000, lines.getFirst().budget().spendingCents());
        assertEquals(new BudgetUsage.Use(3_100, 0), lines.getFirst().used());
    }

    /** An income frame counts what came in. */
    @Test
    void anIncomeFrameCountsWhatCameIn() {
        var dues = budget(1, DUES, ACCOUNT, null, 2025, 0, 5_000);
        var bookings = List.of(booking(DUES, 4_200, LocalDate.of(2025, 4, 1), null));

        var lines = YearBudgets.of(ACCOUNT, YEAR, List.of(dues), CATEGORIES, bookings);

        assertEquals(new BudgetUsage.Use(0, 4_200), lines.getFirst().used());
    }

    /** Of two frames on the account a booking counts for one only, the one set aside first. */
    @Test
    void aBookingCountsForOneOfTwoFrames() {
        var first = budget(1, GEAR, ACCOUNT, null, 2025, 10_000, 0);
        var second = budget(4, GEAR, ACCOUNT, null, 2025, 3_000, 0);
        var bookings = List.of(booking(GEAR, -2_500, LocalDate.of(2025, 5, 1), null));

        var lines = YearBudgets.of(ACCOUNT, YEAR, List.of(first, second), CATEGORIES, bookings);

        assertEquals(2, lines.size());
        assertEquals(new BudgetUsage.Use(2_500, 0), lines.get(0).used());
        assertEquals(BudgetUsage.Use.NONE, lines.get(1).used());
    }

    /** A budget for the whole station has no line in the report of one account. */
    @Test
    void aStationWideBudgetStaysOut() {
        var station = budget(1, GEAR, null, null, 2025, 10_000, 0);
        var bookings = List.of(booking(GEAR, -2_500, LocalDate.of(2025, 5, 1), null));

        assertTrue(YearBudgets.of(ACCOUNT, YEAR, List.of(station), CATEGORIES, bookings)
                .isEmpty());
    }

    private static FinanceBudget budget(
            int id,
            FinanceCategory category,
            @Nullable Integer accountId,
            @Nullable Integer parentId,
            int year,
            long spending,
            long income) {
        return new FinanceBudget(id, 1, category.id(), accountId, null, parentId, "", year, spending, income);
    }

    private static FinanceBooking booking(
            @Nullable FinanceCategory category, long amount, LocalDate day, @Nullable UUID transferId) {
        return new FinanceBooking(
                0,
                1,
                ACCOUNT,
                null,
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
