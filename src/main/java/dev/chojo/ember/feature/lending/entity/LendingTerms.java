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
 * @param priceCents    the price in cents, or {@code null} for none
 * @param priceUnit     what the price is for, {@code null} exactly when there is no price
 * @param priceNote     a note shown with the price, or {@code null}
 * @param maxPerRequest how many one request may ask for at most, or {@code null} for no limit
 * @param position      where the gear stands in the list of this level
 */
public record LendingTerms(
        int id,
        int stationId,
        LendingAudience audience,
        @Nullable Integer inventoryId,
        @Nullable Integer artId,
        @Nullable Integer itemId,
        @Nullable Integer priceCents,
        @Nullable PriceUnit priceUnit,
        @Nullable String priceNote,
        @Nullable Integer maxPerRequest,
        int position) {

    /** The columns {@link #map(Row)} reads. */
    public static final String COLUMNS =
            "id, station_id, audience, inventory_id, art_id, item_id, price_cents, price_unit, price_note, max_per_request, position";

    /** Reads one row. */
    public static LendingTerms map(Row row) throws SQLException {
        String unit = row.getString("price_unit");
        return new LendingTerms(
                row.getInt("id"),
                row.getInt("station_id"),
                row.getEnum("audience", LendingAudience.class),
                row.getObject("inventory_id", Integer.class),
                row.getObject("art_id", Integer.class),
                row.getObject("item_id", Integer.class),
                row.getObject("price_cents", Integer.class),
                unit == null ? null : PriceUnit.valueOf(unit),
                row.getString("price_note"),
                row.getObject("max_per_request", Integer.class),
                row.getInt("position"));
    }

    /** The level of gear the terms are written for. */
    public ShareLevel level() {
        if (itemId != null) return ShareLevel.ITEM;
        if (artId != null) return ShareLevel.ART;
        return ShareLevel.INVENTORY;
    }
}
