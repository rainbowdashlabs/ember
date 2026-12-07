/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.inventory.entity;

/**
 * What a document of an inventory belongs to, from the widest to the narrowest.
 */
public enum InventoryAttachmentLevel {
    /** The inventory as a whole, such as the handling rules of a clothing store. */
    INVENTORY("inventory_id"),
    /** A kind of the inventory, shown on every piece of it, such as the manual of a pump. */
    KIND("art_id"),
    /** One piece, following it wherever it goes, such as the test certificate of one ladder. */
    PIECE("item_id");

    private final String column;

    InventoryAttachmentLevel(String column) {
        this.column = column;
    }

    /** @return the column of {@code inventory_attachment} naming an owner of this level */
    public String column() {
        return column;
    }
}
