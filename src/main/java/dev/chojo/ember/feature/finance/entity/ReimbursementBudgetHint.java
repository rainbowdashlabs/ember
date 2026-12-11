/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import de.chojo.sadu.mapper.wrapper.Row;
import dev.chojo.ember.feature.station.entity.StationFormat;
import org.jspecify.annotations.Nullable;

import java.sql.SQLException;
import java.time.Instant;

import static de.chojo.sadu.queries.converter.StandardValueConverter.INSTANT_TIMESTAMP;

/**
 * The budget the appointment a reimbursement names spends, shown to whoever sorts it as a hint where to assign it, and
 * to whoever approves it as the category its money counts on. A reader who does not read the budget gets only as much
 * of it as their work on the reimbursement needs.
 *
 * @param budgetId   the budget, null where the reader does not read it
 * @param name       its own name, or its category's where it has none; null where the reader does not read it
 * @param accountId  the account it is kept for, null for the whole organisation and where the reader neither reads
 *                   the budget nor sorts the reimbursement
 * @param fundId     the fund of that account it is kept for, null alike
 * @param categoryId its category, null where the reader neither reads the budget nor approves onto what it counts
 */
public record ReimbursementBudgetHint(
        @Nullable Integer budgetId,
        @Nullable String name,
        @Nullable Integer accountId,
        @Nullable Integer fundId,
        @Nullable Integer categoryId) {

    /**
     * Whether money booked on an account and fund counts against the budget: any of them for a budget of the whole
     * organisation, else only its own account and fund.
     *
     * @param accountId the account
     * @param fundId    the fund of that account
     * @return true where the budget counts that money
     */
    public boolean counts(int accountId, @Nullable Integer fundId) {
        if (this.accountId == null) return true;
        return this.accountId == accountId && (this.fundId == null || this.fundId.equals(fundId));
    }

    /**
     * The hint as far as a reader who does not read the budget needs it: where it is kept for whoever sorts the
     * reimbursement, and its category for whoever approves it onto money the budget counts.
     *
     * @param withPlace    whether the account and fund stay
     * @param withCategory whether the category stays
     * @return the narrowed hint
     */
    public ReimbursementBudgetHint narrowed(boolean withPlace, boolean withCategory) {
        return new ReimbursementBudgetHint(
                null, null, withPlace ? accountId : null, withPlace ? fundId : null, withCategory ? categoryId : null);
    }

    /**
     * Reads the budget a reimbursement row's appointment spends: its own, else its event group's where that budget
     * belongs to the financial year the appointment takes place in.
     *
     * @param row the row, with the columns of the appointment's own budget prefixed {@code ob_}, of its group's
     *            prefixed {@code gb_}, the appointment's {@code event_start}, the station's {@code station_timezone}
     *            and {@code year_start_month}
     * @return the hint, null where the row names no budget
     * @throws SQLException when a column cannot be read
     */
    public static @Nullable ReimbursementBudgetHint of(Row row) throws SQLException {
        var own = of(row, "ob_");
        if (own != null) return own;
        var group = of(row, "gb_");
        Instant start = row.get("event_start", INSTANT_TIMESTAMP);
        if (group == null || start == null) return null;
        var zone = StationFormat.timezoneOf(row.getInt("station_id"), row.getString("station_timezone"));
        int year = new FinanceSettings(row.getInt("year_start_month"), BudgetVisibility.ACCOUNT_READERS)
                .yearOf(start.atZone(zone).toLocalDate())
                .year();
        return year == row.getInt("gb_year") ? group : null;
    }

    private static @Nullable ReimbursementBudgetHint of(Row row, String prefix) throws SQLException {
        Integer budgetId = row.getObject(prefix + "id", Integer.class);
        if (budgetId == null) return null;
        return new ReimbursementBudgetHint(
                budgetId,
                row.getString(prefix + "name"),
                row.getObject(prefix + "account_id", Integer.class),
                row.getObject(prefix + "fund_id", Integer.class),
                row.getInt(prefix + "category_id"));
    }
}
