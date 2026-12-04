/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.events.repository;

import dev.chojo.ember.feature.events.entity.DateSettingIds;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import static de.chojo.sadu.queries.api.call.Call.call;
import static de.chojo.sadu.queries.api.query.Query.query;

/**
 * The attendance template and category an event group hands to its parts, and the ones a part names
 * itself. The reminders and field pre-fills of an event group live with those of appointments, in
 * {@link EventReminderRepository} and {@link EventFieldDefaultRepository}.
 */
@Singleton
public class EventGroupSettingsRepository {

    /**
     * @param eventGroupId the event group
     * @return its attendance template and category, empty for no such event group
     */
    public Optional<DateSettingIds> findOfEventGroup(int eventGroupId) {
        return query("SELECT template_id, category_id FROM event_group WHERE id = :id;")
                .single(call().bind("id", eventGroupId))
                .map(DateSettingIds.map())
                .first();
    }

    /**
     * The categories the event groups of a station are filed under, read at once.
     *
     * @param stationId the station
     * @return the category per event group id; an event group filed under none is missing
     */
    public Map<Integer, Integer> categoriesAt(int stationId) {
        var categories = new HashMap<Integer, Integer>();
        query("SELECT id, category_id FROM event_group WHERE station_id = :station_id AND category_id IS NOT NULL;")
                .single(call().bind("station_id", stationId))
                .map(row -> Map.entry(row.getInt("id"), row.getInt("category_id")))
                .all()
                .forEach(entry -> categories.put(entry.getKey(), entry.getValue()));
        return categories;
    }

    /**
     * Sets the attendance template and category an event group hands to its parts.
     *
     * @param eventGroupId the event group
     * @param templateId   the attendance template, or null for none
     * @param categoryId   the category, or null for none
     */
    public void setOfEventGroup(int eventGroupId, @Nullable Integer templateId, @Nullable Integer categoryId) {
        query("UPDATE event_group SET template_id = :template_id, category_id = :category_id WHERE id = :id;")
                .single(call().bind("id", eventGroupId)
                        .bind("template_id", templateId)
                        .bind("category_id", categoryId))
                .update();
    }

    /**
     * The attendance template and category an appointment names itself, leaving out what it takes over
     * from an event group.
     *
     * @param eventId the appointment
     * @return its own ids, empty for no such appointment
     */
    public Optional<DateSettingIds> findOwnOfEvent(int eventId) {
        return query("SELECT template_id, category_id FROM station_event WHERE id = :id;")
                .single(call().bind("id", eventId))
                .map(DateSettingIds.map())
                .first();
    }

    /**
     * The settings the event group of a part hands down.
     *
     * @param eventId the appointment
     * @return its event group's attendance template and category, empty for an appointment outside any
     *         event group
     */
    public Optional<DateSettingIds> findOfEventGroupOfPart(int eventId) {
        return query("""
                SELECT g.template_id, g.category_id
                FROM station_event e
                    JOIN event_group_set gs ON gs.id = e.event_group_set_id
                    JOIN event_group g ON g.id = gs.event_group_id
                WHERE e.id = :id;""")
                .single(call().bind("id", eventId))
                .map(DateSettingIds.map())
                .first();
    }

    /**
     * The participant limit an appointment has of its own, without what its event group hands down.
     *
     * @param eventId the appointment
     * @return its own limit, or null for none
     */
    public @Nullable Integer findOwnLimit(int eventId) {
        return query("SELECT registration_limit FROM station_event WHERE id = :id;")
                .single(call().bind("id", eventId))
                .map(row -> row.getObject("registration_limit", Integer.class))
                .first()
                .orElse(null);
    }

    /**
     * Gives a part of an event group places of its own, or takes them away so it takes the places per
     * part of its event group again.
     *
     * @param eventId the part
     * @param limit   its places, or null for the event group's
     */
    public void setOwnLimit(int eventId, @Nullable Integer limit) {
        query("UPDATE station_event SET registration_limit = :limit WHERE id = :id AND event_group_set_id IS NOT NULL;")
                .single(call().bind("id", eventId).bind("limit", limit))
                .update();
    }
}
