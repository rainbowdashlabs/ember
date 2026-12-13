/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.entity;

import de.chojo.sadu.mapper.wrapper.Row;
import dev.chojo.ember.feature.federation.entity.ShareLevel;
import org.jspecify.annotations.Nullable;

import java.sql.SQLException;

/**
 * What members or guests pay for an inventory, a kind or a piece, and how many of it one request may ask for.
 *
 * @param id            the row
 * @param stationId     the station that lends
 * @param audience      whose terms these are, members or the public
 * @param inventoryId   the inventory the terms cover, or {@code null}
 * @param artId         the kind the terms cover, or {@code null}
 * @param itemId        the piece the terms cover, or {@code null}
 * @param price         the prices per day, weekend, week and rental and the note shown with them, each part
 *                      {@code null} where it is not set
 * @param maxPerRequest how many one request may ask for at most, or {@code null} for no limit
 * @param longestDays   how many days one loan of the gear may last at most, or {@code null} for the station's bound
 * @param position      where the gear stands in the list of this level
 * @param depositCents  the deposit one piece of the gear asks, in cents, or {@code null} for none
 */
public record LendingTerms(
        int id,
        int stationId,
        LendingAudience audience,
        @Nullable Integer inventoryId,
        @Nullable Integer artId,
        @Nullable Integer itemId,
        LinePrice price,
        @Nullable Integer maxPerRequest,
        @Nullable Integer longestDays,
        int position,
        @Nullable Integer depositCents) {

    /** The columns {@link #map(Row)} reads. */
    public static final String COLUMNS =
            "id, station_id, audience, inventory_id, art_id, item_id, price_day_cents, price_weekend_cents, price_week_cents, "
                    + "price_rental_cents, price_note, max_per_request, longest_days, position, deposit_cents";

    /** Reads one row. */
    public static LendingTerms map(Row row) throws SQLException {
        return new LendingTerms(
                row.getInt("id"),
                row.getInt("station_id"),
                row.getEnum("audience", LendingAudience.class),
                row.getObject("inventory_id", Integer.class),
                row.getObject("art_id", Integer.class),
                row.getObject("item_id", Integer.class),
                new LinePrice(
                        row.getObject("price_day_cents", Integer.class),
                        row.getObject("price_weekend_cents", Integer.class),
                        row.getObject("price_week_cents", Integer.class),
                        row.getObject("price_rental_cents", Integer.class),
                        row.getString("price_note")),
                row.getObject("max_per_request", Integer.class),
                row.getObject("longest_days", Integer.class),
                row.getInt("position"),
                row.getObject("deposit_cents", Integer.class));
    }

    /** The level of gear the terms are written for. */
    public ShareLevel level() {
        if (itemId != null) return ShareLevel.ITEM;
        if (artId != null) return ShareLevel.ART;
        return ShareLevel.INVENTORY;
    }
}
