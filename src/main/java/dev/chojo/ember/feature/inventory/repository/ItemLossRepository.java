/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.inventory.repository;

import dev.chojo.ember.feature.inventory.entity.ItemLoss;
import dev.chojo.ember.util.sql.SqlSupport;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.List;

import static de.chojo.sadu.queries.api.call.Call.call;
import static de.chojo.sadu.queries.api.query.Query.query;
import static de.chojo.sadu.queries.converter.StandardValueConverter.INSTANT_TIMESTAMP;

/** The loss book: lost and damaged pieces that were replaced and deleted. */
@Singleton
public class ItemLossRepository {
    private static final String COLUMNS =
            "id, station_id, inventory_id, inventory_name, member_id, member_name, item_name, "
                    + "internal_id, size_label, lost_at, damaged_at, note, replaced_at, procurement_id";

    /**
     * Writes a replaced piece into the book.
     *
     * @param entry      the piece as it was
     * @param replacedBy who booked it, or recorded the delivery of its replacement, or {@code null}
     * @return the entry as stored
     */
    public ItemLoss book(NewLoss entry, @Nullable Integer replacedBy) {
        return SqlSupport.insertReturning(
                """
                INSERT INTO inventory_item_loss(station_id, inventory_id, inventory_name, member_id, member_name,
                                                item_name, internal_id, size_label, lost_at, damaged_at, note,
                                                replaced_by, procurement_id)
                VALUES(:station_id, :inventory_id, :inventory_name, :member_id, :member_name, :item_name,
                       :internal_id, :size_label, :lost_at, :damaged_at, :note, :replaced_by, :procurement_id)
                RETURNING %s;""",
                call().bind("station_id", entry.stationId())
                        .bind("inventory_id", entry.inventoryId())
                        .bind("inventory_name", entry.inventoryName())
                        .bind("member_id", entry.memberId())
                        .bind("member_name", entry.memberName())
                        .bind("item_name", entry.itemName())
                        .bind("internal_id", entry.internalId())
                        .bind("size_label", entry.sizeLabel())
                        .bind("lost_at", entry.lostAt(), INSTANT_TIMESTAMP)
                        .bind("damaged_at", entry.damagedAt(), INSTANT_TIMESTAMP)
                        .bind("note", entry.note())
                        .bind("replaced_by", replacedBy)
                        .bind("procurement_id", entry.procurementId()),
                ItemLoss.map(),
                COLUMNS);
    }

    /**
     * What a member of the station has lost, the latest first.
     *
     * @param stationId the station
     * @param memberId  the member
     * @return the member's entries
     */
    public List<ItemLoss> findByMember(int stationId, int memberId) {
        return query("""
                SELECT %s FROM inventory_item_loss
                WHERE station_id = :station_id AND member_id = :member_id
                ORDER BY replaced_at DESC, id DESC;""", COLUMNS)
                .single(call().bind("station_id", stationId).bind("member_id", memberId))
                .map(ItemLoss.map())
                .all();
    }

    /**
     * A replaced piece as it is booked.
     *
     * @param procurementId the procurement that brought the replacement, or {@code null} when booked by hand
     */
    public record NewLoss(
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
            @Nullable Integer procurementId) {}
}
