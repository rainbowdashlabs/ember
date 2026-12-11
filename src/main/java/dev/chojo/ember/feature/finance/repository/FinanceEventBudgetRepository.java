/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.repository;

import dev.chojo.ember.feature.finance.entity.EventBudgetLink;
import dev.chojo.ember.feature.finance.entity.ReimbursementEvent;
import dev.chojo.ember.util.sql.SqlSupport;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Optional;

import static de.chojo.sadu.queries.api.call.Call.call;
import static de.chojo.sadu.queries.api.query.Query.query;
import static de.chojo.sadu.queries.converter.StandardValueConverter.INSTANT_TIMESTAMP;

/**
 * The budgets appointments and event groups spend, and the appointments a reimbursement may name. The budget is a
 * column of the appointment and of the group; finance alone reads and writes it.
 */
@Singleton
public class FinanceEventBudgetRepository {

    /**
     * The budget an appointment names, its group's, and when it starts.
     *
     * @param eventId the appointment
     * @return the link, empty when there is no such appointment
     */
    public Optional<EventBudgetLink> ofEvent(int eventId) {
        return query("""
                SELECT e.station_id, e.finance_budget_id, g.finance_budget_id AS group_budget_id, e.start_time
                FROM station_event e
                    LEFT JOIN event_group_set s ON s.id = e.event_group_set_id
                    LEFT JOIN event_group g ON g.id = s.event_group_id
                WHERE e.id = :id;""")
                .single(call().bind("id", eventId))
                .map(row -> new EventBudgetLink(
                        eventId,
                        row.getInt("station_id"),
                        row.getObject("finance_budget_id", Integer.class),
                        row.getObject("group_budget_id", Integer.class),
                        row.get("start_time", INSTANT_TIMESTAMP)))
                .first();
    }

    /**
     * The budget an event group names, and when its first part starts.
     *
     * @param groupId the event group
     * @return the link, empty when there is no such group
     */
    public Optional<EventBudgetLink> ofGroup(int groupId) {
        return query("""
                SELECT g.station_id, g.finance_budget_id,
                       (SELECT min(e.start_time)
                        FROM station_event e
                            JOIN event_group_set s ON s.id = e.event_group_set_id
                        WHERE s.event_group_id = g.id) AS start_time
                FROM event_group g
                WHERE g.id = :id;""")
                .single(call().bind("id", groupId))
                .map(row -> new EventBudgetLink(
                        groupId,
                        row.getInt("station_id"),
                        row.getObject("finance_budget_id", Integer.class),
                        null,
                        row.get("start_time", INSTANT_TIMESTAMP)))
                .first();
    }

    /**
     * Names the budget an appointment spends.
     *
     * @param eventId  the appointment
     * @param budgetId the budget, null for none
     */
    public void setForEvent(int eventId, @Nullable Integer budgetId) {
        query("UPDATE station_event SET finance_budget_id = :budget_id WHERE id = :id;")
                .single(call().bind("id", eventId).bind("budget_id", budgetId))
                .update();
    }

    /**
     * Names the budget an event group spends.
     *
     * @param groupId  the event group
     * @param budgetId the budget, null for none
     */
    public void setForGroup(int groupId, @Nullable Integer budgetId) {
        query("UPDATE event_group SET finance_budget_id = :budget_id WHERE id = :id;")
                .single(call().bind("id", groupId).bind("budget_id", budgetId))
                .update();
    }

    /**
     * The appointments of a station that are not called off and whose name holds a text, the latest first, a page at a
     * time.
     *
     * @param stationId the station
     * @param text      the text, matched anywhere in the name ignoring case; empty for every appointment
     * @param limit     how many at most
     * @param offset    how many of the order to skip
     * @return the appointments
     */
    public List<ReimbursementEvent> named(int stationId, String text, int limit, int offset) {
        return query("""
                SELECT id, name, start_time
                FROM station_event
                WHERE station_id = :station_id
                  AND NOT cancelled
                  AND name ILIKE :pattern ESCAPE '\\'
                ORDER BY start_time DESC, id DESC
                LIMIT :limit OFFSET :offset;""")
                .single(call().bind("station_id", stationId)
                        .bind("pattern", SqlSupport.containing(text))
                        .bind("limit", limit)
                        .bind("offset", offset))
                .map(row -> new ReimbursementEvent(
                        row.getInt("id"), row.getString("name"), row.get("start_time", INSTANT_TIMESTAMP)))
                .all();
    }
}
