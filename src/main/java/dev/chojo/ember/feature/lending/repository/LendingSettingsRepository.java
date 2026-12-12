/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.repository;

import jakarta.inject.Singleton;

import java.util.Optional;

import static de.chojo.sadu.queries.api.call.Call.call;
import static de.chojo.sadu.queries.api.query.Query.query;

/** Data access for how a station lends in general, whoever borrows. */
@Singleton
public class LendingSettingsRepository {

    /**
     * The longest a loan of a station may last, where the station set it.
     *
     * @param stationId the station
     * @return the days, empty where the station set nothing
     */
    public Optional<Integer> findLongestDays(int stationId) {
        return query("SELECT longest_days FROM lending_settings WHERE station_id = :station_id;")
                .single(call().bind("station_id", stationId))
                .map(row -> row.getInt("longest_days"))
                .first();
    }

    /**
     * Writes the longest a loan of a station may last.
     *
     * @param stationId   the station
     * @param longestDays the days
     */
    public void saveLongestDays(int stationId, int longestDays) {
        query("""
                INSERT INTO lending_settings(station_id, longest_days)
                VALUES (:station_id, :longest_days)
                ON CONFLICT (station_id) DO UPDATE SET longest_days = :longest_days, updated_at = now();""")
                .single(call().bind("station_id", stationId).bind("longest_days", longestDays))
                .insert();
    }
}
