/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.inventory.entity;

/**
 * The inventory, kind or piece a document hangs on.
 *
 * @param level what it is
 * @param id    its id
 */
public record InventoryAttachmentOwner(InventoryAttachmentLevel level, int id) {

    /** @return the inventory as a whole */
    public static InventoryAttachmentOwner inventory(int inventoryId) {
        return new InventoryAttachmentOwner(InventoryAttachmentLevel.INVENTORY, inventoryId);
    }

    /** @return a kind of an inventory */
    public static InventoryAttachmentOwner kind(int artId) {
        return new InventoryAttachmentOwner(InventoryAttachmentLevel.KIND, artId);
    }

    /** @return a single piece */
    public static InventoryAttachmentOwner piece(int itemId) {
        return new InventoryAttachmentOwner(InventoryAttachmentLevel.PIECE, itemId);
    }
}
