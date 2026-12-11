/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.inventory.repository;

import de.chojo.sadu.postgresql.types.PostgreSqlTypes;
import de.chojo.sadu.queries.converter.StandardValueConverter;
import dev.chojo.ember.api.auth.StationUserType;
import dev.chojo.ember.feature.inventory.entity.BorrowedItem;
import dev.chojo.ember.feature.inventory.entity.BorrowedPiece;
import dev.chojo.ember.feature.inventory.entity.Glyph;
import dev.chojo.ember.feature.inventory.entity.Inventory;
import dev.chojo.ember.feature.inventory.entity.InventoryItem;
import dev.chojo.ember.feature.inventory.entity.InventoryItemHistory;
import dev.chojo.ember.feature.inventory.entity.InventoryItemMetadata;
import dev.chojo.ember.feature.inventory.entity.InventoryRequirement;
import dev.chojo.ember.feature.inventory.entity.InventorySize;
import dev.chojo.ember.feature.inventory.entity.InventorySummary;
import dev.chojo.ember.feature.inventory.entity.InventoryType;
import dev.chojo.ember.feature.inventory.entity.ItemCustody;
import dev.chojo.ember.feature.inventory.entity.ItemOwner;
import dev.chojo.ember.feature.inventory.entity.ItemPresentation;
import dev.chojo.ember.feature.inventory.entity.MemberInventoryEntry;
import dev.chojo.ember.feature.inventory.entity.MemberLoanEntry;
import dev.chojo.ember.feature.inventory.entity.SwitchBlocker;
import dev.chojo.ember.feature.inventory.entity.SwitchBlockerKind;
import dev.chojo.ember.feature.inventory.entity.VisibleRequirement;
import dev.chojo.ember.util.sql.MemberNameSql;
import dev.chojo.ember.util.sql.SqlSupport;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import static de.chojo.sadu.queries.api.call.Call.call;
import static de.chojo.sadu.queries.api.query.Query.query;
import static de.chojo.sadu.queries.converter.StandardValueConverter.INSTANT_TIMESTAMP;

/**
 * Repository for managing inventories, their items, sizes, history entries, and requirements.
 */
@Singleton
public class InventoryRepository {
    private static final String INVENTORY_COLUMNS =
            "id, station_id, name, inventory_type, has_sizes, homogeneous, borrowed, icon, color, picture_key, description";
    private static final String INVENTORY_SIZE_COLUMNS = "id, inventory_id, label, position, note";
    private static final String INVENTORY_ITEM_COLUMNS =
            "id, inventory_id, internal_id, name, size_id, art_id, metadata, assigned_to, lost_at, lost_note, lost_note_by, owner_kind, owner_cluster_id, owner_station_id, loan_request_item_id, custody, custody_station_id, custody_partner_station_id, custody_movement_id, container_id, defect_at, defect_note, defect_by, last_container_id";
    private static final String INVENTORY_ITEM_HISTORY_COLUMNS =
            "id, item_id, member_id, member_name, given_out, returned, corrected";
    private static final String INVENTORY_REQUIREMENT_COLUMNS =
            "id, inventory_id, user_type, group_id, station_group_id, quantity, position";

    /**
     * Finds an inventory by its ID.
     *
     * @param id the inventory ID
     * @return the inventory, or empty if not found
     */
    public Optional<Inventory> findById(int id) {
        return SqlSupport.findById("inventory", INVENTORY_COLUMNS, id, Inventory.map());
    }

    /**
     * Several inventories at once.
     *
     * @param ids the inventory IDs
     * @return the inventories found, by id
     */
    public Map<Integer, Inventory> findByIds(Collection<Integer> ids) {
        if (ids.isEmpty()) return Map.of();
        return query("SELECT %s FROM inventory WHERE id = ANY(:ids::INT[]);", INVENTORY_COLUMNS)
                .single(call().bind("ids", List.copyOf(ids), PostgreSqlTypes.INTEGER))
                .map(Inventory.map())
                .all()
                .stream()
                .collect(Collectors.toMap(Inventory::id, Function.identity()));
    }

    /**
     * The names of several pieces at once.
     *
     * @param ids the pieces
     * @return each name found, by the piece's id
     */
    public Map<Integer, String> findItemNamesByIds(Collection<Integer> ids) {
        if (ids.isEmpty()) return Map.of();
        return query("SELECT id, name FROM inventory_item WHERE id = ANY(:ids::INT[]);")
                .single(call().bind("ids", List.copyOf(ids), PostgreSqlTypes.INTEGER))
                .map(row -> Map.entry(row.getInt("id"), row.getString("name")))
                .all()
                .stream()
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
    }

    /**
     * Finds all inventories belonging to a station.
     *
     * @param stationId the station ID
     * @return list of inventories for the station
     */
    public List<Inventory> findByStation(int stationId) {
        return query("""
                SELECT %s FROM inventory WHERE station_id = :station_id;""", INVENTORY_COLUMNS)
                .single(call().bind("station_id", stationId))
                .map(Inventory.map())
                .all();
    }

    /**
     * The inventories of a station with the figures the overview shows beside each.
     *
     * <p>What is counted is the stock, the same list the inventory itself opens on, so the number on
     * the tile and the rows behind it cannot show different things.
     */
    public List<InventorySummary> findSummariesByStation(int stationId) {
        return query(
                        """
                SELECT %s,
                       coalesce(counts.item_count, 0) AS item_count,
                       coalesce(counts.lost_count, 0) AS lost_count,
                       coalesce(proc.procurement_count, 0) AS procurement_count,
                       coalesce(lent.lent_out_count, 0) AS lent_out_count,
                       coalesce(arts.art_count, 0) AS art_count
                FROM inventory i
                LEFT JOIN (
                    SELECT ii.inventory_id,
                           count(*) AS item_count,
                           count(*) FILTER (WHERE ii.lost_at IS NOT NULL) AS lost_count
                    FROM inventory_item ii
                    %s
                    WHERE %s
                    GROUP BY ii.inventory_id
                ) counts ON counts.inventory_id = i.id
                LEFT JOIN (
                    SELECT inventory_id,
                           count(*) AS procurement_count
                    FROM equipment_procurement
                    WHERE fulfilled_at IS NULL
                    GROUP BY inventory_id
                ) proc ON proc.inventory_id = i.id
                LEFT JOIN (
                    SELECT li.inventory_id,
                           count(la.item_id) AS lent_out_count
                    FROM lending_request_item li
                    JOIN lending_request lr ON lr.id = li.request_id
                    JOIN lending_request_item_assignment la ON la.request_item_id = li.id
                    WHERE %s
                    GROUP BY li.inventory_id
                ) lent ON lent.inventory_id = i.id
                LEFT JOIN (
                    SELECT inventory_id,
                           count(*) AS art_count
                    FROM inventory_art
                    GROUP BY inventory_id
                ) arts ON arts.inventory_id = i.id
                WHERE i.station_id = :station_id
                ORDER BY i.name;""",
                        SqlSupport.alias("i", INVENTORY_COLUMNS),
                        ItemCustodySql.joinInventory("ii", "iinv"),
                        ItemCustodySql.stockOf("ii", "iinv"),
                        ItemCustodySql.loanHoldsOn("lr", ItemCustodySql.loanDay("lr"), ItemCustodySql.loanDay("lr")))
                .single(call().bind("station_id", stationId))
                .map(InventorySummary.map())
                .all();
    }

    /**
     * Creates a new inventory holding one thing in many copies.
     *
     * <p>That is the permissive kind, the one every inventory that existed before the distinction was
     * drawn became, so it is what a caller with no opinion gets.
     *
     * @param stationId     the station ID
     * @param name          the inventory name
     * @param inventoryType the inventory type
     * @param hasSizes      whether the inventory supports sizes
     * @return the created inventory
     */
    public Inventory create(int stationId, String name, InventoryType inventoryType, boolean hasSizes) {
        return create(stationId, name, inventoryType, hasSizes, true);
    }

    /**
     * Creates a new inventory for a station.
     *
     * @param stationId     the station ID
     * @param name          the inventory name
     * @param inventoryType the inventory type
     * @param hasSizes      whether the inventory supports sizes
     * @param homogeneous   whether it holds one thing in many copies rather than a drawer of different things
     * @return the created inventory
     */
    public Inventory create(
            int stationId, String name, InventoryType inventoryType, boolean hasSizes, boolean homogeneous) {
        return create(stationId, name, inventoryType, hasSizes, homogeneous, false, Glyph.NONE);
    }

    /**
     * Creates a new inventory for a station, with the picture it is drawn with.
     *
     * @param stationId     the station ID
     * @param name          the inventory name
     * @param inventoryType the inventory type
     * @param hasSizes      whether the inventory supports sizes
     * @param homogeneous   whether it holds one thing in many copies rather than a drawer of different things
     * @param glyph         the picture every piece of it is drawn with
     * @return the created inventory
     */
    public Inventory create(
            int stationId,
            String name,
            InventoryType inventoryType,
            boolean hasSizes,
            boolean homogeneous,
            Glyph glyph) {
        return create(stationId, name, inventoryType, hasSizes, homogeneous, false, glyph);
    }

    /**
     * Creates a new inventory for a station, marking whether it is the station's shelf for gear
     * belonging to somebody else.
     *
     * @param stationId     the station ID
     * @param name          the inventory name
     * @param inventoryType the inventory type
     * @param hasSizes      whether the inventory supports sizes
     * @param homogeneous   whether it holds one thing in many copies rather than a drawer of different things
     * @param borrowed      whether this is the station's one shelf for borrowed gear
     * @param glyph         the picture every piece of it is drawn with
     * @return the created inventory
     */
    public Inventory create(
            int stationId,
            String name,
            InventoryType inventoryType,
            boolean hasSizes,
            boolean homogeneous,
            boolean borrowed,
            Glyph glyph) {
        return SqlSupport.insertReturning(
                """
                INSERT INTO inventory(station_id, name, inventory_type, has_sizes, homogeneous, borrowed, icon, color)
                VALUES(:station_id, :name, :inventory_type, :has_sizes, :homogeneous, :borrowed, :icon, :color)
                RETURNING %s;""",
                call().bind("station_id", stationId)
                        .bind("name", name)
                        .bind("inventory_type", inventoryType)
                        .bind("has_sizes", hasSizes)
                        .bind("homogeneous", homogeneous)
                        .bind("borrowed", borrowed)
                        .bind("icon", glyph.icon())
                        .bind("color", glyph.color()),
                Inventory.map(),
                INVENTORY_COLUMNS);
    }

    /**
     * Sets the storage key of an inventory's photo.
     *
     * @param id         the inventory
     * @param pictureKey the new key, or {@code null} for no photo
     * @return whether the inventory was there to change
     */
    public boolean setPictureKey(int id, @Nullable String pictureKey) {
        return query("UPDATE inventory SET picture_key = :picture_key WHERE id = :id;")
                .single(call().bind("id", id).bind("picture_key", pictureKey))
                .update()
                .changed();
    }

    /**
     * Sets what partner stations read about an inventory.
     *
     * @param id          the inventory
     * @param description the text in Markdown, empty for none
     * @return whether the inventory was there to change
     */
    public boolean setDescription(int id, String description) {
        return query("UPDATE inventory SET description = :description WHERE id = :id;")
                .single(call().bind("id", id).bind("description", description))
                .update()
                .changed();
    }

    /**
     * Sets what partner stations read about a single piece.
     *
     * @param itemId      the piece
     * @param description the text in Markdown, empty for none
     * @return whether the piece was there to change
     */
    public boolean setItemDescription(int itemId, String description) {
        return query("UPDATE inventory_item SET description = :description WHERE id = :id;")
                .single(call().bind("id", itemId).bind("description", description))
                .update()
                .changed();
    }

    /**
     * Sets the storage key of a piece's own photo.
     *
     * @param itemId     the piece
     * @param pictureKey the new key, or {@code null} for no photo of its own
     * @return whether the piece was there to change
     */
    public boolean setItemPictureKey(int itemId, @Nullable String pictureKey) {
        return query("UPDATE inventory_item SET picture_key = :picture_key WHERE id = :id;")
                .single(call().bind("id", itemId).bind("picture_key", pictureKey))
                .update()
                .changed();
    }

    /**
     * A piece's own text and photo.
     *
     * @param itemId the piece
     * @return them, or nothing where the piece is not there
     */
    public Optional<ItemPresentation> findItemPresentation(int itemId) {
        return query("SELECT id, description, picture_key FROM inventory_item WHERE id = :id;")
                .single(call().bind("id", itemId))
                .map(ItemPresentation.map())
                .first();
    }

    /**
     * The own text and photo of every piece of an inventory, for the screens that list them together.
     *
     * @param inventoryId the inventory
     * @return one entry per piece
     */
    public List<ItemPresentation> findItemPresentations(int inventoryId) {
        return query("SELECT id, description, picture_key FROM inventory_item WHERE inventory_id = :inventory_id;")
                .single(call().bind("inventory_id", inventoryId))
                .map(ItemPresentation.map())
                .all();
    }

    /**
     * The descriptions and photos of the pieces of every inventory of a station.
     *
     * @param stationId the station
     * @return the presentations by piece id
     */
    public Map<Integer, ItemPresentation> findItemPresentationsByStation(int stationId) {
        return query("""
                SELECT id, description, picture_key FROM inventory_item
                WHERE inventory_id IN (SELECT id FROM inventory WHERE station_id = :station_id);""").single(call().bind("station_id", stationId)).map(ItemPresentation.map()).all().stream()
                .collect(Collectors.toMap(ItemPresentation::itemId, Function.identity()));
    }

    /**
     * The keys of the photos pieces of an inventory carry of their own.
     *
     * @param inventoryId the inventory
     * @return the keys, empty where no piece has one
     */
    public List<String> itemPictureKeys(int inventoryId) {
        return query("""
                SELECT picture_key FROM inventory_item
                WHERE inventory_id = :inventory_id AND picture_key IS NOT NULL;""")
                .single(call().bind("inventory_id", inventoryId))
                .map(row -> row.getString("picture_key"))
                .all();
    }

    /**
     * The station's one shelf for gear belonging to somebody else, when it has one.
     *
     * @param stationId the station ID
     * @return the borrowed inventory, or empty when no handover has created one yet
     */
    public Optional<Inventory> findBorrowedInventory(int stationId) {
        return query("""
                SELECT %s FROM inventory WHERE station_id = :station_id AND borrowed;""", INVENTORY_COLUMNS)
                .single(call().bind("station_id", stationId))
                .map(Inventory.map())
                .first();
    }

    /** The instance setting that makes ids of pieces unique across all stations, read inside the id queries. */
    public static final String UNIQUE_IDS_ACROSS_INSTANCE = "inventory_ids_unique_across_instance";

    /**
     * Whether ids have to be unique for pieces of the inventory, through its own switch or the instance
     * setting.
     */
    public boolean idsMustBeUnique(int inventoryId) {
        return query("""
                        SELECT coalesce((SELECT unique_internal_ids FROM inventory WHERE id = :id), TRUE)
                            OR coalesce((SELECT value FROM application_setting WHERE key = :setting), 'false') = 'true'
                            AS must_be_unique;""")
                .single(call().bind("id", inventoryId).bind("setting", UNIQUE_IDS_ACROSS_INSTANCE))
                .map(row -> row.getBoolean("must_be_unique"))
                .first()
                .orElse(true);
    }

    /**
     * Whether no two pieces of the inventory may carry the same id.
     */
    public boolean findUniqueInternalIds(int inventoryId) {
        return query("SELECT unique_internal_ids FROM inventory WHERE id = :id;")
                .single(call().bind("id", inventoryId))
                .map(row -> row.getBoolean("unique_internal_ids"))
                .first()
                .orElse(true);
    }

    /**
     * Switches whether no two pieces of the inventory may carry the same id.
     *
     * @return {@code true} if the inventory was found
     */
    public boolean setUniqueInternalIds(int inventoryId, boolean unique) {
        return query("UPDATE inventory SET unique_internal_ids = :unique WHERE id = :id;")
                .single(call().bind("unique", unique).bind("id", inventoryId))
                .update()
                .changed();
    }

    /**
     * Another piece that carries an id where the rules want it unique: within the inventory when the
     * inventory asks for it, anywhere on the instance when the instance setting asks for it. Ids are
     * compared without case and surrounding spaces; a piece of the same inventory is named first.
     *
     * @param inventoryId the inventory the piece is or will be in
     * @param selfId      the piece itself when it is being changed, {@code null} when it is new
     * @param internalId  the id it is to carry
     * @return the piece already carrying it, if any
     */
    public Optional<IdHolder> findIdHolder(int inventoryId, @Nullable Integer selfId, String internalId) {
        return query("""
                        SELECT o.id, o.name, o.internal_id, o.inventory_id, inv.station_id, inv.name AS inventory_name,
                               (SELECT station_id FROM inventory WHERE id = :inventory_id) AS asking_station_id
                          FROM inventory_item o
                          JOIN inventory inv ON inv.id = o.inventory_id
                         WHERE o.internal_id IS NOT NULL
                           AND btrim(o.internal_id) <> ''
                           AND lower(btrim(o.internal_id)) = lower(btrim(:internal_id))
                           AND o.id IS DISTINCT FROM :self_id
                           AND ((o.inventory_id = :inventory_id
                                     AND (SELECT unique_internal_ids FROM inventory WHERE id = :inventory_id))
                                OR coalesce((SELECT value FROM application_setting WHERE key = :setting), 'false')
                                   = 'true')
                         ORDER BY (o.inventory_id = :inventory_id) DESC, o.id
                         LIMIT 1;""")
                .single(call().bind("internal_id", internalId)
                        .bind("self_id", selfId)
                        .bind("inventory_id", inventoryId)
                        .bind("setting", UNIQUE_IDS_ACROSS_INSTANCE))
                .map(row -> new IdHolder(
                        row.getInt("id"),
                        row.getString("name"),
                        row.getString("internal_id"),
                        row.getInt("inventory_id"),
                        row.getString("inventory_name"),
                        row.getInt("station_id"),
                        row.getInt("asking_station_id")))
                .first();
    }

    /**
     * The pieces of the inventory whose id another piece also carries where the rules want it unique:
     * within the inventory when it asks for that, anywhere on the instance when the instance does.
     */
    public List<Integer> findPiecesWithDuplicateIds(int inventoryId) {
        return query("""
                        SELECT i.id
                          FROM inventory_item i
                         WHERE i.inventory_id = :inventory_id
                           AND i.internal_id IS NOT NULL
                           AND btrim(i.internal_id) <> ''
                           AND EXISTS (SELECT 1
                                         FROM inventory_item o
                                        WHERE o.id <> i.id
                                          AND o.internal_id IS NOT NULL
                                          AND btrim(o.internal_id) <> ''
                                          AND lower(btrim(o.internal_id)) = lower(btrim(i.internal_id))
                                          AND ((o.inventory_id = i.inventory_id
                                                    AND (SELECT unique_internal_ids FROM inventory WHERE id = :inventory_id))
                                               OR coalesce((SELECT value FROM application_setting WHERE key = :setting),
                                                           'false') = 'true'))
                         ORDER BY i.id;""")
                .single(call().bind("inventory_id", inventoryId).bind("setting", UNIQUE_IDS_ACROSS_INSTANCE))
                .map(row -> row.getInt("id"))
                .all();
    }

    /**
     * How many ids, compared without case and surrounding spaces, more than one piece of the instance
     * carries.
     */
    public int countIdsTakenTwice() {
        return query("""
                        SELECT count(*) AS taken_twice
                          FROM (SELECT lower(btrim(internal_id))
                                  FROM inventory_item
                                 WHERE internal_id IS NOT NULL AND btrim(internal_id) <> ''
                                 GROUP BY lower(btrim(internal_id))
                                HAVING count(*) > 1) twice;""").single().map(row -> row.getInt("taken_twice")).first().orElse(0);
    }

    /**
     * A piece already carrying an id.
     *
     * @param itemId        the piece
     * @param name          what it is called
     * @param internalId    the id as it carries it
     * @param inventoryId   its inventory
     * @param inventoryName what that inventory is called
     * @param stationId     the station the inventory belongs to
     * @param askingStationId the station of the inventory the id was asked for
     */
    public record IdHolder(
            int itemId,
            String name,
            String internalId,
            int inventoryId,
            String inventoryName,
            int stationId,
            int askingStationId) {
        /** Whether the piece belongs to another station than the one asking, so nothing of it may be named. */
        public boolean elsewhere() {
            return stationId != askingStationId;
        }
    }

    /**
     * Updates an existing inventory.
     *
     * @param id            the inventory ID
     * @param name          the new name
     * @param inventoryType the new inventory type
     * @param hasSizes      whether the inventory supports sizes
     * @param homogeneous   whether it holds one thing in many copies rather than a drawer of different things
     * @param glyph         the picture every piece of it is drawn with
     * @return {@code true} if the inventory was updated
     */
    public boolean update(
            int id, String name, InventoryType inventoryType, boolean hasSizes, boolean homogeneous, Glyph glyph) {
        return query("""
                UPDATE inventory
                SET name           = :name,
                    inventory_type = :inventory_type,
                    has_sizes      = :has_sizes,
                    homogeneous    = :homogeneous,
                    icon           = :icon,
                    color          = :color
                WHERE id = :id;""")
                .single(call().bind("name", name)
                        .bind("inventory_type", inventoryType)
                        .bind("has_sizes", hasSizes)
                        .bind("homogeneous", homogeneous)
                        .bind("icon", glyph.icon())
                        .bind("color", glyph.color())
                        .bind("id", id))
                .update()
                .changed();
    }

    /**
     * Rewrites who owns every item of an inventory, for the switch to holding one owner's gear.
     *
     * <p>Borrowed gear is left alone: a partner's radio stays the partner's whatever the shelf it
     * sits on is called. The owning body is written and cleared together with the kind, because
     * only cluster-owned rows may name one.
     *
     * @param inventoryId    the inventory whose items are rewritten
     * @param ownerKind      the owner the inventory holds gear of from now on
     * @param ownerClusterId the owning body when it runs on this instance, only ever set for CLUSTER
     * @return how many items now show something new
     */
    public int restampOwners(int inventoryId, ItemOwner ownerKind, @Nullable Integer ownerClusterId) {
        return query("""
                UPDATE inventory_item
                SET owner_kind       = :owner_kind,
                    owner_cluster_id = :owner_cluster_id
                WHERE inventory_id = :inventory_id
                  AND owner_kind <> 'PARTNER_STATION'
                  AND (owner_kind <> :owner_kind OR owner_cluster_id IS DISTINCT FROM :owner_cluster_id);""")
                .single(call().bind("owner_kind", ownerKind)
                        .bind("owner_cluster_id", ownerClusterId)
                        .bind("inventory_id", inventoryId))
                .update()
                .rows();
    }

    /**
     * Gives one piece resting in the station's store another owner, and the custody that goes with it: the
     * station's own gear rests in its own store, somebody else's is held at the station.
     *
     * @param itemId         the piece
     * @param ownerKind      the station or the association
     * @param ownerClusterId the owning body when it runs on this instance, only ever set for CLUSTER
     * @param stationId      the station whose store it rests in
     * @return whether the piece changed
     */
    public boolean reown(int itemId, ItemOwner ownerKind, @Nullable Integer ownerClusterId, int stationId) {
        boolean heldByStation = ownerKind != ItemOwner.STATION;
        return query("""
                UPDATE inventory_item
                SET owner_kind         = :owner_kind,
                    owner_cluster_id   = :owner_cluster_id,
                    custody            = :custody,
                    custody_station_id = :custody_station_id
                WHERE id = :id;""")
                .single(call().bind("id", itemId)
                        .bind("owner_kind", ownerKind)
                        .bind("owner_cluster_id", ownerKind == ItemOwner.CLUSTER ? ownerClusterId : null)
                        .bind("custody", heldByStation ? ItemCustody.AT_STATION : ItemCustody.WITH_OWNER)
                        .bind("custody_station_id", heldByStation ? stationId : null))
                .update()
                .changed();
    }

    /**
     * The requirements pointing at an inventory, named well enough to go and deal with.
     *
     * <p>A requirement has no status: it is a standing profile rather than an event, so every one of
     * them counts against a switch, however old.
     *
     * @param inventoryId the inventory ID
     * @return one entry per requirement, labelled with the group or user type it asks of
     */
    public List<SwitchBlocker> findRequirementBlockers(int inventoryId) {
        return query("""
                SELECT r.id, coalesce(g.name, r.user_type, '') AS label
                FROM inventory_requirement r
                LEFT JOIN member_group g ON g.id = r.group_id
                WHERE r.inventory_id = :inventory_id
                ORDER BY r.position, r.id;""")
                .single(call().bind("inventory_id", inventoryId))
                .map(row -> new SwitchBlocker(SwitchBlockerKind.REQUIREMENT, row.getInt("id"), row.getString("label")))
                .all();
    }

    /**
     * The orders on an inventory that nothing has arrived for yet.
     *
     * <p>An order is open while it has no fulfilment time. One fulfilled two years ago is history,
     * and history never blocks.
     *
     * @param inventoryId the inventory ID
     * @return one entry per open order, labelled with who it is for
     */
    public List<SwitchBlocker> findOpenProcurementBlockers(int inventoryId) {
        return query("""
                SELECT p.id,
                       %s AS label
                FROM equipment_procurement p
                LEFT JOIN station_member sm ON sm.id = p.member_id
                LEFT JOIN account a ON a.id = sm.account_id
                WHERE p.inventory_id = :inventory_id AND p.fulfilled_at IS NULL
                ORDER BY p.requested_at;""".formatted(MemberNameSql.ofMemberOrBlank("sm", "a")))
                .single(call().bind("inventory_id", inventoryId))
                .map(row -> new SwitchBlocker(SwitchBlockerKind.PROCUREMENT, row.getInt("id"), row.getString("label")))
                .all();
    }

    /**
     * The exchanges on an inventory that are still walking their flow.
     *
     * <p>An exchange that reached its end, was declined or was called off has stopped moving, and a
     * finished one must not hold an inventory in place forever.
     *
     * @param inventoryId the inventory ID
     * @return one entry per open exchange, labelled with the member it is for
     */
    public List<SwitchBlocker> findOpenExchangeBlockers(int inventoryId) {
        return query("""
                SELECT m.id,
                       %s AS label
                FROM item_movement m
                LEFT JOIN station_member sm ON sm.id = m.member_id
                LEFT JOIN account a ON a.id = sm.account_id
                WHERE m.inventory_id = :inventory_id AND m.purpose = 'EXCHANGE' AND m.state = 'OPEN'
                ORDER BY m.created_at;""".formatted(MemberNameSql.ofMemberOrBlank("sm", "a")))
                .single(call().bind("inventory_id", inventoryId))
                .map(row -> new SwitchBlocker(SwitchBlockerKind.EXCHANGE, row.getInt("id"), row.getString("label")))
                .all();
    }

    /**
     * The sizes an inventory offers, as things that stand in the way of leaving the sized half.
     *
     * @param inventoryId the inventory ID
     * @return one entry per size, labelled with the size itself
     */
    public List<SwitchBlocker> findSizeBlockers(int inventoryId) {
        return findSizes(inventoryId).stream()
                .map(size -> new SwitchBlocker(SwitchBlockerKind.SIZE, size.id(), size.label()))
                .toList();
    }

    /**
     * The kinds of thing an inventory has been given, as things standing in the way of it becoming
     * an inventory of one thing in many copies.
     *
     * <p>The one thing that blocks the move in that direction, and it names them rather than
     * counting them, so somebody reading the refusal can go and clear them.
     *
     * @param inventoryId the inventory ID
     * @return one entry per kind, labelled with the kind's name
     */
    public List<SwitchBlocker> findArtBlockers(int inventoryId) {
        return query("""
                SELECT id, name FROM inventory_art
                WHERE inventory_id = :inventory_id
                ORDER BY position, name;""")
                .single(call().bind("inventory_id", inventoryId))
                .map(row -> new SwitchBlocker(SwitchBlockerKind.ART, row.getInt("id"), row.getString("name")))
                .all();
    }

    /**
     * The sets an inventory holds, which block the move to an inventory of copies the way its kinds do.
     *
     * @param inventoryId the inventory
     * @return one blocker per set
     */
    public List<SwitchBlocker> findSetBlockers(int inventoryId) {
        return query("""
                SELECT id, name FROM inventory_set
                WHERE inventory_id = :inventory_id
                ORDER BY position, name;""")
                .single(call().bind("inventory_id", inventoryId))
                .map(row -> new SwitchBlocker(SwitchBlockerKind.SET, row.getInt("id"), row.getString("name")))
                .all();
    }

    /**
     * Deletes an inventory by its ID.
     *
     * @param id the inventory ID
     * @return {@code true} if the inventory was deleted
     */
    public boolean delete(int id) {
        return SqlSupport.deleteById("inventory", id);
    }

    /**
     * Finds all sizes for an inventory, ordered by position.
     *
     * @param inventoryId the inventory ID
     * @return list of sizes
     */
    public List<InventorySize> findSizes(int inventoryId) {
        return query("""
                SELECT %s FROM inventory_size WHERE inventory_id = :inventory_id ORDER BY position;""", INVENTORY_SIZE_COLUMNS)
                .single(call().bind("inventory_id", inventoryId))
                .map(InventorySize.map())
                .all();
    }

    /**
     * Creates a new size for an inventory.
     *
     * @param inventoryId the inventory ID
     * @param label       the size label
     * @param position    the sort position
     * @param note        an optional note
     */
    public void createSize(int inventoryId, String label, int position, @Nullable String note) {
        query(
                        "INSERT INTO inventory_size(inventory_id, label, position, note) VALUES(:inventory_id, :label, :position, :note);")
                .single(call().bind("inventory_id", inventoryId)
                        .bind("label", label)
                        .bind("position", position)
                        .bind("note", note != null ? note : ""))
                .insert();
    }

    /**
     * Updates an existing inventory size.
     *
     * @param id       the size ID
     * @param label    the new label
     * @param position the new position
     * @param note     the new note
     * @return {@code true} if the size was updated
     */
    public boolean updateSize(int id, String label, int position, String note) {
        return query("UPDATE inventory_size SET label = :label, position = :position, note = :note WHERE id = :id;")
                .single(call().bind("label", label)
                        .bind("position", position)
                        .bind("note", note != null ? note : "")
                        .bind("id", id))
                .update()
                .changed();
    }

    /**
     * Deletes an inventory size by its ID.
     *
     * @param id the size ID
     * @return {@code true} if the size was deleted
     */
    public boolean deleteSize(int id) {
        return SqlSupport.deleteById("inventory_size", id);
    }

    /**
     * Finds an inventory item by its ID.
     *
     * @param id the item ID
     * @return the item, or empty if not found
     */
    public Optional<InventoryItem> findItemById(int id) {
        return SqlSupport.findById("inventory_item", INVENTORY_ITEM_COLUMNS, id, InventoryItem.map());
    }

    /**
     * The station running the inventory an item is defined in. That is the station the item's
     * custody runs through whenever anybody but its owner has it.
     *
     * @param itemId the item ID
     * @return the station ID, or empty if the item is gone
     */
    public Optional<Integer> findStationIdByItem(int itemId) {
        return query("""
                SELECT i.station_id FROM inventory_item ii
                JOIN inventory i ON i.id = ii.inventory_id
                WHERE ii.id = :id;""")
                .single(call().bind("id", itemId))
                .map(row -> row.getInt("station_id"))
                .first();
    }

    /**
     * The scanner lookup: the item a station holds under a scanned code. It reads custody rather
     * than the inventory, so a code on gear the station has already posted back finds nothing here.
     */
    public Optional<InventoryItem> findByInternalId(int stationId, String internalId) {
        return query(
                        """
                SELECT %s FROM inventory_item ii
                %s
                WHERE %s AND ii.internal_id = :internal_id
                LIMIT 1;""",
                        SqlSupport.alias("ii", INVENTORY_ITEM_COLUMNS),
                        ItemCustodySql.joinInventory("ii", "i"),
                        ItemCustodySql.heldBy("ii", "i"))
                .single(call().bind(ItemCustodySql.STATION_BIND, stationId).bind("internal_id", internalId))
                .map(InventoryItem.map())
                .first();
    }

    /**
     * Every piece a station holds under a number somebody typed, ignoring case and the spaces around
     * it.
     *
     * <p>Nothing in the schema makes a number unique, so answering with one of several would let the
     * reader believe there is only one. Every match is returned and whoever reads them decides.
     *
     * @param stationId  the station whose gear is searched
     * @param internalId the number as it was typed
     * @return every piece carrying it, oldest first
     */
    public List<InventoryItem> findAllByInternalId(int stationId, String internalId) {
        return query(
                        """
                SELECT %s FROM inventory_item ii
                %s
                WHERE %s AND lower(btrim(ii.internal_id)) = lower(btrim(:internal_id))
                ORDER BY ii.id ASC;""",
                        SqlSupport.alias("ii", INVENTORY_ITEM_COLUMNS),
                        ItemCustodySql.joinInventory("ii", "i"),
                        ItemCustodySql.heldBy("ii", "i"))
                .single(call().bind(ItemCustodySql.STATION_BIND, stationId).bind("internal_id", internalId))
                .map(InventoryItem.map())
                .all();
    }

    /**
     * Every row of an inventory, whatever state it is in.
     *
     * <p>For readers that answer "what is recorded here": the export, which is read to prove what a
     * station is responsible for. The list a station reads to see its stock is {@link #findStock(int)}
     * and leaves out what is in the post.
     *
     * @param inventoryId the inventory ID
     * @return list of items
     */
    public List<InventoryItem> findItems(int inventoryId) {
        return query("""
                SELECT %s FROM inventory_item WHERE inventory_id = :inventory_id;""", INVENTORY_ITEM_COLUMNS)
                .single(call().bind("inventory_id", inventoryId))
                .map(InventoryItem.map())
                .all();
    }

    /**
     * The stock of an inventory: what the station actually holds of it.
     *
     * <p>A piece on its way to its owner is at neither end, and a piece its owner has taken back is
     * at the other one. Counting either as stock shows that the station has something it cannot lay a hand
     * on, and every figure drawn from the list inherits that. Where such a piece is instead is the
     * movement carrying it, which the overview lists, and the association's own screens for what has
     * gone home.
     *
     * @param inventoryId the inventory ID
     * @return the items that are actually here
     */
    public List<InventoryItem> findStock(int inventoryId) {
        return query(
                        """
                SELECT %s FROM inventory_item ii
                %s
                WHERE ii.inventory_id = :inventory_id AND %s;""",
                        SqlSupport.alias("ii", INVENTORY_ITEM_COLUMNS),
                        ItemCustodySql.joinInventory("ii", "i"),
                        ItemCustodySql.stockOf("ii", "i"))
                .single(call().bind("inventory_id", inventoryId))
                .map(InventoryItem.map())
                .all();
    }

    /**
     * The stock of every inventory of a station, as {@link #findStock(int)} reads it for one.
     *
     * @param stationId the station
     * @return the pieces per inventory id; an inventory without stock is absent
     */
    public Map<Integer, List<InventoryItem>> findStockByStation(int stationId) {
        return query(
                        """
                SELECT %s FROM inventory_item ii
                %s
                WHERE i.station_id = :station_id AND %s;""",
                        SqlSupport.alias("ii", INVENTORY_ITEM_COLUMNS),
                        ItemCustodySql.joinInventory("ii", "i"),
                        ItemCustodySql.stockOf("ii", "i"))
                .single(call().bind("station_id", stationId))
                .map(InventoryItem.map())
                .all()
                .stream()
                .collect(Collectors.groupingBy(InventoryItem::inventoryId, LinkedHashMap::new, Collectors.toList()));
    }

    /**
     * Whether a station holds one piece, by the same rule {@link #findItemsByStation(int)} lists them.
     *
     * @param itemId    the item
     * @param stationId the station asking
     * @return true when the piece is among what the station holds
     */
    public boolean isHeldBy(int itemId, int stationId) {
        return SqlSupport.exists(
                """
                SELECT 1 FROM inventory_item ii
                %s
                WHERE ii.id = :item_id AND %s;""",
                call().bind("item_id", itemId).bind(ItemCustodySql.STATION_BIND, stationId),
                ItemCustodySql.joinInventory("ii", "i"),
                ItemCustodySql.heldBy("ii", "i"));
    }

    /**
     * Every item a station holds, which is not the same as every item it owns.
     */
    public List<InventoryItem> findItemsByStation(int stationId) {
        return query(
                        """
                SELECT %s FROM inventory_item ii
                %s
                WHERE %s;""",
                        SqlSupport.alias("ii", INVENTORY_ITEM_COLUMNS),
                        ItemCustodySql.joinInventory("ii", "i"),
                        ItemCustodySql.heldBy("ii", "i"))
                .single(call().bind(ItemCustodySql.STATION_BIND, stationId))
                .map(InventoryItem.map())
                .all();
    }

    /**
     * The gear a cluster owns that a given station currently holds.
     *
     * <p>The question a release asks. Ownership and custody are separate, so this is neither "everything in
     * that station's inventories" nor "everything the cluster owns": it is the overlap, which is exactly what
     * has to come home when the station stops answering to the cluster.
     *
     * @param clusterId the owning cluster
     * @param stationId the station holding it
     * @return the items to recall
     */
    public List<InventoryItem> findClusterItemsHeldBy(int clusterId, int stationId) {
        return query(
                        """
                SELECT %s FROM inventory_item ii
                %s
                WHERE ii.owner_kind = 'CLUSTER' AND ii.owner_cluster_id = :cluster_id AND %s;""",
                        SqlSupport.alias("ii", INVENTORY_ITEM_COLUMNS),
                        ItemCustodySql.joinInventory("ii", "i"),
                        ItemCustodySql.heldBy("ii", "i"))
                .single(call().bind("cluster_id", clusterId).bind(ItemCustodySql.STATION_BIND, stationId))
                .map(InventoryItem.map())
                .all();
    }

    /**
     * Names the cluster on every piece of gear at a station that was already recorded as the body above it
     * owning, and had nobody to name.
     *
     * <p>One statement, and nothing else moves: the items keep their inventory, their custody, whoever has
     * them and the chains they were walking. All that changes is that the body they already belonged to can
     * now be pointed at, which is the difference between an owner nobody can ask and one who can answer.
     *
     * @param clusterId the cluster the station has joined
     * @param stationId the station joining it
     * @return how many pieces of gear found their owner
     */
    public int adoptClusterItemsAt(int clusterId, int stationId) {
        return query("""
                UPDATE inventory_item ii
                SET owner_cluster_id = :cluster_id
                FROM inventory i
                WHERE i.id = ii.inventory_id
                  AND i.station_id = :station_id
                  AND ii.owner_kind = 'CLUSTER'
                  AND ii.owner_cluster_id IS NULL;""")
                .single(call().bind("cluster_id", clusterId).bind("station_id", stationId))
                .update()
                .rows();
    }

    /**
     * Everything a cluster owns, wherever it currently is.
     *
     * <p>The mirror of {@code findItemsByStation}: that one asks what a station holds, this one asks what a
     * cluster owns. Ownership and custody are separate, so the two lists overlap without either containing
     * the other.
     *
     * @param clusterId the owning cluster
     * @return its items, in store and out at stations alike
     */
    public List<InventoryItem> findItemsOwnedByCluster(int clusterId) {
        return query("""
                SELECT %s FROM inventory_item
                WHERE owner_kind = 'CLUSTER' AND owner_cluster_id = :cluster_id
                ORDER BY name, internal_id;""", INVENTORY_ITEM_COLUMNS)
                .single(call().bind("cluster_id", clusterId))
                .map(InventoryItem.map())
                .all();
    }

    /**
     * How much a cluster owns of each kind of thing, and where those pieces stand.
     *
     * <p>Counted in the database rather than over a list fetched into memory: an association with a few
     * thousand pieces has no use for every row when the question is how many jackets there are. The
     * grouping is the inventory the piece belongs to and the size it is cut to, which is what somebody
     * ordering a batch reads; a size of null is a row from an inventory that keeps none.
     *
     * @param clusterId the owning cluster
     * @return one row per inventory and size, the inventory's name on each
     */
    public List<OwnedCount> countItemsOwnedByCluster(int clusterId) {
        return query("""
                SELECT
                    i.id                                                          AS inventory_id,
                    i.name                                                        AS inventory_name,
                    it.size_id                                                    AS size_id,
                    s.label                                                       AS size_label,
                    count(*)                                                      AS total,
                    count(*) FILTER (WHERE it.custody = 'WITH_OWNER')             AS in_store,
                    count(*) FILTER (WHERE it.custody = 'WITH_MEMBER')            AS with_member,
                    count(*) FILTER (WHERE it.custody IN ('WITH_PARTNER', 'ON_LOAN')) AS lent,
                    count(*) FILTER (WHERE it.custody = 'LOST')                   AS lost,
                    count(*) FILTER (WHERE it.custody IN ('AT_STATION', 'IN_TRANSIT')) AS at_station
                FROM inventory_item it
                JOIN inventory i ON i.id = it.inventory_id
                LEFT JOIN inventory_size s ON s.id = it.size_id
                WHERE it.owner_kind = 'CLUSTER' AND it.owner_cluster_id = :cluster_id
                GROUP BY i.id, i.name, it.size_id, s.label, s.position
                ORDER BY i.name, s.position NULLS FIRST, s.label;""")
                .single(call().bind("cluster_id", clusterId))
                .map(row -> new OwnedCount(
                        row.getInt("inventory_id"),
                        row.getString("inventory_name"),
                        row.getObject("size_id", Integer.class),
                        row.getString("size_label"),
                        row.getInt("total"),
                        row.getInt("in_store"),
                        row.getInt("at_station"),
                        row.getInt("with_member"),
                        row.getInt("lent"),
                        row.getInt("lost")))
                .all();
    }

    /**
     * One kind of thing in one size, and where its pieces stand.
     *
     * @param sizeId    the size, or null for an inventory that keeps none
     * @param inStore   resting in the owner's own store
     * @param atStation at one of its stations, on the way there included
     */
    public record OwnedCount(
            int inventoryId,
            String inventoryName,
            Integer sizeId,
            String sizeLabel,
            int total,
            int inStore,
            int atStation,
            int withMember,
            int lent,
            int lost) {}

    public List<InventorySize> findSizesByStation(int stationId) {
        return query("""
                SELECT %s FROM inventory_size s
                JOIN inventory i ON i.id = s.inventory_id
                WHERE i.station_id = :station_id ORDER BY s.position;""", SqlSupport.alias("s", INVENTORY_SIZE_COLUMNS))
                .single(call().bind("station_id", stationId))
                .map(InventorySize.map())
                .all();
    }

    /**
     * The sizes behind a set of ids, whichever inventory at whichever station declared them.
     *
     * <p>What a cluster owns sits wherever it was handed to, and a size belongs to the inventory that
     * recorded it. Looking sizes up by the station the owner happens to live on therefore finds none of
     * the sizes on gear that is out, which is most of it.
     *
     * @param sizeIds the sizes the items in hand carry
     * @return them, empty when nothing was asked for
     */
    public List<InventorySize> findSizesByIds(Collection<Integer> sizeIds) {
        if (sizeIds == null || sizeIds.isEmpty()) return List.of();
        return query(
                        "SELECT %s FROM inventory_size WHERE id = ANY(:size_ids) ORDER BY position;",
                        INVENTORY_SIZE_COLUMNS)
                .single(call().bind("size_ids", List.copyOf(sizeIds), PostgreSqlTypes.INTEGER))
                .map(InventorySize.map())
                .all();
    }

    /**
     * The pieces a member has handed in for an exchange and not got back yet.
     *
     * <p>They are nobody's while the exchange runs, so nothing that reads the assignment finds them,
     * and a check would report the member short of gear that is merely in the post. For the question
     * "is this member equipped" they still count: a jacket being exchanged is a jacket they have.
     *
     * <p>Only an exchange. A return is meant to end with the member not having it, and gear on its way
     * to them counts when it arrives and not before.
     *
     * @param memberId the member
     * @return the pieces away in an open exchange of theirs
     */
    public List<InventoryItem> findItemsAwayInExchange(int memberId) {
        return query("""
                SELECT %s FROM inventory_item ii
                JOIN item_movement m ON m.outgoing_item_id = ii.id
                WHERE m.state = 'OPEN'
                  AND m.purpose = 'EXCHANGE'
                  AND m.member_id = :member_id
                  AND (ii.assigned_to IS NULL OR ii.assigned_to <> :member_id);""", SqlSupport.alias("ii", INVENTORY_ITEM_COLUMNS))
                .single(call().bind("member_id", memberId))
                .map(InventoryItem.map())
                .all();
    }

    /**
     * What a member is recorded as holding, in the order the pieces were written down.
     *
     * <p>The order is named rather than left to the database, because everything that walks a member's
     * gear walks it in this order: the quick check offers the pieces one after another and reloads the
     * list after every hand-out. Without an order the same walk could offer them in a different order
     * each time it reloaded, which reads as the walk jumping about.
     *
     * @param memberId the member
     * @return their pieces, oldest first
     */
    public List<InventoryItem> findItemsByMember(int memberId) {
        return query("""
                SELECT %s FROM inventory_item WHERE assigned_to = :member_id ORDER BY id;""", INVENTORY_ITEM_COLUMNS)
                .single(call().bind("member_id", memberId))
                .map(InventoryItem.map())
                .all();
    }

    /**
     * The pieces a member holds that already have a movement running on them, each with the movement
     * that runs on it.
     *
     * <p>A piece can only be on one movement at a time, so a screen that offers to raise a second one
     * for it is offering something the station will refuse. What is running is read here so the offer
     * can be left out and the reason put in its place.
     *
     * <p>Unlike a member's own list this asks about the piece rather than about the member: a movement
     * somebody else started on it blocks a second one just as much. Like that list it matches both ends
     * of a movement: the piece asked to be swapped, still on the member until the station takes it, and
     * the one handed over while the chain still waits for the member to confirm it.
     *
     * @param memberId the member being walked
     * @return the open movement, by piece
     */
    public Map<Integer, Integer> findMovingItemsOfMember(int memberId) {
        return query("""
                SELECT DISTINCT ON (ii.id)
                    ii.id AS item_id,
                    m.id AS movement_id
                FROM inventory_item ii
                JOIN item_movement m
                  ON m.state = 'OPEN'
                 AND (m.outgoing_item_id = ii.id OR m.incoming_item_id = ii.id)
                WHERE ii.assigned_to = :member_id
                ORDER BY ii.id, m.id;""")
                .single(call().bind("member_id", memberId))
                .map(row -> Map.entry(row.getInt("item_id"), row.getInt("movement_id")))
                .all()
                .stream()
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
    }

    /**
     * A member's own inventory: what they hold, and nothing else.
     *
     * <p>The assignment alone decides. A piece handed in for an exchange leaves the list at that
     * moment and a replacement joins it when it is handed over, which is what the member experiences
     * and therefore what the list should show. What is between the two is a movement, and the
     * movements of a member are read as movements.
     *
     * <p>The join is for a piece they are holding while something still runs on it, at either end: the
     * one they asked to swap, which is still on them until the station takes it, and the one handed to
     * them, which the chain may still be waiting for them to confirm. The row names the movement so it
     * can show where that stands and why the exchange button is missing. The distinct keeps an item that
     * somehow reached two movements to one line.
     *
     * @param memberId the member
     * @return their items, each with the movement it is on when there is one
     */
    public List<MemberInventoryEntry> findMemberEntries(int memberId) {
        return query("""
                SELECT DISTINCT ON (ii.id)
                    %s,
                    m.id AS movement_id
                FROM inventory_item ii
                LEFT JOIN item_movement m
                       ON m.state = 'OPEN'
                      AND m.member_id = :member_id
                      AND (m.outgoing_item_id = ii.id OR m.incoming_item_id = ii.id)
                WHERE ii.assigned_to = :member_id
                ORDER BY ii.id, m.id;""", SqlSupport.alias("ii", INVENTORY_ITEM_COLUMNS))
                .single(call().bind("member_id", memberId))
                .map(MemberInventoryEntry.map())
                .all();
    }

    /**
     * The pieces out on a running loan to a member, each with its loan, its last day and whether that day
     * has passed at the lending station.
     *
     * @param memberId the member
     * @return the pieces, soonest due first
     */
    public List<MemberLoanEntry> findOnLoanToMember(int memberId) {
        return query("""
                SELECT %s,
                       lr.id                                            AS loan_id,
                       lr.requested_date_to                             AS loan_until,
                       lr.requested_date_to < station_day(s.timezone)   AS loan_overdue
                FROM inventory_item ii
                JOIN lending_request lr ON lr.id = ii.custody_loan_id
                JOIN station s ON s.uid = lr.owning_station_uid
                WHERE ii.custody = 'ON_LOAN'
                  AND lr.status = 'LENT'
                  AND lr.borrower_member_id = :member_id
                ORDER BY lr.requested_date_to, ii.name, ii.id;""", SqlSupport.alias("ii", INVENTORY_ITEM_COLUMNS))
                .single(call().bind("member_id", memberId))
                .map(MemberLoanEntry.map())
                .all();
    }

    public int countItemsByMember(int memberId) {
        return SqlSupport.count(
                "SELECT count(*) FROM inventory_item WHERE assigned_to = :member_id;",
                call().bind("member_id", memberId));
    }

    /**
     * Finds all unassigned and non-lost items in an inventory, ordered by name.
     *
     * @param inventoryId the inventory ID
     * @return list of available items
     */
    public List<InventoryItem> findUnassignedItems(int inventoryId) {
        return query("""
                SELECT %s FROM inventory_item
                WHERE inventory_id = :inventory_id
                  AND %s
                ORDER BY name;""", INVENTORY_ITEM_COLUMNS, ItemCustodySql.freeStock("inventory_item"))
                .single(call().bind("inventory_id", inventoryId))
                .map(InventoryItem.map())
                .all();
    }

    /**
     * The pieces of an inventory that may be handed to a member right now, ordered by name: free stock that
     * no open movement carries and no loan holds.
     *
     * <p>What a picker offers has to be what the custody guard allows, or the reader picks a piece and is
     * refused for it. Free stock alone also offered a piece promised on a planned hand-out or set aside
     * for a partner.
     *
     * @param inventoryId the inventory
     * @return the pieces free to hand out
     */
    public List<InventoryItem> findFreeToHandOut(int inventoryId) {
        return query(
                        """
                SELECT %s FROM inventory_item
                WHERE inventory_id = :inventory_id
                  AND %s
                  AND %s
                  AND %s
                ORDER BY name;""",
                        INVENTORY_ITEM_COLUMNS,
                        ItemCustodySql.freeStock("inventory_item"),
                        ItemCustodySql.notOnAMovement("inventory_item"),
                        ItemCustodySql.notSetAsideForALoan("inventory_item"))
                .single(call().bind("inventory_id", inventoryId))
                .map(InventoryItem.map())
                .all();
    }

    /**
     * The pieces of an inventory a station can lend over some days, before asking which: on the shelf, or
     * out with a partner and coming back, and carried by no open movement, ordered by name.
     *
     * @param inventoryId the inventory
     * @return the pieces
     */
    public List<InventoryItem> findLendable(int inventoryId) {
        return query("""
                SELECT %s FROM inventory_item
                WHERE inventory_id = :inventory_id
                  AND %s
                ORDER BY name;""", INVENTORY_ITEM_COLUMNS, ItemCustodySql.lendable("inventory_item"))
                .single(call().bind("inventory_id", inventoryId))
                .map(InventoryItem.map())
                .all();
    }

    /**
     * The pieces of every inventory of a station it can lend over some days, as
     * {@link #findLendable(int)} reads them for one, by inventory.
     *
     * @param stationId the station
     * @return the pieces per inventory id, each list ordered by name; an inventory with none is absent
     */
    public Map<Integer, List<InventoryItem>> findLendableByStation(int stationId) {
        return query("""
                SELECT %s FROM inventory_item
                WHERE inventory_id IN (SELECT id FROM inventory WHERE station_id = :station_id)
                  AND %s
                ORDER BY name;""", INVENTORY_ITEM_COLUMNS, ItemCustodySql.lendable("inventory_item"))
                .single(call().bind("station_id", stationId))
                .map(InventoryItem.map())
                .all()
                .stream()
                .collect(Collectors.groupingBy(InventoryItem::inventoryId, LinkedHashMap::new, Collectors.toList()));
    }

    /**
     * The free stock of one size in an inventory that no open movement names, ordered by name.
     *
     * @param inventoryId the inventory
     * @param sizeId      the size, or {@code null} for the pieces without one
     * @return the pieces that could be handed out right now
     */
    public List<InventoryItem> findFreeStock(int inventoryId, @Nullable Integer sizeId) {
        return query(
                        """
                SELECT %s FROM inventory_item
                WHERE inventory_id = :inventory_id
                  AND size_id IS NOT DISTINCT FROM :size_id
                  AND %s
                  AND %s
                ORDER BY name;""",
                        INVENTORY_ITEM_COLUMNS,
                        ItemCustodySql.freeStock("inventory_item"),
                        ItemCustodySql.notOnAMovement("inventory_item"))
                .single(call().bind("inventory_id", inventoryId).bind("size_id", sizeId))
                .map(InventoryItem.map())
                .all();
    }

    /**
     * Creates a new inventory item owned by the station running the inventory.
     *
     * @param inventoryId the inventory ID
     * @param internalId  the internal identifier
     * @param name        the item name
     * @param sizeId      the size ID, or {@code null}
     * @param metadata    JSON metadata
     * @return the created item
     */
    public InventoryItem createItem(
            int inventoryId,
            @Nullable String internalId,
            String name,
            @Nullable Integer sizeId,
            @Nullable InventoryItemMetadata metadata) {
        return createItem(inventoryId, internalId, name, sizeId, metadata, ItemOwner.STATION, null);
    }

    /**
     * Creates a new inventory item with a named owner.
     *
     * <p>A new item starts in the store of whoever will hold it, which is not always the owner: gear
     * the station records but does not own is gear the station has, so it starts at the station.
     *
     * @param inventoryId    the inventory ID
     * @param internalId     the internal identifier
     * @param name           the item name
     * @param sizeId         the size ID, or {@code null}
     * @param metadata       JSON metadata
     * @param ownerKind      who owns the item, or {@code null} for the station
     * @param ownerClusterId the owning body when it runs on this instance, only ever set for
     *                       {@link ItemOwner#CLUSTER}
     * @return the created item
     */
    public InventoryItem createItem(
            int inventoryId,
            @Nullable String internalId,
            String name,
            @Nullable Integer sizeId,
            @Nullable InventoryItemMetadata metadata,
            @Nullable ItemOwner ownerKind,
            @Nullable Integer ownerClusterId) {
        return createItem(inventoryId, internalId, name, sizeId, null, metadata, ownerKind, ownerClusterId);
    }

    /**
     * Creates a new inventory item that names the kind of thing it is.
     *
     * <p>Only the paths where somebody is present to say reach this one. The five that stamp the
     * inventory's name on a piece with nobody watching go through the overload above and leave the
     * kind unset, which is not a gap to be filled in later but the ordinary state of most pieces.
     *
     * @param inventoryId    the inventory ID
     * @param internalId     the internal identifier
     * @param name           the item name, which the kind never replaces
     * @param sizeId         the size ID, or {@code null}
     * @param artId          the kind of thing it is, or {@code null} when nobody said
     * @param metadata       JSON metadata
     * @param ownerKind      who owns the item, or {@code null} for the station
     * @param ownerClusterId the owning body when it runs on this instance, only ever set for
     *                       {@link ItemOwner#CLUSTER}
     * @return the created item
     */
    public InventoryItem createItem(
            int inventoryId,
            @Nullable String internalId,
            String name,
            @Nullable Integer sizeId,
            @Nullable Integer artId,
            @Nullable InventoryItemMetadata metadata,
            @Nullable ItemOwner ownerKind,
            @Nullable Integer ownerClusterId) {
        ItemOwner owner = ownerKind != null ? ownerKind : ItemOwner.STATION;
        return writeItem(
                inventoryId,
                internalId,
                name,
                sizeId,
                artId,
                metadata,
                owner,
                owner == ItemOwner.CLUSTER ? ownerClusterId : null,
                null);
    }

    /**
     * Writes down a borrowed copy of a partner's gear at the station that borrowed it.
     *
     * <p>The row is a snapshot taken at handover: the name, the identifier and the fields are copied
     * as they stood and are never touched again, and the row goes away entirely when the gear goes
     * home. It starts in the borrower's store, because a piece that has just been handed over is a
     * piece the borrower has.
     *
     * @param inventoryId       the borrowing station's shelf for gear belonging to somebody else
     * @param piece             the identifier, the name and the fields as they stood at handover
     * @param ownerStationUid   the partner station that owns it
     * @param ownerStationId    that station where it runs on this installation, or {@code null} where
     *                          it runs on another one
     * @param loanRequestItemId the line of the lending request it came in on
     * @return the created item
     */
    public InventoryItem createBorrowedItem(
            int inventoryId,
            BorrowedPiece piece,
            UUID ownerStationUid,
            @Nullable Integer ownerStationId,
            int loanRequestItemId) {
        return writeItem(
                inventoryId,
                piece.internalId(),
                piece.name(),
                null,
                null,
                piece.metadata(),
                ItemOwner.PARTNER_STATION,
                null,
                new PartnerOwner(ownerStationUid, ownerStationId, loanRequestItemId));
    }

    /**
     * The partner a borrowed copy belongs to and the loan line it came on.
     *
     * @param stationUid        the owning station
     * @param stationId         that station where it runs here, or {@code null}
     * @param loanRequestItemId the line of the lending request
     */
    private record PartnerOwner(UUID stationUid, @Nullable Integer stationId, int loanRequestItemId) {}

    /**
     * Inserts an item. Gear the station records but does not own starts held at the station, since
     * the station has no shelf in the owner's store.
     */
    private InventoryItem writeItem(
            int inventoryId,
            @Nullable String internalId,
            String name,
            @Nullable Integer sizeId,
            @Nullable Integer artId,
            @Nullable InventoryItemMetadata metadata,
            ItemOwner owner,
            @Nullable Integer ownerClusterId,
            @Nullable PartnerOwner partner) {
        boolean heldByStation = owner != ItemOwner.STATION;
        return SqlSupport.insertReturning(
                """
                INSERT INTO inventory_item(inventory_id, internal_id, name, size_id, art_id, metadata, owner_kind,
                                           owner_cluster_id, owner_station_id, owner_station_uid,
                                           loan_request_item_id, custody, custody_station_id)
                SELECT :inventory_id, :internal_id, :name, :size_id, :art_id, :metadata::JSONB, :owner_kind,
                       :owner_cluster_id, :owner_station_id, :owner_station_uid::uuid, :loan_request_item_id, :custody,
                       CASE WHEN :held_by_station THEN i.station_id ELSE NULL END
                FROM inventory i
                WHERE i.id = :inventory_id
                RETURNING %s;""",
                call().bind("inventory_id", inventoryId)
                        .bind("internal_id", internalId)
                        .bind("name", name)
                        .bind("size_id", sizeId)
                        .bind("art_id", artId)
                        .bind("metadata", (metadata != null ? metadata : InventoryItemMetadata.empty()).toJson())
                        .bind("owner_kind", owner)
                        .bind("owner_cluster_id", ownerClusterId)
                        .bind("owner_station_id", partner == null ? null : partner.stationId())
                        .bind(
                                "owner_station_uid",
                                partner == null ? null : partner.stationUid(),
                                StandardValueConverter.UUID_STRING)
                        .bind("loan_request_item_id", partner == null ? null : partner.loanRequestItemId())
                        .bind("custody", heldByStation ? ItemCustody.AT_STATION : ItemCustody.WITH_OWNER)
                        .bind("held_by_station", heldByStation),
                InventoryItem.map(),
                INVENTORY_ITEM_COLUMNS);
    }

    /**
     * Lets go of a station that moved to another installation wherever the gear of the stations here
     * names it: a borrowed copy of its gear keeps its owner by uid alone, and gear lent to it names no
     * partner holding it any more, as gear lent to another installation does. Nothing of the other
     * stations then goes when the copy the moved station left here is deleted.
     *
     * @param stationId the copy the moved station left here
     * @return how many pieces let go of it
     */
    public int forgetMovedStation(int stationId) {
        int owned = query("UPDATE inventory_item SET owner_station_id = NULL WHERE owner_station_id = :id;")
                .single(call().bind("id", stationId))
                .update()
                .rows();
        int held = query("""
                UPDATE inventory_item
                SET custody_partner_station_id = NULL
                WHERE custody_partner_station_id = :id;""").single(call().bind("id", stationId)).update().rows();
        return owned + held;
    }

    /**
     * The borrowed copies that came in on one line of a lending request, which is what has to go when
     * that line goes home.
     *
     * @param loanRequestItemId the line of the lending request
     * @return the borrowed rows written for it, empty when the partner is on another instance
     */
    public List<InventoryItem> findBorrowedByLoanItem(int loanRequestItemId) {
        return query("""
                SELECT %s FROM inventory_item WHERE loan_request_item_id = :loan_request_item_id;""", INVENTORY_ITEM_COLUMNS)
                .single(call().bind("loan_request_item_id", loanRequestItemId))
                .map(InventoryItem.map())
                .all();
    }

    /**
     * Every borrowed copy a station is holding, by partner and then by name, named with the partner it
     * belongs to and the day it is due back.
     *
     * <p>An owner on this installation is named as it is called now; one on another installation by
     * the name the borrowing station's partnership with it records.
     *
     * @param stationId the borrowing station
     * @return one row per borrowed piece
     */
    public List<BorrowedItem> findBorrowedItems(int stationId) {
        return query("""
                SELECT %s,
                       ii.owner_station_uid,
                       coalesce(os.name,
                                (SELECT fp.partner_station_name
                                 FROM federation_partner fp
                                 WHERE fp.station_id = inv.station_id
                                   AND fp.partner_station_id = ii.owner_station_uid
                                 ORDER BY fp.status = 'ACTIVE' DESC, fp.id
                                 LIMIT 1),
                                '')            AS owner_station_name,
                       lr.id                   AS loan_request_id,
                       lr.requested_date_to    AS due_on
                FROM inventory_item ii
                JOIN inventory inv ON inv.id = ii.inventory_id
                LEFT JOIN station os ON os.id = ii.owner_station_id
                JOIN lending_request_item lri ON lri.id = ii.loan_request_item_id
                JOIN lending_request lr ON lr.id = lri.request_id
                WHERE inv.station_id = :station_id
                  AND ii.owner_kind = 'PARTNER_STATION'
                ORDER BY owner_station_name, ii.name;""", SqlSupport.alias("ii", INVENTORY_ITEM_COLUMNS))
                .single(call().bind("station_id", stationId))
                .map(BorrowedItem.map())
                .all();
    }

    /**
     * Updates an existing inventory item.
     *
     * @param id         the item ID
     * @param internalId the new internal identifier
     * @param name       the new name
     * @param sizeId     the new size ID, or {@code null}
     * @param artId      the new kind, or {@code null} when the piece is to have none
     * @param metadata   the new JSON metadata
     * @return {@code true} if the item was updated
     */
    public boolean updateItem(
            int id,
            @Nullable String internalId,
            String name,
            @Nullable Integer sizeId,
            @Nullable Integer artId,
            @Nullable InventoryItemMetadata metadata) {
        return query("""
                UPDATE inventory_item
                SET
                    internal_id = :internal_id,
                    name        = :name,
                    size_id     = :size_id,
                    art_id      = :art_id,
                    metadata    = :metadata::JSONB
                WHERE id = :id;""")
                .single(call().bind("internal_id", internalId)
                        .bind("name", name)
                        .bind("size_id", sizeId)
                        .bind("art_id", artId)
                        .bind("metadata", (metadata != null ? metadata : InventoryItemMetadata.empty()).toJson())
                        .bind("id", id))
                .update()
                .changed();
    }

    /**
     * Writes a piece's field values and leaves everything else of it alone.
     *
     * @return {@code true} if the piece was found
     */
    public boolean updateItemMetadata(int id, InventoryItemMetadata metadata) {
        return query("UPDATE inventory_item SET metadata = :metadata::JSONB WHERE id = :id;")
                .single(call().bind("metadata", metadata.toJson()).bind("id", id))
                .update()
                .changed();
    }

    /**
     * Takes a piece's id away.
     *
     * @return {@code true} if the piece carried one
     */
    public boolean clearInternalId(int id) {
        return query("UPDATE inventory_item SET internal_id = NULL WHERE id = :id AND internal_id IS NOT NULL;")
                .single(call().bind("id", id))
                .update()
                .changed();
    }

    /**
     * The pieces of one kind, whatever state they are in.
     *
     * @param artId the kind
     * @return its pieces, in the order a list shows them
     */
    public List<InventoryItem> findItemsOfArt(int artId) {
        return query("""
                SELECT %s FROM inventory_item
                WHERE art_id = :art_id
                ORDER BY name, internal_id, id;""", INVENTORY_ITEM_COLUMNS)
                .single(call().bind("art_id", artId))
                .map(InventoryItem.map())
                .all();
    }

    /**
     * Moves an item into another inventory, keeping the row it has always been.
     *
     * <p>This is the whole point of the statement being an update rather than a delete and an insert:
     * the identifier, the history, the assignment and the custody chain all hang off this row, and
     * recreating the item somewhere else throws every one of them away.
     *
     * <p>The size goes with the move, because the size list belongs to the inventory being left. The
     * caller has either found the same label in the new inventory or has nothing to put there, and
     * either way what arrives here is a size of the target or {@code null}.
     *
     * <p>The kind goes the same way and for the same reason, except that nothing is remapped: a kind
     * belongs to the inventory being left, so a piece arrives in the new drawer without one and
     * somebody says what it is there.
     *
     * @param id          the item ID
     * @param inventoryId the inventory it is moving into
     * @param sizeId      its size in the new inventory, or {@code null} when it has none there
     * @return {@code true} if the item was moved
     */
    public boolean moveItemToInventory(int id, int inventoryId, @Nullable Integer sizeId) {
        return query("""
                UPDATE inventory_item
                SET inventory_id = :inventory_id,
                    size_id      = :size_id,
                    art_id       = NULL
                WHERE id = :id;""")
                .single(call().bind("inventory_id", inventoryId)
                        .bind("size_id", sizeId)
                        .bind("id", id))
                .update()
                .changed();
    }

    /**
     * Writes an item's whole custody at once: who has it, the station the custody runs through, the
     * member holding it and the movement carrying it. The four travel together because the database
     * only accepts them as a consistent set. Writing {@link ItemCustody#LOST} records a loss; nothing
     * else touches the lost timestamp, and a row that carries one is left as it is (see
     * {@link #updateCustodyFoundAgain}).
     *
     * <p>This is the only statement in the codebase that writes any of those columns. Everything
     * that moves an item goes through {@code ItemCustodyService}, which is what keeps the four
     * overlapping signals of the old model from growing back.
     *
     * @param itemId            the item ID
     * @param custody           who has the item now
     * @param custodyStationId  the station the custody runs through, or {@code null}
     * @param assignedTo        the member holding it, or {@code null}
     * @param custodyMovementId the movement carrying it, or {@code null}
     * @return {@code true} if the item row was updated, {@code false} when it was not found or carries a
     *         loss this write does not record
     */
    public boolean updateCustody(
            int itemId,
            ItemCustody custody,
            @Nullable Integer custodyStationId,
            @Nullable Integer assignedTo,
            @Nullable Integer custodyMovementId) {
        return updateCustody(itemId, custody, custodyStationId, assignedTo, custodyMovementId, null);
    }

    /**
     * The same, naming the federation partner that has the item.
     *
     * @param itemId                   the item ID
     * @param custody                  who has the item now
     * @param custodyStationId         the station the custody runs through, or {@code null}
     * @param assignedTo               the member holding it, or {@code null}
     * @param custodyMovementId        the movement carrying it, or {@code null}
     * @param custodyPartnerStationId  the partner holding it, only for {@link ItemCustody#WITH_PARTNER}
     * @return {@code true} if the item row was updated
     */
    public boolean updateCustody(
            int itemId,
            ItemCustody custody,
            @Nullable Integer custodyStationId,
            @Nullable Integer assignedTo,
            @Nullable Integer custodyMovementId,
            @Nullable Integer custodyPartnerStationId) {
        return writeCustody(
                itemId, custody, custodyStationId, assignedTo, custodyMovementId, custodyPartnerStationId, null, false);
    }

    /**
     * Writes that an item is on loan to a member or a guest of the station that lends it.
     *
     * @param itemId           the item ID
     * @param custodyStationId the station that lends it
     * @param loanId           the loan holding it
     * @return {@code true} if the item row was updated
     */
    public boolean updateCustodyOnLoan(int itemId, int custodyStationId, int loanId) {
        return writeCustody(itemId, ItemCustody.ON_LOAN, custodyStationId, null, null, null, loanId, false);
    }

    /**
     * Writes where a missing item is now that it has turned up again, which is the one write that ends a
     * loss.
     *
     * <p>Every other write leaves a missing item alone: {@link #updateCustody} changes nothing on a row
     * that carries a loss unless it records the loss itself. A loss used to be undone by whatever wrote
     * the row next, without anybody saying the piece had been found.
     *
     * @param itemId           the item ID
     * @param custody          who has the item now
     * @param custodyStationId the station the custody runs through, or {@code null}
     * @param assignedTo       the member holding it, or {@code null}
     * @return {@code true} if the item row was updated
     */
    public boolean updateCustodyFoundAgain(
            int itemId, ItemCustody custody, @Nullable Integer custodyStationId, @Nullable Integer assignedTo) {
        return writeCustody(itemId, custody, custodyStationId, assignedTo, null, null, null, true);
    }

    /**
     * The one statement every custody write goes through.
     *
     * <p>A row carrying a loss is written only where the write records a loss or ends it; anything else
     * matches no row and reports that it changed nothing, rather than wiping the loss out.
     *
     * <p>Handing a piece to a member clears the box it lay in. The same statement keeps that box as the
     * piece's last box, so taking it back can put it there again; a piece that lay in no box keeps the
     * last box it remembered.
     *
     * @param foundAgain whether this write ends a loss, which is the only write that clears it
     */
    private boolean writeCustody(
            int itemId,
            ItemCustody custody,
            @Nullable Integer custodyStationId,
            @Nullable Integer assignedTo,
            @Nullable Integer custodyMovementId,
            @Nullable Integer custodyPartnerStationId,
            @Nullable Integer custodyLoanId,
            boolean foundAgain) {
        boolean markLost = custody == ItemCustody.LOST;
        return query("""
                UPDATE inventory_item
                SET custody                    = :custody,
                    custody_station_id         = :custody_station_id,
                    custody_partner_station_id = :custody_partner_station_id,
                    custody_loan_id            = :custody_loan_id,
                    custody_movement_id        = :custody_movement_id,
                    assigned_to                = :assigned_to,
                    lost_at                    = CASE
                                                     WHEN :mark_lost THEN coalesce(lost_at, now())
                                                     WHEN :found_again THEN NULL
                                                     ELSE lost_at
                                                 END,
                    last_container_id          = CASE
                                                     WHEN :assigned_to::int IS NOT NULL AND container_id IS NOT NULL
                                                         THEN container_id
                                                     ELSE last_container_id
                                                 END,
                    container_id               = CASE WHEN :assigned_to::int IS NOT NULL THEN NULL ELSE container_id END
                WHERE id = :id
                  AND (lost_at IS NULL OR :mark_lost OR :found_again);""")
                .single(call().bind("custody", custody)
                        .bind("custody_station_id", custodyStationId)
                        .bind(
                                "custody_partner_station_id",
                                custody == ItemCustody.WITH_PARTNER ? custodyPartnerStationId : null)
                        .bind("custody_loan_id", custody == ItemCustody.ON_LOAN ? custodyLoanId : null)
                        .bind("custody_movement_id", custodyMovementId)
                        .bind("assigned_to", assignedTo)
                        .bind("mark_lost", markLost)
                        .bind("found_again", foundAgain && !markLost)
                        .bind("id", itemId))
                .update()
                .changed();
    }

    /**
     * Whether a loan to a partner station holds a piece today.
     *
     * <p>An agreed loan holds its pieces on its own days, though they stay on the shelf until they are
     * handed over: acting on such a piece then leaves the partner without what it was promised. Gear
     * handed over is held until it is back.
     *
     * @param itemId the piece
     * @return {@code true} when such a loan holds it
     */
    public boolean isSetAsideForALoan(int itemId) {
        return SqlSupport.exists(
                "SELECT 1 FROM inventory_item WHERE id = :item_id AND NOT %s;",
                call().bind("item_id", itemId), ItemCustodySql.notSetAsideForALoan("inventory_item"));
    }

    /**
     * Whether a loan other than the given one holds a piece on any of the given loan's days.
     *
     * <p>A loan acting on the pieces it holds itself is not held up by them; another loan is when it
     * holds the piece on one of those days: an agreed one on its own days, gear handed over until it is
     * back.
     *
     * @param itemId    the piece
     * @param requestId the loan asking
     * @return {@code true} when another such loan holds it
     */
    public boolean isSetAsideForAnotherLoan(int itemId, int requestId) {
        return SqlSupport.exists(
                "SELECT 1 FROM inventory_item WHERE id = :item_id AND NOT %s;",
                call().bind("item_id", itemId).bind("own_loan", requestId),
                ItemCustodySql.notSetAsideForAnotherLoan("inventory_item"));
    }

    /**
     * Writes or clears what was said when the item was reported missing.
     *
     * @param itemId the item ID
     * @param note   what was written, or {@code null} to clear it
     * @param noteBy who wrote it, or {@code null}
     * @return {@code true} if the item row was updated
     */
    public boolean setLostNote(int itemId, @Nullable String note, @Nullable Integer noteBy) {
        return query("""
                UPDATE inventory_item SET lost_note = :note, lost_note_by = :note_by WHERE id = :id;""")
                .single(call().bind("note", note).bind("note_by", noteBy).bind("id", itemId))
                .update()
                .changed();
    }

    /**
     * Marks a piece damaged, or changes the note of one already damaged; when and by whom it was first
     * marked stays.
     *
     * @param itemId the piece
     * @param note   what was written about the damage, or {@code null}
     * @param by     the member who marked it, or {@code null}
     * @return {@code true} if the piece row was updated
     */
    public boolean markDefect(int itemId, @Nullable String note, @Nullable Integer by) {
        return query("""
                UPDATE inventory_item
                SET defect_at = coalesce(defect_at, now()),
                    defect_note = :note,
                    defect_by = CASE WHEN defect_at IS NULL THEN :by ELSE defect_by END
                WHERE id = :id;""")
                .single(call().bind("note", note).bind("by", by).bind("id", itemId))
                .update()
                .changed();
    }

    /**
     * Marks a piece repaired, which clears its damage.
     *
     * @param itemId the piece
     * @return {@code true} if the piece row was updated
     */
    public boolean clearDefect(int itemId) {
        return query("""
                UPDATE inventory_item SET defect_at = NULL, defect_note = NULL, defect_by = NULL WHERE id = :id;""").single(call().bind("id", itemId)).update().changed();
    }

    /**
     * The damaged pieces a station holds, the longest damaged first. A piece given up as lost is not among
     * them: it is gone, whatever state it was in.
     *
     * @param stationId the station
     * @return its damaged pieces
     */
    public List<InventoryItem> findDamagedByStation(int stationId) {
        return query(
                        """
                SELECT %s FROM inventory_item ii
                %s
                WHERE %s AND ii.defect_at IS NOT NULL AND ii.lost_at IS NULL
                ORDER BY ii.defect_at, ii.id;""",
                        SqlSupport.alias("ii", INVENTORY_ITEM_COLUMNS),
                        ItemCustodySql.joinInventory("ii", "i"),
                        ItemCustodySql.heldBy("ii", "i"))
                .single(call().bind(ItemCustodySql.STATION_BIND, stationId))
                .map(InventoryItem.map())
                .all();
    }

    /**
     * Sets or clears the container an item is physically placed in. A container shows where in the
     * store an item is, not who has it, so this leaves the custody alone. An item a member holds
     * has to be taken back first, which the custody service does before it calls this.
     *
     * <p>A piece put into a box forgets the last box it remembered from being handed out; clearing the
     * place leaves that memory alone.
     *
     * @param itemId      the item ID
     * @param containerId the container ID, or {@code null} to clear the location
     * @return {@code true} if the item row was updated
     */
    public boolean setItemContainer(int itemId, @Nullable Integer containerId) {
        return query("""
                UPDATE inventory_item
                SET container_id = :container_id,
                    last_container_id = CASE WHEN :container_id::int IS NULL THEN last_container_id ELSE NULL END
                WHERE id = :id;""")
                .single(call().bind("container_id", containerId).bind("id", itemId))
                .update()
                .changed();
    }

    /**
     * Puts a piece that nobody holds back into the box it remembers from being handed out, and forgets
     * that box. A piece holding no memory, held by a member, or already lying in a box is left as it is.
     *
     * @param itemId the piece
     * @return {@code true} when the piece was put back into its last box
     */
    public boolean returnToLastContainer(int itemId) {
        return query("""
                UPDATE inventory_item
                SET container_id = last_container_id,
                    last_container_id = NULL
                WHERE id = :id
                  AND last_container_id IS NOT NULL
                  AND assigned_to IS NULL
                  AND container_id IS NULL;""").single(call().bind("id", itemId)).update().changed();
    }

    /**
     * Forgets the box a piece remembers from being handed out, for a take-back that offered it and was
     * answered no.
     *
     * @param itemId the piece
     * @return {@code true} if the piece row was updated
     */
    public boolean forgetLastContainer(int itemId) {
        return query("""
                UPDATE inventory_item SET last_container_id = NULL WHERE id = :id;""").single(call().bind("id", itemId)).update().changed();
    }

    /**
     * Returns whether the given station has any item whose internal id matches.
     */
    public boolean itemInternalIdExists(int stationId, String internalId, @Nullable Integer excludeItemId) {
        return SqlSupport.exists(
                """
                SELECT 1 FROM inventory_item ii
                JOIN inventory i ON i.id = ii.inventory_id
                WHERE i.station_id = :station_id
                  AND ii.internal_id = :internal_id
                  AND (:exclude_id::int IS NULL OR ii.id <> :exclude_id)
                LIMIT 1;""",
                call().bind("station_id", stationId)
                        .bind("internal_id", internalId)
                        .bind("exclude_id", excludeItemId));
    }

    /**
     * Deletes an inventory item by its ID.
     *
     * @param id the item ID
     * @return {@code true} if the item was deleted
     */
    public boolean deleteItem(int id) {
        return SqlSupport.deleteById("inventory_item", id);
    }

    /**
     * Finds the assignment history for an item, ordered by most recent first.
     *
     * @param itemId the item ID
     * @return list of history entries
     */
    public List<InventoryItemHistory> findHistory(int itemId) {
        return query("""
                SELECT %s FROM inventory_item_history WHERE item_id = :itemId ORDER BY given_out DESC;""", INVENTORY_ITEM_HISTORY_COLUMNS)
                .single(call().bind("itemId", itemId))
                .map(InventoryItemHistory.map())
                .all();
    }

    /**
     * Creates a new history entry for an item assignment with the current timestamp.
     *
     * @param itemId     the item ID
     * @param memberId   the member the item is assigned to
     * @param memberName the member's name at the time of assignment
     * @return the created history entry
     */
    public InventoryItemHistory createHistory(int itemId, int memberId, String memberName) {
        return SqlSupport.insertReturning(
                """
                INSERT INTO inventory_item_history(item_id, member_id, member_name)
                VALUES(:itemId, :memberId, :memberName)
                RETURNING %s;""",
                call().bind("itemId", itemId).bind("memberId", memberId).bind("memberName", memberName),
                InventoryItemHistory.map(),
                INVENTORY_ITEM_HISTORY_COLUMNS);
    }

    /**
     * Creates a history entry with explicit given-out and returned timestamps, used for data import.
     *
     * @param itemId     the item ID
     * @param memberId   the member ID
     * @param memberName the member's name
     * @param givenOut   when the item was given out
     * @param returned   when the item was returned
     */
    public void createHistoryWithDates(
            int itemId, int memberId, String memberName, Instant givenOut, @Nullable Instant returned) {
        query("""
                INSERT INTO inventory_item_history(item_id, member_id, member_name, given_out, returned)
                VALUES(:itemId, :memberId, :memberName, :givenOut, :returned);""")
                .single(call().bind("itemId", itemId)
                        .bind("memberId", memberId)
                        .bind("memberName", memberName)
                        .bind("givenOut", givenOut, INSTANT_TIMESTAMP)
                        .bind("returned", returned, INSTANT_TIMESTAMP))
                .insert();
    }

    /**
     * Marks the open history entry for an item and member as returned by setting the returned timestamp.
     *
     * @param itemId   the item ID
     * @param memberId the member ID
     * @return {@code true} if a history entry was updated
     */
    public boolean returnHistory(int itemId, int memberId) {
        return query(
                        "UPDATE inventory_item_history SET returned = now() WHERE item_id = :itemId AND member_id = :memberId AND returned IS NULL;")
                .single(call().bind("itemId", itemId).bind("memberId", memberId))
                .update()
                .changed();
    }

    /**
     * Marks the open history entry for an item and member as a correction, so that closing it reads
     * as putting the record right rather than as the member handing the item back.
     *
     * <p>Written before the spell is closed, while there is still exactly one open entry to hit.
     *
     * @param itemId   the item ID
     * @param memberId the member ID
     * @return {@code true} if a history entry was updated
     */
    public boolean markSpellCorrected(int itemId, int memberId) {
        return query(
                        "UPDATE inventory_item_history SET corrected = TRUE WHERE item_id = :itemId AND member_id = :memberId AND returned IS NULL;")
                .single(call().bind("itemId", itemId).bind("memberId", memberId))
                .update()
                .changed();
    }

    /**
     * Finds all inventory requirements for a station, ordered by position.
     *
     * @param stationId the station ID
     * @return list of requirements
     */
    public List<InventoryRequirement> findAllRequirementsByStation(int stationId) {
        return query("""
                SELECT %s FROM inventory_requirement r JOIN inventory i ON r.inventory_id = i.id WHERE i.station_id = :stationId ORDER BY r.position, r.id;""", SqlSupport.alias("r", INVENTORY_REQUIREMENT_COLUMNS))
                .single(call().bind("stationId", stationId))
                .map(InventoryRequirement.map())
                .all();
    }

    /**
     * The requirements that count for somebody at a station: the station's own, and those the cluster above
     * it has declared.
     *
     * <p>A cluster's requirement is an ordinary row on the cluster's own inventory, so there is nothing to
     * merge here and no name matching to do: the station reads one definition rather than reconciling two. A
     * cluster that does not keep its gear in Ember contributes none, which is what lets a station under such
     * a cluster carry on exactly as it did before.
     *
     * <p>A cluster's requirement may name a group of stations, and then counts only at the stations in it. A
     * station's own requirement never names one, so the same condition leaves every one of those alone.
     *
     * @param stationId the station reading them
     * @return its own and the cluster's, ordered by position
     */
    public List<InventoryRequirement> findRequirementsCountingAt(int stationId) {
        return query("""
                SELECT %s FROM inventory_requirement r
                JOIN inventory i ON r.inventory_id = i.id
                WHERE (i.station_id = :station_id
                   OR i.station_id IN (SELECT c.home_station_id FROM cluster c
                                       JOIN station s ON s.cluster_id = c.id
                                       WHERE s.id = :station_id AND c.uses_inventory))
                  AND (r.station_group_id IS NULL
                       OR EXISTS (SELECT 1 FROM cluster_station_group_membership m
                                  WHERE m.group_id = r.station_group_id AND m.station_id = :station_id))
                ORDER BY r.position, r.id;""", SqlSupport.alias("r", INVENTORY_REQUIREMENT_COLUMNS))
                .single(call().bind("station_id", stationId))
                .map(InventoryRequirement.map())
                .all();
    }

    /**
     * The same list, each row carrying the name of the inventory it points at and whether it came from the
     * cluster.
     *
     * <p>The name travels with the row because a cluster's inventory is not among the station's own, so the
     * screen has nothing to look it up in.
     *
     * @param stationId the station reading them
     * @return its own and the cluster's, ordered by position
     */
    public List<VisibleRequirement> findRequirementsVisibleAt(int stationId) {
        return query("""
                SELECT %s, i.name AS inventory_name, i.station_id <> :station_id AS from_cluster
                FROM inventory_requirement r
                JOIN inventory i ON r.inventory_id = i.id
                WHERE (i.station_id = :station_id
                   OR i.station_id IN (SELECT c.home_station_id FROM cluster c
                                       JOIN station s ON s.cluster_id = c.id
                                       WHERE s.id = :station_id AND c.uses_inventory))
                  AND (r.station_group_id IS NULL
                       OR EXISTS (SELECT 1 FROM cluster_station_group_membership m
                                  WHERE m.group_id = r.station_group_id AND m.station_id = :station_id))
                ORDER BY r.position, r.id;""", SqlSupport.alias("r", INVENTORY_REQUIREMENT_COLUMNS))
                .single(call().bind("station_id", stationId))
                .map(row -> new VisibleRequirement(
                        InventoryRequirement.map().map(row),
                        row.getString("inventory_name"),
                        row.getBoolean("from_cluster")))
                .all();
    }

    /**
     * Creates a new inventory requirement for a role or group.
     *
     * @param inventoryId the inventory ID
     * @param userType    the user type name, or {@code null} for no user type restriction
     * @param groupId        the group ID (0 means no group restriction)
     * @param stationGroupId the group of stations it counts at, or null for every station reading it
     * @param quantity       the required quantity
     * @return the created requirement
     */
    public InventoryRequirement createRequirement(
            int inventoryId,
            @Nullable StationUserType userType,
            int groupId,
            @Nullable Integer stationGroupId,
            int quantity) {
        return SqlSupport.insertReturning(
                """
                INSERT INTO inventory_requirement(inventory_id, user_type, group_id, station_group_id, quantity)
                VALUES(:inventoryId, :userType, :groupId, :stationGroupId, :quantity)
                RETURNING %s;""",
                call().bind("inventoryId", inventoryId)
                        .bind("userType", userType)
                        .bind("groupId", groupId == 0 ? null : groupId)
                        .bind("stationGroupId", stationGroupId)
                        .bind("quantity", quantity),
                InventoryRequirement.map(),
                INVENTORY_REQUIREMENT_COLUMNS);
    }

    /**
     * Updates the quantity of an inventory requirement.
     *
     * @param id       the requirement ID
     * @param quantity the new quantity
     * @return {@code true} if the requirement was updated
     */
    public boolean updateRequirement(int id, int quantity) {
        return query("UPDATE inventory_requirement SET quantity = :quantity WHERE id = :id;")
                .single(call().bind("quantity", quantity).bind("id", id))
                .update()
                .changed();
    }

    /**
     * Updates the display position of an inventory requirement.
     *
     * @param id       the requirement ID
     * @param position the new position
     * @return {@code true} if the requirement was updated
     */
    public boolean updateRequirementPosition(int id, int position) {
        return query("UPDATE inventory_requirement SET position = :position WHERE id = :id;")
                .single(call().bind("position", position).bind("id", id))
                .update()
                .changed();
    }

    /**
     * Deletes an inventory requirement by its ID.
     *
     * @param id the requirement ID
     * @return {@code true} if the requirement was deleted
     */
    public boolean deleteRequirement(int id) {
        return SqlSupport.deleteById("inventory_requirement", id);
    }
}
