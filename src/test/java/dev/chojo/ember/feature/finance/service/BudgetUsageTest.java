/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.feature.finance.entity.BudgetInterval;
import dev.chojo.ember.feature.finance.entity.BudgetPeriod;
import dev.chojo.ember.feature.finance.entity.CategoryDirection;
import dev.chojo.ember.feature.finance.entity.FinanceBooking;
import dev.chojo.ember.feature.finance.entity.FinanceBudget;
import dev.chojo.ember.feature.finance.entity.FinanceCategory;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Which budget a booking counts against, and what a budget used in its running period. */
class BudgetUsageTest {
    private static final LocalDate TODAY = LocalDate.of(2026, 6, 15);
    private static final LocalDate YEAR_START = LocalDate.of(2026, 1, 1);
    private static final int ACCOUNT = 7;
    private static final int OTHER_ACCOUNT = 8;
    private static final FinanceCategory GEAR =
            new FinanceCategory(1, 1, null, "Gear", CategoryDirection.EXPENSE, false);
    private static final FinanceCategory BOOTS =
            new FinanceCategory(2, 1, 1, "Boots", CategoryDirection.EXPENSE, false);
    private static final FinanceCategory DUES =
            new FinanceCategory(3, 1, null, "Dues", CategoryDirection.INCOME, false);
    private static final FinanceCategory FESTIVAL =
            new FinanceCategory(4, 1, null, "Festival", CategoryDirection.BOTH, false);
    private static final Map<Integer, FinanceCategory> CATEGORIES = Map.of(1, GEAR, 2, BOOTS, 3, DUES, 4, FESTIVAL);

    /** A booking on a child category counts against a part on that child, not against the frame. */
    @Test
    void aPartOnTheChildCategoryTakesTheBooking() {
        var frame = yearly(10, GEAR, null, null, 1000);
        var part = yearly(11, BOOTS, null, frame.id(), 300);
        var usage = new BudgetUsage(List.of(frame, part), CATEGORIES);

        var used = usage.usedOn(List.of(booking(BOOTS, -120, TODAY), booking(GEAR, -50, TODAY)), TODAY);

        assertEquals(120L, used.get(part.id()));
        assertEquals(50L, used.get(frame.id()));
    }

    /** Without a part on the child category, the frame on its parent takes the booking. */
    @Test
    void theFrameOnTheParentCategoryTakesWhatNoPartFits() {
        var frame = yearly(10, GEAR, null, null, 1000);
        var usage = new BudgetUsage(List.of(frame), CATEGORIES);

        assertEquals(
                80L, usage.usedOn(List.of(booking(BOOTS, -80, TODAY)), TODAY).get(frame.id()));
    }

    /** A budget kept for the booking's account wins over a budget of the whole station at the same depth. */
    @Test
    void anAccountBudgetWinsOverAStationWideOne() {
        var stationWide = yearly(10, GEAR, null, null, 1000);
        var forAccount = yearly(11, GEAR, ACCOUNT, null, 500);
        var forOther = yearly(12, GEAR, OTHER_ACCOUNT, null, 500);
        var usage = new BudgetUsage(List.of(stationWide, forAccount, forOther), CATEGORIES);

        var used = usage.usedOn(List.of(booking(GEAR, -40, TODAY)), TODAY);

        assertEquals(Map.of(forAccount.id(), 40L), used);
    }

    /** Two equal budgets fitting alike: the one set aside first takes the booking. */
    @Test
    void theLowestIdBreaksATie() {
        var first = yearly(10, GEAR, null, null, 1000);
        var second = yearly(11, GEAR, null, null, 1000);
        var usage = new BudgetUsage(List.of(second, first), CATEGORIES);

        assertEquals(Map.of(first.id(), 40L), usage.usedOn(List.of(booking(GEAR, -40, TODAY)), TODAY));
    }

    /**
     * Money going the other way nets: a refund lowers what an expense budget used, money paid back lowers what an
     * income budget took in, and a budget on a category for both directions counts its net spending.
     */
    @Test
    void moneyGoingTheOtherWayNets() {
        var gear = yearly(10, GEAR, null, null, 1000);
        var dues = yearly(11, DUES, null, null, 1000);
        var festival = yearly(12, FESTIVAL, null, null, 1000);
        var usage = new BudgetUsage(List.of(gear, dues, festival), CATEGORIES);

        var used = usage.usedOn(
                List.of(
                        booking(GEAR, -100, TODAY),
                        booking(GEAR, 30, TODAY),
                        booking(DUES, 300, TODAY),
                        booking(DUES, -20, TODAY),
                        booking(FESTIVAL, -500, TODAY),
                        booking(FESTIVAL, 120, TODAY)),
                TODAY);

        assertEquals(Map.of(gear.id(), 70L, dues.id(), 280L, festival.id(), 380L), used);
    }

    /** Transfers count against no budget. */
    @Test
    void transfersAreNotCounted() {
        var frame = yearly(10, GEAR, null, null, 1000);
        var usage = new BudgetUsage(List.of(frame), CATEGORIES);
        var transfer = new FinanceBooking(
                1,
                1,
                ACCOUNT,
                2026,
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

        assertTrue(usage.usedOn(List.of(transfer), TODAY).isEmpty());
        assertTrue(usage.budgetOf(transfer).isEmpty());
    }

    /**
     * Only bookings within the period running today are counted; one from an earlier period, or from before
     * the budget started, is not.
     */
    @Test
    void bookingsOutsideThePeriodAreIgnored() {
        var monthly =
                new FinanceBudget(10, 1, GEAR.id(), null, null, "", 100, YEAR_START, null, BudgetInterval.MONTHLY);
        var usage = new BudgetUsage(List.of(monthly), CATEGORIES);

        var used = usage.usedOn(
                List.of(
                        booking(GEAR, -10, LocalDate.of(2026, 6, 1)),
                        booking(GEAR, -20, LocalDate.of(2026, 5, 31)),
                        booking(GEAR, -40, LocalDate.of(2025, 12, 31))),
                TODAY);

        assertEquals(Map.of(monthly.id(), 10L), used);
    }

    /**
     * A booking of a part that has ended since is charged to the frame, whose period still holds its day: the
     * frame shows its own spending and the part's.
     */
    @Test
    void anEndedPartLeavesItsSpendingToItsFrame() {
        var frame = yearly(10, GEAR, null, null, 1000);
        var ended = new FinanceBudget(
                11, 1, GEAR.id(), null, frame.id(), "", 200, YEAR_START, LocalDate.of(2026, 3, 31), null);
        var usage = new BudgetUsage(List.of(frame, ended), CATEGORIES);

        var used =
                usage.usedOn(List.of(booking(GEAR, -60, LocalDate.of(2026, 2, 1)), booking(GEAR, -30, TODAY)), TODAY);

        assertEquals(Map.of(frame.id(), 90L), used);
    }

    /**
     * A booking from an earlier period of a recurring part is charged to the frame; one from the part's running
     * period stays with the part.
     */
    @Test
    void anEarlierPeriodOfARecurringPartGoesToItsFrame() {
        var frame = yearly(10, GEAR, null, null, 1000);
        var monthly = new FinanceBudget(
                11, 1, GEAR.id(), null, frame.id(), "", 100, YEAR_START, null, BudgetInterval.MONTHLY);
        var usage = new BudgetUsage(List.of(frame, monthly), CATEGORIES);

        var used = usage.usedOn(
                List.of(booking(GEAR, -40, LocalDate.of(2026, 5, 20)), booking(GEAR, -10, LocalDate.of(2026, 6, 2))),
                TODAY);

        assertEquals(Map.of(frame.id(), 40L, monthly.id(), 10L), used);
    }

    /** The bookings to read reach from the earliest start to the latest end of the periods running today. */
    @Test
    void theSpanCoversTheRunningPeriods() {
        var yearly = yearly(10, GEAR, null, null, 1000);
        var monthly =
                new FinanceBudget(11, 1, GEAR.id(), null, null, "", 100, YEAR_START, null, BudgetInterval.MONTHLY);
        var ended = new FinanceBudget(
                12, 1, GEAR.id(), null, null, "", 100, LocalDate.of(2020, 1, 1), LocalDate.of(2020, 2, 1), null);

        assertEquals(
                new BudgetPeriod(YEAR_START, LocalDate.of(2027, 1, 1)),
                BudgetUsage.spanOf(List.of(yearly, monthly, ended), TODAY).orElseThrow());
        assertTrue(BudgetUsage.spanOf(List.of(ended), TODAY).isEmpty());
    }

    private static FinanceBudget yearly(
            int id, FinanceCategory category, @Nullable Integer accountId, @Nullable Integer parentId, long amount) {
        return new FinanceBudget(
                id, 1, category.id(), accountId, parentId, "", amount, YEAR_START, null, BudgetInterval.YEARLY);
    }

    private static FinanceBooking booking(FinanceCategory category, long amount, LocalDate day) {
        return new FinanceBooking(
                0,
                1,
                ACCOUNT,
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
