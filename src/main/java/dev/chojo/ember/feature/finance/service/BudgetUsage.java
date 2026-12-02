/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.feature.finance.entity.BudgetPeriod;
import dev.chojo.ember.feature.finance.entity.CategoryDirection;
import dev.chojo.ember.feature.finance.entity.FinanceBooking;
import dev.chojo.ember.feature.finance.entity.FinanceBudget;
import dev.chojo.ember.feature.finance.entity.FinanceCategory;
import org.jspecify.annotations.Nullable;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * How much of a station's budgets its bookings use.
 *
 * <p>A booking belongs to exactly one budget: the most specific one that fits it on the day it was booked. A
 * budget fits a booking when it runs that day, its category is the booking's or the parent of the booking's,
 * and it is kept for the whole station or for the booking's account. Among the budgets that fit, the one deepest
 * in the budget tree takes the booking; on a tie the one kept for an account, then the one set aside first.
 * Transfers between accounts count against no budget.
 *
 * <p>Money going the other way nets: a budget on an income category counts what came in, less what was paid
 * back; every other budget counts what went out, less what came back, such as a refund. A budget on a category
 * for both directions therefore counts its net spending.
 *
 * <p>A budget's use is what the bookings belonging to it took within the period running today. A booking whose
 * budget no longer has it in its current period, because that part ended or has started a new period since,
 * is charged to the nearest budget above it whose current period still holds the booking's day, so spending
 * of an ended part stays with its frame. What a running part takes is not added to its frame; its amount is set
 * aside from the frame instead.
 */
final class BudgetUsage {
    private final Map<Integer, FinanceBudget> byId = new HashMap<>();
    private final Map<Integer, List<FinanceBudget>> byCategory = new HashMap<>();
    private final Map<Integer, FinanceCategory> categories;
    private final Comparator<FinanceBudget> specificity;

    /**
     * Prepares the budgets of one station for counting.
     *
     * @param budgets    every budget of the station, parts included, since a part that took a booking keeps it
     *                   from its frame
     * @param categories every category of the station by id
     */
    BudgetUsage(Collection<FinanceBudget> budgets, Map<Integer, FinanceCategory> categories) {
        this.categories = categories;
        for (var budget : budgets) {
            byId.put(budget.id(), budget);
            byCategory
                    .computeIfAbsent(budget.categoryId(), id -> new ArrayList<>())
                    .add(budget);
        }
        specificity = Comparator.comparingInt(this::depthOf)
                .thenComparing(budget -> budget.accountId() != null)
                .thenComparing(Comparator.comparingInt(FinanceBudget::id).reversed());
    }

    /**
     * The days whose bookings the running periods of some budgets reach.
     *
     * @param budgets the budgets whose use is asked for
     * @param today   the day at the station
     * @return from the earliest start to the latest end of the periods running today, empty when none runs
     */
    static Optional<BudgetPeriod> spanOf(Collection<FinanceBudget> budgets, LocalDate today) {
        LocalDate from = null;
        LocalDate until = null;
        for (var budget : budgets) {
            var period = budget.periodOn(today).orElse(null);
            if (period == null) continue;
            if (from == null || period.start().isBefore(from)) from = period.start();
            if (until == null || period.end().isAfter(until)) until = period.end();
        }
        return from == null ? Optional.empty() : Optional.of(new BudgetPeriod(from, Objects.requireNonNull(until)));
    }

    /**
     * What each budget used in its period running today.
     *
     * @param bookings the station's bookings, at least those within {@link #spanOf(Collection, LocalDate)}
     * @param today    the day at the station
     * @return the use by budget id, positive for spending on an expense budget and income on an income budget,
     *     below zero where more came back than went; budgets nothing counted against are left out
     */
    Map<Integer, Long> usedOn(Collection<FinanceBooking> bookings, LocalDate today) {
        var used = new HashMap<Integer, Long>();
        for (var booking : bookings) {
            var budget = budgetOf(booking).flatMap(found -> chargedOn(found, booking.bookedOn(), today));
            if (budget.isEmpty()) continue;
            long amount = takesIncome(budget.get()) ? booking.amountCents() : -booking.amountCents();
            used.merge(budget.get().id(), amount, Long::sum);
        }
        return used;
    }

    /**
     * The budget a booking is charged to today: the budget it belongs to or the nearest one above it whose
     * period running today holds the booking's day.
     */
    private Optional<FinanceBudget> chargedOn(FinanceBudget budget, LocalDate day, LocalDate today) {
        @Nullable FinanceBudget current = budget;
        for (int steps = 0; current != null && steps <= byId.size(); steps++) {
            var period = current.periodOn(today).orElse(null);
            if (period != null && within(period, day)) return Optional.of(current);
            Integer parentId = current.parentId();
            current = parentId == null ? null : byId.get(parentId);
        }
        return Optional.empty();
    }

    /**
     * The budget a booking counts against.
     *
     * @param booking the booking
     * @return the most specific budget fitting it on its day, empty for a transfer or when none fits
     */
    Optional<FinanceBudget> budgetOf(FinanceBooking booking) {
        Integer categoryId = booking.categoryId();
        if (booking.isTransfer() || categoryId == null || booking.amountCents() == 0) return Optional.empty();
        var candidates = new ArrayList<>(byCategory.getOrDefault(categoryId, List.of()));
        var category = categories.get(categoryId);
        Integer parentId = category == null ? null : category.parentId();
        if (parentId != null) candidates.addAll(byCategory.getOrDefault(parentId, List.of()));
        return candidates.stream().filter(budget -> fits(budget, booking)).max(specificity);
    }

    private static boolean fits(FinanceBudget budget, FinanceBooking booking) {
        if (budget.periodOn(booking.bookedOn()).isEmpty()) return false;
        Integer accountId = budget.accountId();
        return accountId == null || accountId == booking.accountId();
    }

    /**
     * Whether a budget counts income rather than spending.
     *
     * @param budget the budget
     * @return true for a budget on an income category
     */
    boolean takesIncome(FinanceBudget budget) {
        var category = categories.get(budget.categoryId());
        return category != null && category.direction() == CategoryDirection.INCOME;
    }

    private int depthOf(FinanceBudget budget) {
        int depth = 0;
        @Nullable FinanceBudget current = budget;
        while (current != null && current.parentId() != null && depth <= byId.size()) {
            current = byId.get(current.parentId());
            depth++;
        }
        return depth;
    }

    private static boolean within(BudgetPeriod period, LocalDate day) {
        return !day.isBefore(period.start()) && day.isBefore(period.end());
    }
}
