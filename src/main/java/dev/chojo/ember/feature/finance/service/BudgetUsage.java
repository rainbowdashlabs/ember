/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.feature.finance.entity.BudgetSide;
import dev.chojo.ember.feature.finance.entity.CategoryDirection;
import dev.chojo.ember.feature.finance.entity.FinanceBooking;
import dev.chojo.ember.feature.finance.entity.FinanceBudget;
import dev.chojo.ember.feature.finance.entity.FinanceCategory;
import dev.chojo.ember.feature.finance.entity.FinanceSettings;
import dev.chojo.ember.feature.finance.entity.FinancialYear;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * How much of a station's budgets its bookings use.
 *
 * <p>A booking belongs to exactly one budget: the most specific one of the booking's financial year that fits it.
 * A budget fits a booking when its category is the booking's or the parent of the booking's, and it is kept for
 * the whole station or for the booking's account. Among the budgets that fit, the one deepest in the budget tree
 * takes the booking; on a tie the one kept for an account, then the one set aside first. Transfers between
 * accounts count against no budget. Each booking belongs to one budget only; the plan adds what the parts took to
 * the budgets above them when it shows a budget's use.
 *
 * <p>Which side a booking counts on follows its category. On a category taking money both ways, money going out
 * counts as spending and money coming in as income. On a category taking money one way only, money going the
 * other way nets against that one side: a refund lowers the spending, a payment back lowers the income.
 */
final class BudgetUsage {
    private final Map<Integer, FinanceBudget> byId = new HashMap<>();
    private final Map<Integer, List<FinanceBudget>> byCategory = new HashMap<>();
    private final Map<Integer, FinanceCategory> categories;
    private final Comparator<FinanceBudget> specificity;

    /**
     * What one budget's bookings took.
     *
     * @param spentCents    the money that went out, net of refunds on a spending category
     * @param receivedCents the money that came in, net of payments back on an income category
     */
    record Use(long spentCents, long receivedCents) {
        static final Use NONE = new Use(0, 0);

        /**
         * The use on one side.
         *
         * @param side spending or income
         * @return the amount in euro cents
         */
        long on(BudgetSide.Kind side) {
            return side == BudgetSide.Kind.SPENDING ? spentCents : receivedCents;
        }

        Use plus(Use other) {
            return new Use(spentCents + other.spentCents, receivedCents + other.receivedCents);
        }
    }

    /**
     * Prepares the budgets of one station for counting.
     *
     * @param budgets    every budget of the station, parts included, since a part that took a booking keeps it
     *                   from its parent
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
                .thenComparing(budget -> budget.fundId() != null)
                .thenComparing(Comparator.comparingInt(FinanceBudget::id).reversed());
    }

    /**
     * The days the financial years of some budgets cover together.
     *
     * @param budgets  the budgets whose use is asked for
     * @param settings the station's finance settings, whose year start places the years
     * @return from the start of the earliest year to the end of the latest, empty without budgets
     */
    static Optional<FinancialYear> spanOf(Collection<FinanceBudget> budgets, FinanceSettings settings) {
        var first = budgets.stream().mapToInt(FinanceBudget::year).min();
        var last = budgets.stream().mapToInt(FinanceBudget::year).max();
        if (first.isEmpty() || last.isEmpty()) return Optional.empty();
        var from = settings.yearNamed(first.getAsInt());
        var until = settings.yearNamed(last.getAsInt());
        return Optional.of(new FinancialYear(from.year(), from.start(), until.end()));
    }

    /**
     * What each budget used within its year.
     *
     * @param bookings the station's bookings, at least those within {@link #spanOf(Collection, FinanceSettings)}
     * @return the use by budget id; budgets nothing counted against are left out
     */
    Map<Integer, Use> used(Collection<FinanceBooking> bookings) {
        return counted(bookings).used();
    }

    /**
     * What each budget used within its year, with where the bookings it counted lie, from one pass, so the places
     * never disagree with how bookings are assigned to budgets.
     *
     * @param bookings the station's bookings, at least those within {@link #spanOf(Collection, FinanceSettings)}
     * @return the use and the places by budget id; budgets nothing counted against are left out
     */
    Counted counted(Collection<FinanceBooking> bookings) {
        var used = new HashMap<Integer, Use>();
        var places = new HashMap<Integer, Set<Place>>();
        for (var booking : bookings) {
            budgetOf(booking).ifPresent(budget -> {
                used.merge(budget.id(), useOf(budget, booking), Use::plus);
                places.computeIfAbsent(budget.id(), id -> new HashSet<>())
                        .add(new Place(booking.accountId(), booking.fundId()));
            });
        }
        return new Counted(used, places);
    }

    /**
     * Where a counted booking lies.
     *
     * @param accountId its account
     * @param fundId    its fund
     */
    record Place(int accountId, @Nullable Integer fundId) {}

    /**
     * The use of each budget with the places of the bookings it counted.
     *
     * @param used   the use by budget id
     * @param places the places of the counted bookings by budget id
     */
    record Counted(Map<Integer, Use> used, Map<Integer, Set<Place>> places) {
        static final Counted NONE = new Counted(Map.of(), Map.of());
    }

    /**
     * What one booking takes from the budget it belongs to.
     *
     * @param budget  the budget, one the booking fits
     * @param booking the booking
     * @return its use on the side its category counts it on
     */
    Use useOf(FinanceBudget budget, FinanceBooking booking) {
        long amount = booking.amountCents();
        var category = categories.get(budget.categoryId());
        var direction = category == null ? CategoryDirection.BOTH : category.direction();
        return switch (direction) {
            case INCOME -> new Use(0, amount);
            case EXPENSE -> new Use(-amount, 0);
            case BOTH -> amount < 0 ? new Use(-amount, 0) : new Use(0, amount);
        };
    }

    /**
     * The budget a booking counts against.
     *
     * @param booking the booking
     * @return the most specific budget of its year fitting it, empty for a transfer or when none fits
     */
    Optional<FinanceBudget> budgetOf(FinanceBooking booking) {
        Integer categoryId = booking.categoryId();
        if (booking.isTransfer() || categoryId == null || booking.amountCents() == 0) return Optional.empty();
        return budgetOf(categoryId, booking.accountId(), booking.fundId(), booking.year());
    }

    /**
     * The budget money booked on a category and an account in a financial year would count against, as a booking
     * there would.
     *
     * @param categoryId the category
     * @param accountId  the account
     * @param fundId     the fund the money is booked on
     * @param year       the financial year
     * @return the most specific budget of that year fitting it, empty when none fits
     */
    Optional<FinanceBudget> budgetOf(int categoryId, int accountId, @Nullable Integer fundId, int year) {
        var candidates = new ArrayList<>(byCategory.getOrDefault(categoryId, List.of()));
        var category = categories.get(categoryId);
        Integer parentId = category == null ? null : category.parentId();
        if (parentId != null) candidates.addAll(byCategory.getOrDefault(parentId, List.of()));
        return candidates.stream()
                .filter(budget -> fits(budget, accountId, fundId, year))
                .max(specificity);
    }

    private static boolean fits(FinanceBudget budget, int accountId, @Nullable Integer fundId, int year) {
        if (budget.year() != year) return false;
        Integer budgetAccount = budget.accountId();
        if (budgetAccount != null && budgetAccount != accountId) return false;
        Integer budgetFund = budget.fundId();
        return budgetFund == null || budgetFund.equals(fundId);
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
}
