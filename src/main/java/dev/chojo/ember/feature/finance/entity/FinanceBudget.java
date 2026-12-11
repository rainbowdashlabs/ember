/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import de.chojo.sadu.mapper.rowmapper.RowMapping;
import org.jspecify.annotations.Nullable;

/**
 * What a station plans for a category in one financial year, for the whole station or one account: the money it
 * means to spend and the income it expects. A budget with both is spending partly covered by income, such as a
 * camp its participants pay part of; the difference is what the station carries itself.
 *
 * <p>Every budget can be split into parts, and every part is a budget of its own that can be split again. A part
 * belongs to its parent's year; its spending is set aside from the parent's spending and its income from the
 * parent's income.
 *
 * @param accountId     the account it is for, null for the whole station
 * @param fundId        the fund of the account it is kept for, whose bookings alone it counts, or null
 * @param parentId      the budget it is a part of, null for one of its own
 * @param name          what it is for beyond its category, empty when nothing is added
 * @param year          the financial year, named after the calendar year it starts in
 * @param spendingCents the money planned to go out, in euro cents, zero for income only
 * @param incomeCents   the income expected, in euro cents, zero for spending only
 */
public record FinanceBudget(
        int id,
        int stationId,
        int categoryId,
        @Nullable Integer accountId,
        @Nullable Integer fundId,
        @Nullable Integer parentId,
        String name,
        int year,
        long spendingCents,
        long incomeCents) {

    /** Reads a budget row. */
    public static RowMapping<FinanceBudget> map() {
        return row -> new FinanceBudget(
                row.getInt("id"),
                row.getInt("station_id"),
                row.getInt("category_id"),
                row.getObject("account_id", Integer.class),
                row.getObject("fund_id", Integer.class),
                row.getObject("parent_id", Integer.class),
                row.getString("name"),
                row.getInt("year"),
                row.getLong("spending_cents"),
                row.getLong("income_cents"));
    }

    /**
     * The days the budget covers.
     *
     * @param settings the station's finance settings, whose year start places the year
     * @return its financial year
     */
    public FinancialYear yearIn(FinanceSettings settings) {
        return settings.yearNamed(year);
    }

    /**
     * What it plans on one side.
     *
     * @param side spending or income
     * @return the amount in euro cents
     */
    public long plannedOn(BudgetSide.Kind side) {
        return side == BudgetSide.Kind.SPENDING ? spendingCents : incomeCents;
    }
}
