/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.inventory.repository;

import de.chojo.sadu.postgresql.types.PostgreSqlTypes;
import de.chojo.sadu.queries.api.call.Call;
import dev.chojo.ember.feature.inventory.entity.InventoryAttachment;
import dev.chojo.ember.feature.inventory.entity.InventoryAttachmentOwner;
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
 * The documents of inventories, their kinds and their pieces: files of the media library hung on one of them.
 *
 * <p>Deleting an inventory, a kind or a piece removes its documents with it, never the files in the library.
 */
@Singleton
public class InventoryAttachmentRepository {

    /**
     * The inventory an owner belongs to: the inventory itself, the inventory of a kind, or of a piece. Binds
     * {@code :inventory_id}, {@code :art_id} and {@code :item_id}, one of them set.
     */
    private static final String INVENTORY_OF_OWNER = """
            SELECT coalesce(:inventory_id::int,
                            (SELECT r.inventory_id FROM inventory_art r WHERE r.id = :art_id::int),
                            (SELECT i.inventory_id FROM inventory_item i WHERE i.id = :item_id::int))""";

    /**
     * Hangs a file on an owner, last among its documents.
     *
     * @param owner    the inventory, kind or piece
     * @param fileId   the file of the media library
     * @param label    the name it is shown by, or null
     * @param internal whether only those who edit the inventory see it
     * @return the document as written
     */
    public InventoryAttachment attach(
            InventoryAttachmentOwner owner, int fileId, @Nullable String label, boolean internal) {
        String column = owner.level().column();
        int id = SqlSupport.insertReturning(
                """
                        INSERT INTO inventory_attachment(%1$s, file_id, label, internal, sort_order)
                        VALUES (:owner_id, :file_id, :label, :internal,
                                COALESCE((SELECT MAX(sort_order) + 1 FROM inventory_attachment WHERE %1$s = :owner_id), 0))
                        RETURNING id;""".formatted(column),
                call().bind("owner_id", owner.id())
                        .bind("file_id", fileId)
                        .bind("label", label)
                        .bind("internal", internal),
                row -> row.getInt("id"));
        return findById(id).orElseThrow();
    }

    /**
     * @param id the document
     * @return the document, or empty where there is none
     */
    public Optional<InventoryAttachment> findById(int id) {
        return query("""
                        SELECT %s
                        FROM inventory_attachment a
                            JOIN station_file f ON f.id = a.file_id
                        WHERE a.id = :id;""", InventoryAttachment.COLUMNS)
                .single(call().bind("id", id))
                .map(InventoryAttachment.map())
                .first();
    }

    /**
     * @param owner the inventory, kind or piece
     * @return its documents in their order
     */
    public List<InventoryAttachment> findByOwner(InventoryAttachmentOwner owner) {
        return query("""
                        SELECT %s
                        FROM inventory_attachment a
                            JOIN station_file f ON f.id = a.file_id
                        WHERE a.%s = :owner_id
                        ORDER BY a.sort_order, a.id;""", InventoryAttachment.COLUMNS, owner.level().column())
                .single(call().bind("owner_id", owner.id()))
                .map(InventoryAttachment.map())
                .all();
    }

    /**
     * The documents a piece shows: its own, then those of its kind, then those of its inventory, each in their
     * order.
     *
     * @param itemId the piece
     * @return the documents
     */
    public List<InventoryAttachment> findForPiece(int itemId) {
        return query("""
                        SELECT %s
                        FROM inventory_item i
                            JOIN inventory_attachment a
                                 ON a.item_id = i.id OR a.art_id = i.art_id OR a.inventory_id = i.inventory_id
                            JOIN station_file f ON f.id = a.file_id
                        WHERE i.id = :item_id
                        ORDER BY CASE WHEN a.item_id IS NOT NULL THEN 0 WHEN a.art_id IS NOT NULL THEN 1 ELSE 2 END,
                                 a.sort_order, a.id;""", InventoryAttachment.COLUMNS)
                .single(call().bind("item_id", itemId))
                .map(InventoryAttachment.map())
                .all();
    }

    /**
     * How many documents each kind of an inventory has, as far as a reader sees them.
     *
     * @param inventoryId  the inventory
     * @param withInternal whether internal documents count
     * @return the count by kind, leaving out the kinds without documents
     */
    public Map<Integer, Integer> countsByKind(int inventoryId, boolean withInternal) {
        return query("""
                        SELECT a.art_id, count(*) AS documents
                        FROM inventory_attachment a
                            JOIN inventory_art r ON r.id = a.art_id
                        WHERE r.inventory_id = :inventory_id
                          AND (:with_internal OR NOT a.internal)
                        GROUP BY a.art_id;""")
                .single(call().bind("inventory_id", inventoryId).bind("with_internal", withInternal))
                .map(row -> Map.entry(row.getInt("art_id"), row.getInt("documents")))
                .all()
                .stream()
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
    }

    /**
     * The inventory an owner belongs to.
     *
     * @param owner the inventory, kind or piece
     * @return the inventory, or empty where the owner does not exist
     */
    public Optional<Integer> inventoryOf(InventoryAttachmentOwner owner) {
        return query(INVENTORY_OF_OWNER + " AS inventory_id;")
                .single(bindOwner(owner))
                .map(row -> row.getObject("inventory_id", Integer.class))
                .first();
    }

    /**
     * Writes the label, whether the document is internal and whether lending partners see it. An internal
     * document is never shown in lending, whatever is asked.
     *
     * @param id              the document
     * @param label           the name it is shown by, or null
     * @param internal        whether only those who edit the inventory see it
     * @param sharedInLending whether lending partners see it
     * @param sharedPublicly  whether members and the public see it
     * @return whether the document exists
     */
    public boolean update(
            int id, @Nullable String label, boolean internal, boolean sharedInLending, boolean sharedPublicly) {
        return query("""
                        UPDATE inventory_attachment
                        SET label = :label, internal = :internal, shared_in_lending = :shared AND NOT :internal,
                            shared_publicly = :public AND NOT :internal
                        WHERE id = :id;""")
                .single(call().bind("id", id)
                        .bind("label", label)
                        .bind("internal", internal)
                        .bind("shared", sharedInLending)
                        .bind("public", sharedPublicly))
                .update()
                .changed();
    }

    /**
     * The documents shown in lending of the given kinds and pieces: open and marked for partner stations, or
     * marked public, kinds first, each owner's in their order.
     *
     * @param artIds   the kinds
     * @param itemIds  the pieces
     * @param publicly whether the documents marked public are asked for rather than those for partner stations
     * @return the documents
     */
    public List<InventoryAttachment> findLendable(
            Collection<Integer> artIds, Collection<Integer> itemIds, boolean publicly) {
        if (artIds.isEmpty() && itemIds.isEmpty()) return List.of();
        return query("""
                        SELECT %s
                        FROM inventory_attachment a
                            JOIN station_file f ON f.id = a.file_id
                        WHERE (CASE WHEN :publicly THEN a.shared_publicly ELSE a.shared_in_lending END) AND NOT a.internal
                          AND (a.art_id = ANY(:art_ids) OR a.item_id = ANY(:item_ids))
                        ORDER BY a.item_id IS NOT NULL, a.art_id, a.item_id, a.sort_order, a.id;""", InventoryAttachment.COLUMNS)
                .single(call().bind("art_ids", List.copyOf(artIds), PostgreSqlTypes.INTEGER)
                        .bind("item_ids", List.copyOf(itemIds), PostgreSqlTypes.INTEGER)
                        .bind("publicly", publicly))
                .map(InventoryAttachment.map())
                .all();
    }

    /**
     * The open documents of the given kinds and pieces, whatever they are marked for, kinds first, each owner's in
     * their order.
     *
     * @param artIds  the kinds
     * @param itemIds the pieces
     * @return the documents that are not internal
     */
    public List<InventoryAttachment> findOpen(Collection<Integer> artIds, Collection<Integer> itemIds) {
        if (artIds.isEmpty() && itemIds.isEmpty()) return List.of();
        return query("""
                        SELECT %s
                        FROM inventory_attachment a
                            JOIN station_file f ON f.id = a.file_id
                        WHERE NOT a.internal
                          AND (a.art_id = ANY(:art_ids) OR a.item_id = ANY(:item_ids))
                        ORDER BY a.item_id IS NOT NULL, a.art_id, a.item_id, a.sort_order, a.id;""", InventoryAttachment.COLUMNS)
                .single(call().bind("art_ids", List.copyOf(artIds), PostgreSqlTypes.INTEGER)
                        .bind("item_ids", List.copyOf(itemIds), PostgreSqlTypes.INTEGER))
                .map(InventoryAttachment.map())
                .all();
    }

    /**
     * Writes the order of an owner's documents. Ids of other owners are ignored rather than moved, so a stale
     * screen cannot reorder somebody else's.
     *
     * @param owner         the inventory, kind or piece
     * @param attachmentIds its documents in their new order
     */
    public void reorder(InventoryAttachmentOwner owner, List<Integer> attachmentIds) {
        for (int index = 0; index < attachmentIds.size(); index++) {
            query(
                            "UPDATE inventory_attachment SET sort_order = :sort_order WHERE id = :id AND %s = :owner_id;",
                            owner.level().column())
                    .single(call().bind("id", attachmentIds.get(index))
                            .bind("owner_id", owner.id())
                            .bind("sort_order", index))
                    .update();
        }
    }

    /**
     * Takes a document off its owner, leaving the file in the library. The statement names the owner, so a
     * document of another owner stays.
     *
     * @param owner the inventory, kind or piece
     * @param id    the document
     * @return whether it was taken off
     */
    public boolean detach(InventoryAttachmentOwner owner, int id) {
        return query(
                        "DELETE FROM inventory_attachment WHERE id = :id AND %s = :owner_id;",
                        owner.level().column())
                .single(call().bind("id", id).bind("owner_id", owner.id()))
                .delete()
                .changed();
    }

    private static Call bindOwner(InventoryAttachmentOwner owner) {
        Integer inventoryId = null;
        Integer artId = null;
        Integer itemId = null;
        switch (owner.level()) {
            case INVENTORY -> inventoryId = owner.id();
            case KIND -> artId = owner.id();
            case PIECE -> itemId = owner.id();
        }
        return call().bind("inventory_id", inventoryId).bind("art_id", artId).bind("item_id", itemId);
    }
}
