/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import de.chojo.sadu.mapper.rowmapper.RowMapping;
import org.jspecify.annotations.Nullable;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Objects;
import java.util.Optional;

/**
 * An amount set aside for a category, for the whole station or one account.
 *
 * <p>Every budget can be split into parts, and every part is a budget of its own that can be split again.
 * A part always depends on its parent: while it runs, its amount is set aside from the parent, and once
 * it has ended the parent has that amount free again.
 *
 * <p>A budget without a repeat interval is one-time: available from its start to its use-by date, after
 * which its leftover lapses. A recurring budget is topped back up to its amount at the start of every
 * period, counted from its own start, until its end date if it has one.
 *
 * @param accountId      the account it is for, null for the whole station
 * @param parentId       the budget it is a part of, null for one of its own
 * @param name           what it is for beyond its category, empty when nothing is added
 * @param amountCents    the amount in euro cents, per period for a recurring budget
 * @param endsOn         the last day: the use-by date of a one-time budget, the end of a recurring one, or null
 * @param repeatInterval how often it is topped up, null for a one-time budget
 */
public record FinanceBudget(
        int id,
        int stationId,
        int categoryId,
        @Nullable Integer accountId,
        @Nullable Integer parentId,
        String name,
        long amountCents,
        LocalDate startsOn,
        @Nullable LocalDate endsOn,
        @Nullable BudgetInterval repeatInterval) {

    /** Reads a budget row. */
    public static RowMapping<FinanceBudget> map() {
        return row -> new FinanceBudget(
                row.getInt("id"),
                row.getInt("station_id"),
                row.getInt("category_id"),
                row.getObject("account_id", Integer.class),
                row.getObject("parent_id", Integer.class),
                row.getString("name"),
                row.getLong("amount_cents"),
                row.getObject("starts_on", LocalDate.class),
                row.getObject("ends_on", LocalDate.class),
                row.getEnum("repeat_interval", BudgetInterval.class));
    }

    /**
     * The period a day falls in.
     *
     * @param day the day
     * @return the period the budget's amount is available in on that day, empty before its start and after its end
     */
    public Optional<BudgetPeriod> periodOn(LocalDate day) {
        if (day.isBefore(startsOn) || (endsOn != null && day.isAfter(endsOn))) return Optional.empty();
        LocalDate afterEnd = endsOn == null ? null : endsOn.plusDays(1);
        if (repeatInterval == null)
            return Optional.of(new BudgetPeriod(
                    startsOn, Objects.requireNonNull(afterEnd, "a one-time budget has a use-by date")));
        int step = repeatInterval.months();
        long index = ChronoUnit.MONTHS.between(startsOn, day) / step;
        while (!startsOn.plusMonths((index + 1) * step).isAfter(day)) index++;
        while (startsOn.plusMonths(index * step).isAfter(day)) index--;
        LocalDate start = startsOn.plusMonths(index * step);
        LocalDate next = startsOn.plusMonths((index + 1) * step);
        LocalDate end = afterEnd != null && afterEnd.isBefore(next) ? afterEnd : next;
        return Optional.of(new BudgetPeriod(start, end));
    }
}
