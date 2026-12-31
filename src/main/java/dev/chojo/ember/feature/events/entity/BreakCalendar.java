/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.events.entity;

import de.chojo.sadu.mapper.rowmapper.RowMapping;
import org.jspecify.annotations.Nullable;

import java.time.Instant;

import static de.chojo.sadu.queries.converter.StandardValueConverter.INSTANT_TIMESTAMP;

/**
 * A calendar published elsewhere whose entries a station takes over as breaks.
 *
 * @param id            the calendar
 * @param stationId     the station
 * @param name          what the station calls it
 * @param address       where it is fetched from; it can hold a private token, so it is never logged
 * @param lastSuccessAt when its entries were last taken over
 * @param failure       why the last attempt failed, or null after a success
 */
public record BreakCalendar(
        int id,
        int stationId,
        String name,
        String address,
        @Nullable Instant lastSuccessAt,
        @Nullable BreakCalendarFailure failure) {

    /** Reads a calendar from its row. */
    public static RowMapping<BreakCalendar> map() {
        return row -> new BreakCalendar(
                row.getInt("id"),
                row.getInt("station_id"),
                row.getString("name"),
                row.getString("address"),
                row.get("last_success_at", INSTANT_TIMESTAMP),
                row.getEnum("failure", BreakCalendarFailure.class));
    }
}
