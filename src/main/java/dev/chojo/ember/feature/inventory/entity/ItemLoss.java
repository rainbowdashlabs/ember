/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.inventory.entity;

import de.chojo.sadu.mapper.rowmapper.RowMapping;
import org.jspecify.annotations.Nullable;

import java.time.Instant;

import static de.chojo.sadu.queries.converter.StandardValueConverter.INSTANT_TIMESTAMP;

/**
 * A lost or damaged piece that was replaced, as the loss book keeps it after the piece itself is gone.
 *
 * @param id            the entry
 * @param stationId     the station the piece belonged to
 * @param inventoryId   the inventory it was in, or {@code null} once that inventory is gone
 * @param inventoryName the name of that inventory
 * @param memberId      who had it last, or {@code null} where nobody had it or the member is gone
 * @param memberName    that member's name when it was replaced, or {@code null}
 * @param itemName      the name of the piece
 * @param internalId    the number on it, or {@code null}
 * @param sizeLabel     its size, or {@code null}
 * @param lostAt        when it was reported lost, or {@code null} for a damaged piece
 * @param damagedAt     when it was marked damaged, or {@code null}
 * @param note          the loss or damage note, or {@code null}
 * @param replacedAt    when it was booked as replaced
 * @param procurementId the procurement that brought the replacement, or {@code null} when booked by hand
 */
public record ItemLoss(
        int id,
        int stationId,
        @Nullable Integer inventoryId,
        String inventoryName,
        @Nullable Integer memberId,
        @Nullable String memberName,
        String itemName,
        @Nullable String internalId,
        @Nullable String sizeLabel,
        @Nullable Instant lostAt,
        @Nullable Instant damagedAt,
        @Nullable String note,
        Instant replacedAt,
        @Nullable Integer procurementId) {

    /** Reads an entry of the loss book. */
    public static RowMapping<ItemLoss> map() {
        return row -> new ItemLoss(
                row.getInt("id"),
                row.getInt("station_id"),
                row.getObject("inventory_id", Integer.class),
                row.getString("inventory_name"),
                row.getObject("member_id", Integer.class),
                row.getString("member_name"),
                row.getString("item_name"),
                row.getString("internal_id"),
                row.getString("size_label"),
                row.get("lost_at", INSTANT_TIMESTAMP),
                row.get("damaged_at", INSTANT_TIMESTAMP),
                row.getString("note"),
                row.get("replaced_at", INSTANT_TIMESTAMP),
                row.getObject("procurement_id", Integer.class));
    }
}
