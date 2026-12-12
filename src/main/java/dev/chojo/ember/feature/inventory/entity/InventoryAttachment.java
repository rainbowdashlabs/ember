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
 * A document of an inventory, a kind or a piece: a file of the media library with the label, the order and the
 * visibility its owner gives it.
 *
 * @param id              the document
 * @param level           what it belongs to
 * @param ownerId         the inventory, kind or piece it belongs to
 * @param fileId          the file of the media library
 * @param label           the name it is shown by, or null for the file name
 * @param internal        whether only those who edit the inventory see it
 * @param sharedInLending whether partner stations see it on a kind or piece they can borrow
 * @param sharedPublicly  whether members and the public see it on a kind or piece offered to them
 * @param sortOrder       its place among its owner's documents
 * @param createdAt       when it was hung on its owner
 * @param fileName        the name of the file
 * @param mimeType        the type of the file
 * @param fileSize        the size of the file in bytes
 * @param contentHash     the hash the library addresses the file by
 */
public record InventoryAttachment(
        int id,
        InventoryAttachmentLevel level,
        int ownerId,
        int fileId,
        @Nullable String label,
        boolean internal,
        boolean sharedInLending,
        boolean sharedPublicly,
        int sortOrder,
        Instant createdAt,
        String fileName,
        String mimeType,
        long fileSize,
        String contentHash) {

    /** The columns {@link #map()} reads, for {@code inventory_attachment a} joined with {@code station_file f}. */
    public static final String COLUMNS = """
            a.id, a.inventory_id, a.art_id, a.item_id, a.file_id, a.label, a.internal, a.shared_in_lending,
            a.shared_publicly, a.sort_order, a.created_at, f.file_name, f.mime_type, f.file_size, f.content_hash""";

    /** @return the name it is shown by: its label, or the file name where it has none */
    public String displayName() {
        return label == null || label.isBlank() ? fileName : label;
    }

    /** @return the owner it hangs on */
    public InventoryAttachmentOwner owner() {
        return new InventoryAttachmentOwner(level, ownerId);
    }

    public static RowMapping<InventoryAttachment> map() {
        return row -> {
            Integer inventoryId = row.getObject("inventory_id", Integer.class);
            Integer artId = row.getObject("art_id", Integer.class);
            InventoryAttachmentLevel level;
            int ownerId;
            if (inventoryId != null) {
                level = InventoryAttachmentLevel.INVENTORY;
                ownerId = inventoryId;
            } else if (artId != null) {
                level = InventoryAttachmentLevel.KIND;
                ownerId = artId;
            } else {
                level = InventoryAttachmentLevel.PIECE;
                ownerId = row.getInt("item_id");
            }
            return new InventoryAttachment(
                    row.getInt("id"),
                    level,
                    ownerId,
                    row.getInt("file_id"),
                    row.getString("label"),
                    row.getBoolean("internal"),
                    row.getBoolean("shared_in_lending"),
                    row.getBoolean("shared_publicly"),
                    row.getInt("sort_order"),
                    row.get("created_at", INSTANT_TIMESTAMP),
                    row.getString("file_name"),
                    row.getString("mime_type"),
                    row.getLong("file_size"),
                    row.getString("content_hash"));
        };
    }
}
