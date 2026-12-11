/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.inventory.repository;

import de.chojo.sadu.postgresql.types.PostgreSqlTypes;
import dev.chojo.ember.feature.inventory.entity.ArtStock;
import dev.chojo.ember.feature.inventory.entity.Glyph;
import dev.chojo.ember.feature.inventory.entity.InventoryArt;
import dev.chojo.ember.feature.inventory.entity.ItemNameCount;
import dev.chojo.ember.util.sql.SqlSupport;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

import static de.chojo.sadu.queries.api.call.Call.call;
import static de.chojo.sadu.queries.api.query.Query.query;

/**
 * Repository for the kinds of thing an inventory holds.
 *
 * <p>Everything here is scoped through the inventory alone, the way sizes and field definitions
 * are, because a kind belongs to exactly one inventory and an inventory to exactly one station.
 */
@Singleton
public class InventoryArtRepository {

    private static final String ART_COLUMNS =
            "id, inventory_id, name, note, position, merge_key, icon, color, picture_key, description";

    /**
     * Finds a kind by its identifier.
     *
     * @param id the identifier
     * @return the kind, or empty when there is none
     */
    public Optional<InventoryArt> findById(int id) {
        return SqlSupport.findById("inventory_art", ART_COLUMNS, id, InventoryArt.map());
    }

    /**
     * Every kind an inventory holds, in the order it shows them.
     *
     * @param inventoryId the inventory
     * @return its kinds, empty when it has none, which is the ordinary state
     */
    public List<InventoryArt> findByInventory(int inventoryId) {
        return query("""
                SELECT %s FROM inventory_art
                WHERE inventory_id = :inventory_id
                ORDER BY position, name;""", ART_COLUMNS)
                .single(call().bind("inventory_id", inventoryId))
                .map(InventoryArt.map())
                .all();
    }

    /**
     * Every kind of every inventory of a station, each inventory's in the order it shows them.
     *
     * @param stationId the station
     * @return the kinds
     */
    public List<InventoryArt> findByStation(int stationId) {
        return query("""
                SELECT %s FROM inventory_art
                WHERE inventory_id IN (SELECT id FROM inventory WHERE station_id = :station_id)
                ORDER BY inventory_id, position, name;""", ART_COLUMNS)
                .single(call().bind("station_id", stationId))
                .map(InventoryArt.map())
                .all();
    }

    /**
     * The kinds of the same name anywhere on this instance, the current one among them.
     *
     * <p>This is the cross-station merge: two stations that write the same word mean the same kind,
     * compared after trimming and lowering, each keeping its own spelling on screen. The comparison
     * runs against the column the database maintains rather than a value written beside the name, so
     * renaming a kind cascades nowhere and the two spellings can never drift apart.
     *
     * @param mergeKey the key to match, as {@link InventoryArt#mergeKeyOf(String)} computes it
     * @return every kind sharing it
     */
    public List<InventoryArt> findByMergeKey(String mergeKey) {
        return query("""
                SELECT %s FROM inventory_art
                WHERE merge_key = :merge_key
                ORDER BY inventory_id, id;""", ART_COLUMNS)
                .single(call().bind("merge_key", mergeKey))
                .map(InventoryArt.map())
                .all();
    }

    /**
     * The names of several kinds at once.
     *
     * @param ids the kinds
     * @return each name found, by the kind's id
     */
    public Map<Integer, String> findNamesByIds(Collection<Integer> ids) {
        if (ids.isEmpty()) return Map.of();
        return query("SELECT id, name FROM inventory_art WHERE id = ANY(:ids::INT[]);")
                .single(call().bind("ids", List.copyOf(ids), PostgreSqlTypes.INTEGER))
                .map(row -> Map.entry(row.getInt("id"), row.getString("name")))
                .all()
                .stream()
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
    }

    /**
     * The kind of a given name inside one inventory, matched the way two stations match.
     *
     * @param inventoryId the inventory
     * @param name        the name as somebody typed it
     * @return the kind already there under that name, or empty
     */
    public Optional<InventoryArt> findByName(int inventoryId, String name) {
        return query("""
                SELECT %s FROM inventory_art
                WHERE inventory_id = :inventory_id AND merge_key = :merge_key;""", ART_COLUMNS)
                .single(call().bind("inventory_id", inventoryId).bind("merge_key", InventoryArt.mergeKeyOf(name)))
                .map(InventoryArt.map())
                .first();
    }

    /**
     * Writes down a new kind.
     *
     * @param inventoryId the inventory it belongs to
     * @param name        what the station calls it
     * @param note        a free note, may be empty
     * @param position    the sort position
     * @return the kind that was written
     */
    public InventoryArt create(int inventoryId, String name, @Nullable String note, int position) {
        return create(inventoryId, name, note, position, Glyph.NONE);
    }

    /**
     * Writes down a new kind with the picture its pieces are drawn with.
     *
     * @param inventoryId the inventory it belongs to
     * @param name        what the station calls it
     * @param note        a free note, may be empty
     * @param position    the sort position
     * @param glyph       the picture the pieces of this kind are drawn with
     * @return the kind that was written
     */
    public InventoryArt create(int inventoryId, String name, @Nullable String note, int position, Glyph glyph) {
        return SqlSupport.insertReturning(
                """
                INSERT INTO inventory_art(inventory_id, name, note, position, icon, color)
                VALUES(:inventory_id, :name, :note, :position, :icon, :color)
                RETURNING %s;""",
                call().bind("inventory_id", inventoryId)
                        .bind("name", name)
                        .bind("note", note == null ? "" : note)
                        .bind("position", position)
                        .bind("icon", glyph.icon())
                        .bind("color", glyph.color()),
                InventoryArt.map(),
                ART_COLUMNS);
    }

    /**
     * Sets the storage key of a kind's photo.
     *
     * @param id         the kind
     * @param pictureKey the new key, or {@code null} for no photo
     * @return whether the kind was there to change
     */
    public boolean setPictureKey(int id, @Nullable String pictureKey) {
        return query("UPDATE inventory_art SET picture_key = :picture_key WHERE id = :id;")
                .single(call().bind("id", id).bind("picture_key", pictureKey))
                .update()
                .changed();
    }

    /**
     * Sets what partner stations read about a kind.
     *
     * @param id          the kind
     * @param description the text in Markdown, empty for none
     * @return whether the kind was there to change
     */
    public boolean setDescription(int id, String description) {
        return query("UPDATE inventory_art SET description = :description WHERE id = :id;")
                .single(call().bind("id", id).bind("description", description))
                .update()
                .changed();
    }

    /**
     * Whether a photo key belongs to an inventory of the station, to one of its kinds or to one of its
     * pieces.
     *
     * @param stationId  the station
     * @param pictureKey the key
     * @return true when an inventory, a kind or a piece of the station holds it
     */
    public boolean isPictureOfStation(int stationId, String pictureKey) {
        return query("""
                SELECT EXISTS(
                    SELECT 1 FROM inventory WHERE station_id = :station_id AND picture_key = :key
                    UNION ALL
                    SELECT 1 FROM inventory_art a JOIN inventory i ON i.id = a.inventory_id
                    WHERE i.station_id = :station_id AND a.picture_key = :key
                    UNION ALL
                    SELECT 1 FROM inventory_item p JOIN inventory i ON i.id = p.inventory_id
                    WHERE i.station_id = :station_id AND p.picture_key = :key
                    UNION ALL
                    SELECT 1 FROM inventory_set s JOIN inventory i ON i.id = s.inventory_id
                    WHERE i.station_id = :station_id AND s.picture_key = :key
                ) AS held;""")
                .single(call().bind("station_id", stationId).bind("key", pictureKey))
                .map(row -> row.getBoolean("held"))
                .first()
                .orElse(false);
    }

    /**
     * The inventory a photo key belongs to, as the inventory's own photo, a kind's of it or a piece's.
     *
     * @param stationId  the station the inventory has to belong to
     * @param pictureKey the key
     * @return the inventory, or empty where no inventory, kind or piece of the station holds the key
     */
    public Optional<Integer> inventoryOfPicture(int stationId, String pictureKey) {
        return query("""
                SELECT id AS inventory_id FROM inventory WHERE station_id = :station_id AND picture_key = :key
                UNION ALL
                SELECT a.inventory_id FROM inventory_art a JOIN inventory i ON i.id = a.inventory_id
                WHERE i.station_id = :station_id AND a.picture_key = :key
                UNION ALL
                SELECT p.inventory_id FROM inventory_item p JOIN inventory i ON i.id = p.inventory_id
                WHERE i.station_id = :station_id AND p.picture_key = :key
                UNION ALL
                SELECT s.inventory_id FROM inventory_set s JOIN inventory i ON i.id = s.inventory_id
                WHERE i.station_id = :station_id AND s.picture_key = :key
                LIMIT 1;""")
                .single(call().bind("station_id", stationId).bind("key", pictureKey))
                .map(row -> row.getInt("inventory_id"))
                .first();
    }

    /**
     * Renames a kind or moves it in the list. The merge key follows by itself.
     *
     * @param id       the kind
     * @param name     its new name
     * @param note     its new note
     * @param position its new sort position
     * @param glyph    the picture the pieces of this kind are drawn with
     * @return {@code true} when a row changed
     */
    public boolean update(int id, String name, @Nullable String note, int position, Glyph glyph) {
        return query("""
                UPDATE inventory_art
                SET name = :name, note = :note, position = :position, icon = :icon, color = :color
                WHERE id = :id;""")
                .single(call().bind("name", name)
                        .bind("note", note == null ? "" : note)
                        .bind("position", position)
                        .bind("icon", glyph.icon())
                        .bind("color", glyph.color())
                        .bind("id", id))
                .update()
                .changed();
    }

    /**
     * Removes a kind.
     *
     * <p>The pieces stay and lose their kind, because the column is {@code ON DELETE SET NULL}. The
     * values they recorded for the kind's fields stay too, undescribed and unshown until a kind of
     * that name comes back, since throwing them away is the one irreversible option.
     *
     * @param id the kind
     * @return {@code true} when a row was removed
     */
    public boolean delete(int id) {
        return SqlSupport.deleteById("inventory_art", id);
    }

    /**
     * How many pieces an inventory holds of each kind, and how many of those are free.
     *
     * <p>Pieces with no kind get no row. A count over kinds leaves them out rather than inventing a
     * group for them, which is the whole reason nothing is seeded here.
     *
     * @param inventoryId the inventory
     * @return one row per kind that has at least one piece
     */
    public List<ArtStock> stockByInventory(int inventoryId) {
        return query("""
                SELECT a.id AS art_id,
                       a.name AS name,
                       count(*) AS pieces,
                       count(*) FILTER (WHERE %s AND ii.assigned_to IS NULL) AS free
                FROM inventory_art a
                JOIN inventory_item ii ON ii.art_id = a.id
                WHERE a.inventory_id = :inventory_id
                GROUP BY a.id, a.name, a.position
                ORDER BY a.position, a.name;""", ItemCustodySql.freeStock("ii"))
                .single(call().bind("inventory_id", inventoryId))
                .map(ArtStock.map())
                .all();
    }

    /**
     * How many pieces of one kind are free right now, wherever that kind is asked about.
     *
     * @param artId the kind
     * @return the number of pieces of it that are here and unassigned
     */
    public int freeOfArt(int artId) {
        return SqlSupport.count("""
                SELECT count(*) FROM inventory_item ii
                WHERE ii.art_id = :art_id AND %s AND ii.assigned_to IS NULL;""", call().bind("art_id", artId), ItemCustodySql.freeStock("ii"));
    }

    /**
     * The distinct names written on the pieces of an inventory, with a count each.
     *
     * <p>What the tidying screen reads. Eighteen rows show nothing; six names with a six, a five, a
     * four and three ones show where the typo is.
     *
     * @param inventoryId the inventory
     * @return one row per distinct name, commonest first
     */
    public List<ItemNameCount> nameCounts(int inventoryId) {
        return query("""
                SELECT name,
                       count(*) AS pieces,
                       count(*) FILTER (WHERE art_id IS NULL) AS unassigned
                FROM inventory_item
                WHERE inventory_id = :inventory_id
                GROUP BY name
                ORDER BY count(*) DESC, name;""")
                .single(call().bind("inventory_id", inventoryId))
                .map(ItemNameCount.map())
                .all();
    }

    /**
     * Puts a set of pieces under one kind and rewrites their names to it.
     *
     * <p>The rewrite is the part that makes tidying up worth doing. Setting the kind leaves the name
     * alone, and the name is what every list, both exports and the notification texts read, so
     * without it {@code Funkgerät organge} would go on reading {@code Funkgerät organge} under a
     * heading that shows otherwise. It is a destructive edit, which is why it belongs to somebody
     * deciding it and never to a migration.
     *
     * @param artId   the kind they all become
     * @param itemIds the pieces
     * @param name    the name to write on them
     * @return how many pieces were changed
     */
    public int mergeIntoArt(int artId, Collection<Integer> itemIds, String name) {
        if (itemIds.isEmpty()) return 0;
        return query("""
                UPDATE inventory_item
                SET art_id = :art_id, name = :name
                WHERE id = ANY(:ids);""")
                .single(call().bind("art_id", artId)
                        .bind("name", name)
                        .bind("ids", List.copyOf(itemIds), PostgreSqlTypes.INTEGER))
                .update()
                .rows();
    }

    /**
     * Puts a set of pieces under one kind and leaves their names exactly as they are.
     *
     * <p>The other half of the tidying screen: {@code Pager 01} to {@code Pager 16} are sixteen
     * pieces of one kind and sixteen names worth keeping.
     *
     * @param artId   the kind, or {@code null} to take the kind away again
     * @param itemIds the pieces
     * @return how many pieces were changed
     */
    public int setArt(@Nullable Integer artId, Collection<Integer> itemIds) {
        if (itemIds.isEmpty()) return 0;
        return query("""
                UPDATE inventory_item
                SET art_id = :art_id
                WHERE id = ANY(:ids);""")
                .single(call().bind("art_id", artId).bind("ids", List.copyOf(itemIds), PostgreSqlTypes.INTEGER))
                .update()
                .rows();
    }
}
