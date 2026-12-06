/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.repository;

import de.chojo.sadu.queries.api.call.Call;
import dev.chojo.ember.feature.finance.entity.BudgetDraft;
import dev.chojo.ember.feature.finance.entity.BudgetSide;
import dev.chojo.ember.feature.finance.entity.FinanceBudget;
import dev.chojo.ember.feature.restriction.Restriction;
import dev.chojo.ember.feature.restriction.RestrictionAudience;
import dev.chojo.ember.feature.restriction.RestrictionMode;
import dev.chojo.ember.feature.restriction.RestrictionSet;
import dev.chojo.ember.feature.restriction.RestrictionSql;
import dev.chojo.ember.feature.restriction.RestrictionType;
import dev.chojo.ember.util.sql.SqlSupport;
import jakarta.inject.Singleton;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

import static de.chojo.sadu.queries.api.call.Call.call;
import static de.chojo.sadu.queries.api.query.Query.query;
import static dev.chojo.ember.util.sql.SqlSupport.exists;
import static dev.chojo.ember.util.sql.SqlSupport.insertReturning;

/** Stores the budgets a station sets aside and the parts they are split into. */
@Singleton
public class FinanceBudgetRepository {
    private static final String COLUMNS = """
            id, station_id, category_id, account_id, fund_id, parent_id, name, year, spending_cents, income_cents""";

    /**
     * Every budget of a station, parts included.
     *
     * @param stationId the station
     * @return the budgets, the earliest first
     */
    public List<FinanceBudget> findByStation(int stationId) {
        return query("""
                SELECT
                    %s
                FROM
                    finance_budget
                WHERE station_id = :station_id
                ORDER BY year, id;""", COLUMNS)
                .single(call().bind("station_id", stationId))
                .map(FinanceBudget.map())
                .all();
    }

    /**
     * One budget.
     *
     * @param id the budget
     * @return the budget, empty when there is none of that id
     */
    public Optional<FinanceBudget> findById(int id) {
        return SqlSupport.findById("finance_budget", COLUMNS, id, FinanceBudget.map());
    }

    /**
     * Takes the lock on a station's budgets for the running transaction, so the checks on a budget's parts
     * and the write that follows them see no change made in between.
     *
     * @param stationId the station
     */
    public void lockStation(int stationId) {
        query("SELECT pg_advisory_xact_lock(hashtext('finance_budget'), :station_id);")
                .single(call().bind("station_id", stationId))
                .map(row -> 1)
                .first();
    }

    /**
     * The budgets of a station a member owns.
     *
     * @param stationId the station
     * @param memberId  the member
     * @return the ids of the budgets whose owners take the member in
     */
    public Set<Integer> ownedBy(int stationId, int memberId) {
        return new HashSet<>(query(
                        """
                SELECT b.id
                FROM finance_budget b
                WHERE b.station_id = :station_id
                  AND %s
                  AND %s;""",
                        RestrictionSql.existsRestriction(RestrictionType.FINANCE_BUDGET_OWNERS, "b.id"),
                        RestrictionSql.admits(RestrictionType.FINANCE_BUDGET_OWNERS, "b.id", ":member_id"))
                .single(call().bind("station_id", stationId).bind("member_id", memberId))
                .map(row -> row.getInt("id"))
                .all());
    }

    /**
     * The owners of every budget of a station, read at once.
     *
     * @param stationId the station
     * @return the owners per budget id; a budget naming nobody is missing
     */
    public Map<Integer, RestrictionAudience> ownersAt(int stationId) {
        var rows = query("""
                SELECT r.budget_id, r.id, r.user_type, r.group_id, r.tag_id, r.member_id, b.owner_restriction_mode
                FROM finance_budget_owner_restriction r
                    JOIN finance_budget b ON b.id = r.budget_id
                WHERE b.station_id = :station_id
                ORDER BY r.id;""")
                .single(call().bind("station_id", stationId))
                .map(row -> new OwnerRow(
                        row.getInt("budget_id"),
                        Restriction.map().map(row),
                        row.getEnum("owner_restriction_mode", RestrictionMode.class)))
                .all();
        var byBudget = new HashMap<Integer, List<OwnerRow>>();
        rows.forEach(row -> byBudget.computeIfAbsent(row.budgetId(), id -> new ArrayList<>())
                .add(row));
        var owners = new HashMap<Integer, RestrictionAudience>();
        byBudget.forEach((budgetId, budgetRows) -> owners.put(
                budgetId,
                RestrictionAudience.of(new RestrictionSet(
                        budgetRows.stream().map(OwnerRow::restriction).toList(),
                        budgetRows.getFirst().mode()))));
        return owners;
    }

    /**
     * Whether budgets on a category plan money on a side.
     *
     * @param categoryId the category
     * @param side       spending or income
     * @return true when at least one budget on the category plans more than nothing on that side
     */
    public boolean plansOn(int categoryId, BudgetSide.Kind side) {
        String column = side == BudgetSide.Kind.SPENDING ? "spending_cents" : "income_cents";
        return exists(
                "SELECT 1 FROM finance_budget WHERE category_id = :category_id AND %s > 0;".formatted(column),
                call().bind("category_id", categoryId));
    }

    /**
     * Whether a part of a budget uses a category while its parent budget is kept for another one, the
     * category above it.
     *
     * @param categoryId       the category
     * @param parentCategoryId the category above it
     * @return true when moving the category away from that parent would leave a part outside its budget
     */
    public boolean partsHangOn(int categoryId, int parentCategoryId) {
        var binds = call().bind("category_id", categoryId).bind("parent_category_id", parentCategoryId);
        return exists("""
                SELECT 1
                FROM finance_budget part
                    JOIN finance_budget frame ON frame.id = part.parent_id
                WHERE part.category_id = :category_id
                  AND frame.category_id = :parent_category_id;""", binds);
    }

    private record OwnerRow(int budgetId, Restriction restriction, RestrictionMode mode) {}

    /**
     * Sets a budget aside.
     *
     * @param stationId the station
     * @param draft     the checked budget
     * @return the stored budget
     */
    public FinanceBudget create(int stationId, BudgetDraft draft) {
        return insertReturning(
                """
                INSERT
                INTO
                    finance_budget(station_id, category_id, account_id, fund_id, parent_id, name, year, spending_cents,
                                   income_cents)
                VALUES
                    (:station_id, :category_id, :account_id,
                     COALESCE(CAST(:fund_id AS INTEGER), (SELECT min(f.id) FROM finance_fund f WHERE f.account_id = CAST(:account_id AS INTEGER))),
                     :parent_id, :name, :year, :spending_cents, :income_cents)
                RETURNING %s;""",
                bindDraft(call().bind("station_id", stationId).bind("parent_id", draft.parentId()), draft),
                FinanceBudget.map(),
                COLUMNS);
    }

    /**
     * Replaces the values of a budget. Its parent stays.
     *
     * @param id    the budget
     * @param draft its checked values
     * @return the stored budget, empty when there is none of that id
     */
    public Optional<FinanceBudget> update(int id, BudgetDraft draft) {
        return query("""
                UPDATE finance_budget
                SET category_id = :category_id,
                    account_id = :account_id,
                    fund_id = COALESCE(CAST(:fund_id AS INTEGER), (SELECT min(f.id) FROM finance_fund f WHERE f.account_id = CAST(:account_id AS INTEGER))),
                    name = :name,
                    year = :year,
                    spending_cents = :spending_cents,
                    income_cents = :income_cents
                WHERE id = :id
                RETURNING %s;""", COLUMNS)
                .single(bindDraft(call().bind("id", id), draft))
                .map(FinanceBudget.map())
                .first();
    }

    /**
     * Removes a budget with its parts.
     *
     * @param id        the budget
     * @param stationId the station it belongs to; one of another station is left as it is
     * @return whether a budget was removed
     */
    public boolean delete(int id, int stationId) {
        return SqlSupport.deleteByIdInStation("finance_budget", id, stationId);
    }

    private static Call bindDraft(Call call, BudgetDraft draft) {
        return call.bind("category_id", draft.categoryId())
                .bind("account_id", draft.accountId())
                .bind("fund_id", draft.fundId())
                .bind("name", Objects.requireNonNullElse(draft.name(), ""))
                .bind("year", Objects.requireNonNull(draft.year(), "a checked draft has a year"))
                .bind("spending_cents", draft.spendingCents())
                .bind("income_cents", draft.incomeCents());
    }
}
