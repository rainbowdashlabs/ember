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
     * What is ordered against each budget of a station and not paid yet, from the procurements naming it.
     *
     * <p>A procurement counts once it is ordered or delivered, unless the reimbursement of a member paid for it, whose
     * payment is a booking already. Without an invoice, and while its invoice waits in the inbox, its price counts. Once
     * an open or paid invoice is named, the open rest of that invoice counts instead. For a cancelled invoice, the price
     * counts less what was already paid on the invoice, since that payment is a booking the budget uses. Both the open
     * rest and what was paid are shared out over the procurements naming the invoice by their prices, or evenly where
     * none has a price. So nothing counts twice and nothing drops out.
     *
     * @param stationId the station
     * @return the ordered amount in euro cents by budget id; budgets nothing is ordered against are left out
     */
    public Map<Integer, Long> orderedByBudget(int stationId) {
        var ordered = new HashMap<Integer, Long>();
        query("""
                WITH weights AS (SELECT invoice_id, sum(COALESCE(price_cents, 0)) AS priced, count(*) AS named
                                 FROM equipment_procurement
                                 WHERE station_id = :station_id AND invoice_id IS NOT NULL
                                 GROUP BY invoice_id)
                SELECT p.finance_budget_id AS budget_id,
                       CAST(round(sum(CASE
                           WHEN i.id IS NULL OR i.status = 'INBOX' OR i.amount_cents IS NULL
                               THEN CAST(COALESCE(p.price_cents, 0) AS NUMERIC)
                           WHEN i.status = 'CANCELLED'
                               THEN GREATEST(COALESCE(p.price_cents, 0) - i.paid_cents * share.part, 0)
                           ELSE GREATEST(i.amount_cents - i.paid_cents, 0) * share.part
                           END)) AS BIGINT) AS ordered_cents
                FROM equipment_procurement p
                         LEFT JOIN %s i ON i.id = p.invoice_id AND i.station_id = :station_id
                         LEFT JOIN weights w ON w.invoice_id = p.invoice_id
                         CROSS JOIN LATERAL (SELECT CASE
                             WHEN w.priced > 0 THEN CAST(COALESCE(p.price_cents, 0) AS NUMERIC) / w.priced
                             WHEN w.named > 0 THEN CAST(1 AS NUMERIC) / w.named
                             ELSE CAST(0 AS NUMERIC) END AS part) share
                WHERE p.station_id = :station_id
                  AND p.finance_budget_id IS NOT NULL
                  AND p.reimbursement_id IS NULL
                  AND (p.ordered_at IS NOT NULL OR p.fulfilled_at IS NOT NULL OR p.invoice_id IS NOT NULL)
                GROUP BY p.finance_budget_id;""", FinanceInvoiceSql.INVOICES)
                .single(call().bind("station_id", stationId))
                .map(row -> Map.entry(row.getInt("budget_id"), row.getLong("ordered_cents")))
                .all()
                .forEach(entry -> ordered.put(entry.getKey(), entry.getValue()));
        return ordered;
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
