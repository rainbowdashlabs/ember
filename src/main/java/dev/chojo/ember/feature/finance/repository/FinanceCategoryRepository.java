/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.repository;

import dev.chojo.ember.feature.finance.entity.BudgetVisibility;
import dev.chojo.ember.feature.finance.entity.CategoryDraft;
import dev.chojo.ember.feature.finance.entity.FinanceCategory;
import dev.chojo.ember.feature.finance.entity.FinanceSettings;
import dev.chojo.ember.feature.finance.entity.ReceiptKind;
import dev.chojo.ember.util.sql.SqlSupport;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

import static de.chojo.sadu.queries.api.call.Call.call;
import static de.chojo.sadu.queries.api.query.Query.query;
import static dev.chojo.ember.util.sql.SqlSupport.exists;
import static dev.chojo.ember.util.sql.SqlSupport.insertReturning;

/** Stores a station's finance categories and its finance settings. */
@Singleton
public class FinanceCategoryRepository {
    private static final String COLUMNS =
            "id, station_id, parent_id, name, direction, archived, donation, receipt_kind";

    /**
     * Every category of a station, parents before their children and each level by name.
     *
     * @param stationId the station
     * @return the categories, archived ones included
     */
    public List<FinanceCategory> findByStation(int stationId) {
        return query("""
                SELECT
                    c.id, c.station_id, c.parent_id, c.name, c.direction, c.archived, c.donation, c.receipt_kind
                FROM
                    finance_category c
                    LEFT JOIN finance_category p ON p.id = c.parent_id
                WHERE c.station_id = :station_id
                ORDER BY lower(coalesce(p.name, c.name)), coalesce(p.id, c.id), c.parent_id NULLS FIRST,
                         lower(c.name);""")
                .single(call().bind("station_id", stationId))
                .map(FinanceCategory.map())
                .all();
    }

    /**
     * One category.
     *
     * @param id the category
     * @return the category, empty when there is none of that id
     */
    public Optional<FinanceCategory> findById(int id) {
        return SqlSupport.findById("finance_category", COLUMNS, id, FinanceCategory.map());
    }

    /**
     * Whether another category below the same parent already carries a name, ignoring case.
     *
     * @param stationId the station
     * @param parentId  the parent, null for the top level
     * @param name      the name
     * @param exceptId  the category being renamed, null for a new one
     * @return true when the name is taken
     */
    public boolean nameTaken(int stationId, @Nullable Integer parentId, String name, @Nullable Integer exceptId) {
        return exists(
                """
                SELECT 1
                FROM finance_category
                WHERE station_id = :station_id
                  AND parent_id IS NOT DISTINCT FROM :parent_id
                  AND lower(name) = lower(:name)
                  AND id IS DISTINCT FROM :except_id;""",
                call().bind("station_id", stationId)
                        .bind("parent_id", parentId)
                        .bind("name", name)
                        .bind("except_id", exceptId));
    }

    /**
     * Takes the lock on a station's categories for the running transaction, so checks and the write that
     * follows them see no change made in between.
     *
     * @param stationId the station
     */
    public void lockStation(int stationId) {
        query("SELECT pg_advisory_xact_lock(hashtext('finance_category'), :station_id);")
                .single(call().bind("station_id", stationId))
                .map(row -> 1)
                .first();
    }

    /**
     * Whether a category has categories below it.
     *
     * @param id the category
     * @return true when at least one category names it as parent
     */
    public boolean hasChildren(int id) {
        return exists("SELECT 1 FROM finance_category WHERE parent_id = :id;", call().bind("id", id));
    }

    /**
     * Adds a category.
     *
     * @param stationId the station keeping it
     * @param draft     its checked values
     * @return the stored category
     */
    public FinanceCategory create(int stationId, CategoryDraft draft) {
        return insertReturning(
                """
                INSERT
                INTO
                    finance_category(station_id, parent_id, name, direction, donation, receipt_kind)
                VALUES
                    (:station_id, :parent_id, :name, :direction, :donation, :receipt_kind)
                RETURNING %s;""",
                call().bind("station_id", stationId)
                        .bind("parent_id", draft.parentId())
                        .bind("name", draft.name())
                        .bind("direction", draft.direction())
                        .bind("donation", draft.donation())
                        .bind("receipt_kind", receiptKindOf(draft)),
                FinanceCategory.map(),
                COLUMNS);
    }

    /**
     * Replaces the values of a category.
     *
     * @param id    the category
     * @param draft its checked values
     * @return the stored category, empty when there is none of that id
     */
    public Optional<FinanceCategory> update(int id, CategoryDraft draft) {
        return query("""
                UPDATE finance_category
                SET parent_id = :parent_id,
                    name = :name,
                    direction = :direction,
                    donation = :donation,
                    receipt_kind = :receipt_kind
                WHERE id = :id
                RETURNING %s;""", COLUMNS)
                .single(call().bind("id", id)
                        .bind("parent_id", draft.parentId())
                        .bind("name", draft.name())
                        .bind("direction", draft.direction())
                        .bind("donation", draft.donation())
                        .bind("receipt_kind", receiptKindOf(draft)))
                .map(FinanceCategory.map())
                .first();
    }

    /**
     * Sets whether a category is archived.
     *
     * @param id       the category
     * @param archived the new state
     * @return whether a category was changed
     */
    public boolean setArchived(int id, boolean archived) {
        return query("UPDATE finance_category SET archived = :archived WHERE id = :id;")
                .single(call().bind("id", id).bind("archived", archived))
                .update()
                .changed();
    }

    /**
     * Removes a category with its budgets.
     *
     * @param id        the category
     * @param stationId the station it belongs to; one of another station is left as it is
     * @return whether a category was removed
     */
    public boolean delete(int id, int stationId) {
        return SqlSupport.deleteByIdInStation("finance_category", id, stationId);
    }

    /**
     * The finance settings of a station.
     *
     * @param stationId the station
     * @return its settings, the defaults when it never changed them
     */
    public FinanceSettings settings(int stationId) {
        var addressFieldIds = addressFieldIds(stationId);
        return query("SELECT year_start_month, budget_visibility FROM finance_settings WHERE station_id = :station_id;")
                .single(call().bind("station_id", stationId))
                .map(row -> new FinanceSettings(
                        row.getInt("year_start_month"),
                        row.getEnum("budget_visibility", BudgetVisibility.class),
                        addressFieldIds))
                .first()
                .orElse(new FinanceSettings(
                        FinanceSettings.DEFAULTS.yearStartMonth(),
                        FinanceSettings.DEFAULTS.budgetVisibility(),
                        addressFieldIds));
    }

    /**
     * Stores the finance settings of a station, the profile fields for addresses included.
     *
     * @param stationId the station
     * @param settings  its checked settings
     */
    public void saveSettings(int stationId, FinanceSettings settings) {
        query("""
                INSERT INTO finance_settings(station_id, year_start_month, budget_visibility)
                VALUES (:station_id, :year_start_month, :budget_visibility)
                ON CONFLICT (station_id) DO UPDATE
                    SET year_start_month = excluded.year_start_month,
                        budget_visibility = excluded.budget_visibility;""")
                .single(call().bind("station_id", stationId)
                        .bind("year_start_month", settings.yearStartMonth())
                        .bind("budget_visibility", settings.budgetVisibility()))
                .insert();
        query("DELETE FROM finance_address_field WHERE station_id = :station_id;")
                .single(call().bind("station_id", stationId))
                .delete();
        var fieldIds = settings.addressFieldIds();
        for (int position = 0; position < fieldIds.size(); position++) {
            query("""
                    INSERT INTO finance_address_field(station_id, field_id, position)
                    VALUES (:station_id, :field_id, :position);""")
                    .single(call().bind("station_id", stationId)
                            .bind("field_id", fieldIds.get(position))
                            .bind("position", position))
                    .insert();
        }
    }

    private List<Integer> addressFieldIds(int stationId) {
        return query("""
                SELECT field_id
                FROM finance_address_field
                WHERE station_id = :station_id
                ORDER BY position, field_id;""")
                .single(call().bind("station_id", stationId))
                .map(row -> row.getInt("field_id"))
                .all();
    }

    private static ReceiptKind receiptKindOf(CategoryDraft draft) {
        return Objects.requireNonNullElse(draft.receiptKind(), ReceiptKind.DONATION);
    }
}
