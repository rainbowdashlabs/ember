/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.page.repository;

import dev.chojo.ember.feature.page.entity.PublicSection;
import dev.chojo.ember.feature.page.entity.PublicSectionSetting;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.util.EnumMap;
import java.util.Map;

import static de.chojo.sadu.queries.api.call.Call.call;
import static de.chojo.sadu.queries.api.query.Query.query;

/** Data access for what a station set for the built-in pages of its public site. */
@Singleton
public class PublicSectionRepository {

    /**
     * Every built-in page of the station, with what it set or nothing set where it set nothing.
     *
     * @param stationId the station
     * @return the settings by section, one for every section
     */
    public Map<PublicSection, PublicSectionSetting> all(int stationId) {
        Map<PublicSection, PublicSectionSetting> settings = new EnumMap<>(PublicSection.class);
        for (var section : PublicSection.values()) settings.put(section, PublicSectionSetting.unset(section));
        query("SELECT %s FROM station_public_section WHERE station_id = :station_id;", PublicSectionSetting.COLUMNS)
                .single(call().bind("station_id", stationId))
                .map(PublicSectionSetting.map())
                .all()
                .forEach(setting -> settings.put(setting.section(), setting));
        return settings;
    }

    /**
     * Gives a built-in page its own name, or the default back where the name is null.
     */
    public void rename(int stationId, PublicSection section, @Nullable String title) {
        query("""
                INSERT INTO station_public_section(station_id, section, title) VALUES (:station_id, :section, :title)
                ON CONFLICT (station_id, section) DO UPDATE SET title = :title;""")
                .single(call().bind("station_id", stationId)
                        .bind("section", section.name())
                        .bind("title", title))
                .insert();
    }

    /**
     * Puts a built-in page at a place among the top-level pages.
     */
    public void place(int stationId, PublicSection section, int sortOrder) {
        query("""
                INSERT INTO station_public_section(station_id, section, sort_order)
                VALUES (:station_id, :section, :sort_order)
                ON CONFLICT (station_id, section) DO UPDATE SET sort_order = :sort_order;""")
                .single(call().bind("station_id", stationId)
                        .bind("section", section.name())
                        .bind("sort_order", sortOrder))
                .insert();
    }

    /**
     * Keeps the value a built-in page's switch goes back to when it is shown again.
     */
    public void keepRestoreValue(int stationId, PublicSection section, @Nullable String value) {
        query("""
                INSERT INTO station_public_section(station_id, section, restore_value)
                VALUES (:station_id, :section, :value)
                ON CONFLICT (station_id, section) DO UPDATE SET restore_value = :value;""")
                .single(call().bind("station_id", stationId)
                        .bind("section", section.name())
                        .bind("value", value))
                .insert();
    }
}
