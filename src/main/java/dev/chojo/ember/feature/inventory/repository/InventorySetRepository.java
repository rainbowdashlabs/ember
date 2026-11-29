/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.inventory.repository;

import de.chojo.sadu.mapper.rowmapper.RowMapping;
import de.chojo.sadu.postgresql.types.PostgreSqlTypes;
import dev.chojo.ember.feature.inventory.entity.InventorySet;
import dev.chojo.ember.feature.inventory.entity.InventorySetPart;
import dev.chojo.ember.util.sql.SqlSupport;
import dev.chojo.ember.util.sql.Transactions;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static de.chojo.sadu.queries.api.call.Call.call;
import static de.chojo.sadu.queries.api.query.Query.query;

/** The sets of gear inventories offer for lending, with their parts. */
@Singleton
public class InventorySetRepository {

    private static final String SET_COLUMNS = "id, inventory_id, name, description, picture_key, position";

    private record SetRow(
            int id,
            int inventoryId,
            String name,
            String description,
            @Nullable String pictureKey,
            int position) {}

    private record PartRow(int setId, InventorySetPart part) {}

    private static final RowMapping<SetRow> SET_ROW = row -> new SetRow(
            row.getInt("id"),
            row.getInt("inventory_id"),
            row.getString("name"),
            row.getString("description"),
            row.getString("picture_key"),
            row.getInt("position"));

    /**
     * One set with its parts. A single piece that has since moved to another inventory or been put
     * under a kind is no part of it any more and is left out, the way a kind that was removed takes its
     * part with it.
     *
     * @param id the set
     * @return the set, or empty where it is gone
     */
    public Optional<InventorySet> findById(int id) {
        return query("SELECT %s FROM inventory_set WHERE id = :id;", SET_COLUMNS)
                .single(call().bind("id", id))
                .map(SET_ROW)
                .first()
                .map(set -> withParts(List.of(set)).getFirst());
    }

    /**
     * The sets of one inventory, in their order.
     *
     * @param inventoryId the inventory
     * @return the sets with their parts
     */
    public List<InventorySet> findByInventory(int inventoryId) {
        return withParts(query("""
                SELECT %s FROM inventory_set WHERE inventory_id = :inventory_id
                ORDER BY position, name, id;""", SET_COLUMNS)
                .single(call().bind("inventory_id", inventoryId))
                .map(SET_ROW)
                .all());
    }

    /**
     * The sets of every inventory of a station, each inventory's in its order.
     *
     * @param stationId the station
     * @return the sets with their parts
     */
    public List<InventorySet> findByStation(int stationId) {
        return withParts(query("""
                SELECT %s FROM inventory_set
                WHERE inventory_id IN (SELECT id FROM inventory WHERE station_id = :station_id)
                ORDER BY inventory_id, position, name, id;""", SET_COLUMNS)
                .single(call().bind("station_id", stationId))
                .map(SET_ROW)
                .all());
    }

    /**
     * Makes a set with its parts.
     *
     * @param inventoryId the inventory whose gear it bundles
     * @param name        its name
     * @param description its description in Markdown
     * @param position    its sort position
     * @param parts       what one set holds
     * @return the set as made
     */
    public InventorySet create(
            int inventoryId, String name, String description, int position, List<InventorySetPart> parts) {
        return Transactions.call(() -> {
            int id = query("""
                    INSERT INTO inventory_set(inventory_id, name, description, position)
                    VALUES (:inventory_id, :name, :description, :position)
                    RETURNING id;""")
                    .single(call().bind("inventory_id", inventoryId)
                            .bind("name", name)
                            .bind("description", description)
                            .bind("position", position))
                    .map(row -> row.getInt("id"))
                    .first()
                    .orElseThrow();
            writeParts(id, parts);
            return findById(id).orElseThrow();
        });
    }

    /**
     * Changes a set's name, description, position and parts at once.
     *
     * @param id          the set
     * @param name        its name
     * @param description its description in Markdown
     * @param position    its sort position
     * @param parts       what one set holds now
     * @return the set as it now stands, or empty where it is gone
     */
    public Optional<InventorySet> update(
            int id, String name, String description, int position, List<InventorySetPart> parts) {
        return Transactions.call(() -> {
            boolean changed = query("""
                    UPDATE inventory_set SET name = :name, description = :description, position = :position
                    WHERE id = :id;""")
                    .single(call().bind("id", id)
                            .bind("name", name)
                            .bind("description", description)
                            .bind("position", position))
                    .update()
                    .changed();
            if (!changed) return Optional.empty();
            query("DELETE FROM inventory_set_part WHERE set_id = :id;")
                    .single(call().bind("id", id))
                    .delete();
            writeParts(id, parts);
            return findById(id);
        });
    }

    /**
     * Sets or clears the key of a set's photo.
     *
     * @param id         the set
     * @param pictureKey the key, or {@code null} for none
     * @return whether the set was there
     */
    public boolean setPictureKey(int id, @Nullable String pictureKey) {
        return query("UPDATE inventory_set SET picture_key = :key WHERE id = :id;")
                .single(call().bind("id", id).bind("key", pictureKey))
                .update()
                .changed();
    }

    /**
     * Removes a set and its parts. The gear it bundled stays as it is.
     *
     * @param id the set
     * @return whether there was one
     */
    public boolean delete(int id) {
        return SqlSupport.deleteById("inventory_set", id);
    }

    private void writeParts(int setId, List<InventorySetPart> parts) {
        for (var part : parts) {
            query("""
                    INSERT INTO inventory_set_part(set_id, art_id, item_id, quantity)
                    VALUES (:set_id, :art_id, :item_id, :quantity);""")
                    .single(call().bind("set_id", setId)
                            .bind("art_id", part.artId())
                            .bind("item_id", part.itemId())
                            .bind("quantity", part.quantity()))
                    .insert();
        }
    }

    private List<InventorySet> withParts(List<SetRow> sets) {
        if (sets.isEmpty()) return List.of();
        Map<Integer, List<InventorySetPart>> parts = new HashMap<>();
        for (var row : query("""
                SELECT p.set_id, p.art_id, p.item_id, p.quantity
                FROM inventory_set_part p
                JOIN inventory_set s ON s.id = p.set_id
                LEFT JOIN inventory_item piece ON piece.id = p.item_id
                WHERE p.set_id = ANY(:ids::INT[])
                  AND (p.item_id IS NULL OR (piece.inventory_id = s.inventory_id AND piece.art_id IS NULL))
                ORDER BY p.id;""")
                .single(call().bind("ids", sets.stream().map(SetRow::id).toList(), PostgreSqlTypes.INTEGER))
                .map(row -> new PartRow(
                        row.getInt("set_id"),
                        new InventorySetPart(
                                (Integer) row.getObject("art_id"),
                                (Integer) row.getObject("item_id"),
                                row.getInt("quantity"))))
                .all()) {
            parts.computeIfAbsent(row.setId(), id -> new ArrayList<>()).add(row.part());
        }
        return sets.stream()
                .map(set -> new InventorySet(
                        set.id(),
                        set.inventoryId(),
                        set.name(),
                        set.description(),
                        set.pictureKey(),
                        set.position(),
                        List.copyOf(parts.getOrDefault(set.id(), List.of()))))
                .toList();
    }
}
