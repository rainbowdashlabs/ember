/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.feature.finance.entity.BudgetVisibility;
import dev.chojo.ember.feature.finance.entity.CategoryDirection;
import dev.chojo.ember.feature.finance.entity.FinanceBooking;
import dev.chojo.ember.feature.finance.entity.FinanceBudget;
import dev.chojo.ember.feature.finance.entity.FinanceCategory;
import dev.chojo.ember.feature.finance.entity.FinanceSettings;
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

/** Which budget a booking counts against, on which side, and what a budget used in its year. */
class BudgetUsageTest {
    private static final LocalDate TODAY = LocalDate.of(2026, 6, 15);
    private static final int YEAR = 2026;
    private static final int ACCOUNT = 7;
    private static final int OTHER_ACCOUNT = 8;
    private static final FinanceCategory GEAR =
            new FinanceCategory(1, 1, null, "Gear", CategoryDirection.EXPENSE, false);
    private static final FinanceCategory BOOTS =
            new FinanceCategory(2, 1, 1, "Boots", CategoryDirection.EXPENSE, false);
    private static final FinanceCategory DUES =
            new FinanceCategory(3, 1, null, "Dues", CategoryDirection.INCOME, false);
    private static final FinanceCategory CAMP = new FinanceCategory(4, 1, null, "Camp", CategoryDirection.BOTH, false);
    private static final Map<Integer, FinanceCategory> CATEGORIES = Map.of(1, GEAR, 2, BOOTS, 3, DUES, 4, CAMP);

    /** A booking on a child category counts against a part on that child, not against the frame. */
    @Test
    void aPartOnTheChildCategoryTakesTheBooking() {
        var frame = budget(10, GEAR, null, null, YEAR);
        var part = budget(11, BOOTS, null, frame.id(), YEAR);
        var usage = new BudgetUsage(List.of(frame, part), CATEGORIES);

        var used = usage.used(List.of(booking(BOOTS, -120, TODAY), booking(GEAR, -50, TODAY)));

        assertEquals(spent(120), used.get(part.id()));
        assertEquals(spent(50), used.get(frame.id()));
    }

    /** Without a part on the child category, the frame on its parent takes the booking. */
    @Test
    void theFrameOnTheParentCategoryTakesWhatNoPartFits() {
        var frame = budget(10, GEAR, null, null, YEAR);
        var usage = new BudgetUsage(List.of(frame), CATEGORIES);

        assertEquals(spent(80), usage.used(List.of(booking(BOOTS, -80, TODAY))).get(frame.id()));
    }

    /** A budget kept for the booking's account wins over a budget of the whole station at the same depth. */
    @Test
    void anAccountBudgetWinsOverAStationWideOne() {
        var stationWide = budget(10, GEAR, null, null, YEAR);
        var forAccount = budget(11, GEAR, ACCOUNT, null, YEAR);
        var forOther = budget(12, GEAR, OTHER_ACCOUNT, null, YEAR);
        var usage = new BudgetUsage(List.of(stationWide, forAccount, forOther), CATEGORIES);

        assertEquals(Map.of(forAccount.id(), spent(40)), usage.used(List.of(booking(GEAR, -40, TODAY))));
    }

    /**
     * A budget kept for one fund of a split account counts that fund's bookings only, and wins over a budget of the
     * whole account; a booking of another fund falls to the budget of the whole account.
     */
    @Test
    void aFundBudgetCountsItsFundOnly() {
        var wholeAccount = budget(10, GEAR, ACCOUNT, null, YEAR);
        var forFund = new FinanceBudget(11, 1, GEAR.id(), ACCOUNT, 7, null, "", YEAR, 1000, 1000);
        var usage = new BudgetUsage(List.of(wholeAccount, forFund), CATEGORIES);

        var used = usage.used(List.of(onFund(booking(GEAR, -30, TODAY), 7), onFund(booking(GEAR, -20, TODAY), 8)));

        assertEquals(Map.of(forFund.id(), spent(30), wholeAccount.id(), spent(20)), used);
    }

    private static FinanceBooking onFund(FinanceBooking booking, int fundId) {
        return new FinanceBooking(
                booking.id(),
                booking.stationId(),
                booking.accountId(),
                fundId,
                booking.year(),
                booking.number(),
                booking.bookedOn(),
                booking.amountCents(),
                booking.categoryId(),
                booking.counterpartyId(),
                booking.memberId(),
                booking.counterpartyName(),
                booking.purpose(),
                booking.transferId(),
                booking.createdBy(),
                booking.createdAt(),
                booking.updatedAt());
    }

    /** Two equal budgets fitting alike: the one set aside first takes the booking. */
    @Test
    void theLowestIdBreaksATie() {
        var first = budget(10, GEAR, null, null, YEAR);
        var second = budget(11, GEAR, null, null, YEAR);
        var usage = new BudgetUsage(List.of(second, first), CATEGORIES);

        assertEquals(Map.of(first.id(), spent(40)), usage.used(List.of(booking(GEAR, -40, TODAY))));
    }

    /**
     * On a category taking money one way, money going the other way nets: a refund lowers the spending, money paid
     * back lowers the income. On a category taking money both ways, money going out is spending and money coming
     * in is income, as with a camp its participants pay part of.
     */
    @Test
    void eachSideCountsItsOwnMoney() {
        var gear = budget(10, GEAR, null, null, YEAR);
        var dues = budget(11, DUES, null, null, YEAR);
        var camp = budget(12, CAMP, null, null, YEAR);
        var usage = new BudgetUsage(List.of(gear, dues, camp), CATEGORIES);

        var used = usage.used(List.of(
                booking(GEAR, -100, TODAY),
                booking(GEAR, 30, TODAY),
                booking(DUES, 300, TODAY),
                booking(DUES, -20, TODAY),
                booking(CAMP, -500, TODAY),
                booking(CAMP, 120, TODAY)));

        assertEquals(
                Map.of(
                        gear.id(),
                        spent(70),
                        dues.id(),
                        new BudgetUsage.Use(0, 280),
                        camp.id(),
                        new BudgetUsage.Use(500, 120)),
                used);
    }

    /** A booking counts against the budget of its own financial year only. */
    @Test
    void aBookingCountsInItsOwnYear() {
        var lastYear = budget(10, GEAR, null, null, YEAR - 1);
        var thisYear = budget(11, GEAR, null, null, YEAR);
        var usage = new BudgetUsage(List.of(lastYear, thisYear), CATEGORIES);

        var used = usage.used(List.of(
                booking(GEAR, -10, LocalDate.of(2025, 12, 31)),
                booking(GEAR, -20, TODAY),
                booking(GEAR, -40, LocalDate.of(2027, 1, 2))));

        assertEquals(Map.of(lastYear.id(), spent(10), thisYear.id(), spent(20)), used);
    }

    /** Transfers count against no budget. */
    @Test
    void transfersAreNotCounted() {
        var frame = budget(10, GEAR, null, null, YEAR);
        var usage = new BudgetUsage(List.of(frame), CATEGORIES);
        var transfer = new FinanceBooking(
                1,
                1,
                ACCOUNT,
                null,
                YEAR,
                1,
                TODAY,
                -100,
                GEAR.id(),
                null,
                null,
                "",
                "",
                UUID.randomUUID(),
                null,
                Instant.EPOCH,
                Instant.EPOCH);

        assertTrue(usage.used(List.of(transfer)).isEmpty());
        assertTrue(usage.budgetOf(transfer).isEmpty());
    }

    /** The bookings to read reach from the start of the earliest year to the end of the latest. */
    @Test
    void theSpanCoversTheYears() {
        var settings = new FinanceSettings(9, BudgetVisibility.ACCOUNT_READERS);

        assertEquals(
                new FinancialYear(2024, LocalDate.of(2024, 9, 1), LocalDate.of(2027, 9, 1)),
                BudgetUsage.spanOf(
                                List.of(budget(10, GEAR, null, null, 2026), budget(11, GEAR, null, null, 2024)),
                                settings)
                        .orElseThrow());
        assertTrue(BudgetUsage.spanOf(List.of(), settings).isEmpty());
    }

    private static BudgetUsage.Use spent(long cents) {
        return new BudgetUsage.Use(cents, 0);
    }

    private static FinanceBudget budget(
            int id, FinanceCategory category, @Nullable Integer accountId, @Nullable Integer parentId, int year) {
        return new FinanceBudget(id, 1, category.id(), accountId, null, parentId, "", year, 1000, 1000);
    }

    private static FinanceBooking booking(FinanceCategory category, long amount, LocalDate day) {
        return new FinanceBooking(
                0,
                1,
                ACCOUNT,
                null,
                day.getYear(),
                1,
                day,
                amount,
                category.id(),
                null,
                null,
                "",
                "",
                null,
                null,
                Instant.EPOCH,
                Instant.EPOCH);
    }
}
