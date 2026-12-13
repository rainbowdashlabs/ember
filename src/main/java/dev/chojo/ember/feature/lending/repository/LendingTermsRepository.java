/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.repository;

import dev.chojo.ember.feature.federation.entity.ShareLevel;
import dev.chojo.ember.feature.lending.entity.LendingAudience;
import dev.chojo.ember.feature.lending.entity.LendingTerms;
import dev.chojo.ember.feature.lending.entity.LinePrice;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.util.List;

import static de.chojo.sadu.queries.api.call.Call.call;
import static de.chojo.sadu.queries.api.query.Query.query;
import static dev.chojo.ember.util.sql.SqlSupport.insertReturning;

/** Data access for the prices and limits a station sets for its members and for the public. */
@Singleton
public class LendingTermsRepository {

    /**
     * The terms one level of a station has.
     *
     * @param stationId the station
     * @param audience  the level
     * @return the rows, in their order
     */
    public List<LendingTerms> findByStation(int stationId, LendingAudience audience) {
        return query("""
                SELECT %s FROM lending_terms
                WHERE station_id = :station_id AND audience = :audience
                ORDER BY position, inventory_id NULLS LAST, art_id NULLS LAST, item_id NULLS LAST, id;""", LendingTerms.COLUMNS)
                .single(call().bind("station_id", stationId).bind("audience", audience))
                .map(LendingTerms::map)
                .all();
    }

    /**
     * Writes the terms of one level for one inventory, kind or piece. The position stays where none is given.
     *
     * @param keepMissing whether a field given as {@code null} keeps its stored value rather than being cleared; a
     *                    row kept this way is updated in place, since an insert is checked before it meets its
     *                    conflict
     * @return the row as written
     */
    public LendingTerms upsert(
            int stationId,
            LendingAudience audience,
            ShareLevel level,
            int targetId,
            LinePrice price,
            @Nullable Integer maxPerRequest,
            @Nullable Integer longestDays,
            @Nullable Integer depositCents,
            @Nullable Integer position,
            boolean keepMissing) {
        String column = column(level);
        if (keepMissing) {
            var kept = query("""
                            UPDATE lending_terms
                            SET price_day_cents = CASE WHEN CAST(:price_rental_cents AS INTEGER) IS NOT NULL THEN NULL
                                    ELSE COALESCE(CAST(:price_day_cents AS INTEGER), price_day_cents) END,
                                price_weekend_cents = CASE WHEN CAST(:price_rental_cents AS INTEGER) IS NOT NULL THEN NULL
                                    ELSE COALESCE(CAST(:price_weekend_cents AS INTEGER), price_weekend_cents) END,
                                price_week_cents = CASE WHEN CAST(:price_rental_cents AS INTEGER) IS NOT NULL THEN NULL
                                    ELSE COALESCE(CAST(:price_week_cents AS INTEGER), price_week_cents) END,
                                price_rental_cents = CASE WHEN COALESCE(CAST(:price_day_cents AS INTEGER),
                                                                        CAST(:price_weekend_cents AS INTEGER),
                                                                        CAST(:price_week_cents AS INTEGER)) IS NOT NULL THEN NULL
                                    ELSE COALESCE(CAST(:price_rental_cents AS INTEGER), price_rental_cents) END,
                                price_note = COALESCE(CAST(:price_note AS TEXT), price_note),
                                max_per_request = COALESCE(CAST(:max_per_request AS INTEGER), max_per_request),
                                longest_days = COALESCE(CAST(:longest_days AS INTEGER), longest_days),
                                deposit_cents = COALESCE(CAST(:deposit_cents AS INTEGER), deposit_cents),
                                position = COALESCE(CAST(:position AS INTEGER), position)
                            WHERE station_id = :station_id AND audience = :audience AND %s = :target_id
                            RETURNING %s;""", column, LendingTerms.COLUMNS)
                    .single(call().bind("station_id", stationId)
                            .bind("audience", audience)
                            .bind("target_id", targetId)
                            .bind("price_day_cents", price.dayCents())
                            .bind("price_weekend_cents", price.weekendCents())
                            .bind("price_week_cents", price.weekCents())
                            .bind("price_rental_cents", price.rentalCents())
                            .bind("price_note", price.note())
                            .bind("max_per_request", maxPerRequest)
                            .bind("longest_days", longestDays)
                            .bind("deposit_cents", depositCents)
                            .bind("position", position))
                    .map(LendingTerms::map)
                    .first();
            if (kept.isPresent()) return kept.get();
        }
        return insertReturning(
                """
                INSERT INTO lending_terms(station_id, audience, %1$s, price_day_cents, price_weekend_cents, price_week_cents,
                                          price_rental_cents, price_note, max_per_request, longest_days, deposit_cents,
                                          position)
                VALUES (:station_id, :audience, :target_id, :price_day_cents, :price_weekend_cents, :price_week_cents,
                        :price_rental_cents, :price_note, :max_per_request, :longest_days, :deposit_cents,
                        COALESCE(CAST(:position AS INTEGER), 0))
                ON CONFLICT (station_id, audience, %1$s) WHERE %1$s IS NOT NULL
                DO UPDATE SET price_day_cents = :price_day_cents, price_weekend_cents = :price_weekend_cents,
                              price_week_cents = :price_week_cents, price_rental_cents = :price_rental_cents,
                              price_note = :price_note,
                              max_per_request = :max_per_request, longest_days = :longest_days,
                              deposit_cents = :deposit_cents,
                              position = COALESCE(CAST(:position AS INTEGER), lending_terms.position)
                RETURNING %%s;""".formatted(column),
                call().bind("station_id", stationId)
                        .bind("audience", audience)
                        .bind("target_id", targetId)
                        .bind("price_day_cents", price.dayCents())
                        .bind("price_weekend_cents", price.weekendCents())
                        .bind("price_week_cents", price.weekCents())
                        .bind("price_rental_cents", price.rentalCents())
                        .bind("price_note", price.note())
                        .bind("max_per_request", maxPerRequest)
                        .bind("longest_days", longestDays)
                        .bind("deposit_cents", depositCents)
                        .bind("position", position),
                LendingTerms::map,
                LendingTerms.COLUMNS);
    }

    /**
     * Removes the terms of one level for one inventory, kind or piece.
     *
     * @return whether a row was removed
     */
    public boolean delete(int stationId, LendingAudience audience, ShareLevel level, int targetId) {
        return query(
                        "DELETE FROM lending_terms WHERE station_id = :station_id AND audience = :audience AND %s = :target_id;"
                                .formatted(column(level)))
                .single(call().bind("station_id", stationId)
                        .bind("audience", audience)
                        .bind("target_id", targetId))
                .delete()
                .changed();
    }

    private static String column(ShareLevel level) {
        return switch (level) {
            case INVENTORY -> "inventory_id";
            case ART -> "art_id";
            case ITEM -> "item_id";
        };
    }
}
