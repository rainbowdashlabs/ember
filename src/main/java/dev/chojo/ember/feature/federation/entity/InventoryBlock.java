/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federation.entity;

import de.chojo.sadu.mapper.rowmapper.RowMapping;
import org.jspecify.annotations.Nullable;

import java.sql.Array;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;

/**
 * Days a station holds gear back from lending: everything it lends, one inventory, one kind, or chosen
 * pieces of one inventory. An inventory or a kind can also be held back in part, a number of its pieces
 * without saying which.
 *
 * @param id          the block
 * @param stationId   the station holding the gear back
 * @param inventoryId the inventory covered or holding the chosen pieces, or {@code null} for everything
 * @param artId       the kind covered, or {@code null} unless the block covers a kind
 * @param itemIds     the chosen pieces, empty unless the block names pieces
 * @param quantity    how many pieces it holds back, or {@code null} for all it covers
 * @param blockFrom   the first day
 * @param blockTo     the last day
 * @param reason      why, as the station wrote it
 */
public record InventoryBlock(
        int id,
        int stationId,
        @Nullable Integer inventoryId,
        @Nullable Integer artId,
        List<Integer> itemIds,
        @Nullable Integer quantity,
        LocalDate blockFrom,
        LocalDate blockTo,
        String reason) {

    /**
     * What the block holds back, read from which of its fields are set.
     *
     * @return the scope
     */
    public BlockScope scope() {
        if (!itemIds.isEmpty()) return BlockScope.PIECES;
        if (artId != null) return BlockScope.KIND;
        if (inventoryId != null) return BlockScope.PRODUCT;
        return BlockScope.STATION;
    }

    /** Reads a block from a row carrying its pieces as the array {@code item_ids}. */
    public static RowMapping<InventoryBlock> map() {
        return row -> new InventoryBlock(
                row.getInt("id"),
                row.getInt("station_id"),
                row.getObject("inventory_id", Integer.class),
                row.getObject("art_id", Integer.class),
                ids(row.getArray("item_ids")),
                row.getObject("quantity", Integer.class),
                row.getObject("block_from", LocalDate.class),
                row.getObject("block_to", LocalDate.class),
                row.getString("reason"));
    }

    private static List<Integer> ids(Array array) throws SQLException {
        return List.of((Integer[]) array.getArray());
    }
}
