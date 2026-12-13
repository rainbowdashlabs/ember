/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.repository;

import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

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

    /**
     * The most deposit one loan of a station to a member asks, where the station set it.
     *
     * @param stationId the station
     * @return the cap in cents, empty where the station set none
     */
    public Optional<Integer> findMemberDepositCap(int stationId) {
        return query("SELECT member_deposit_cap_cents FROM lending_settings WHERE station_id = :station_id;")
                .single(call().bind("station_id", stationId))
                .map(row -> Optional.ofNullable(row.getObject("member_deposit_cap_cents", Integer.class)))
                .first()
                .flatMap(cap -> cap);
    }

    /**
     * Writes the most deposit one loan of a station to a member asks.
     *
     * @param stationId the station
     * @param capCents  the cap in cents, or {@code null} for no cap
     */
    public void saveMemberDepositCap(int stationId, @Nullable Integer capCents) {
        query("""
                INSERT INTO lending_settings(station_id, member_deposit_cap_cents)
                VALUES (:station_id, :cap)
                ON CONFLICT (station_id) DO UPDATE SET member_deposit_cap_cents = :cap, updated_at = now();""")
                .single(call().bind("station_id", stationId).bind("cap", capCents))
                .insert();
    }
}
