/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.inventory.entity;

import org.jspecify.annotations.Nullable;

/**
 * One part of a set: a kind in a number, or one single piece.
 *
 * @param artId    the kind, or {@code null} for a single piece
 * @param itemId   the single piece, or {@code null} for a kind
 * @param quantity how many of the kind one set holds; one for a single piece
 */
public record InventorySetPart(
        @Nullable Integer artId, @Nullable Integer itemId, int quantity) {

    /**
     * A kind in a number.
     *
     * @param artId    the kind
     * @param quantity how many one set holds
     * @return the part
     */
    public static InventorySetPart kind(int artId, int quantity) {
        return new InventorySetPart(artId, null, quantity);
    }

    /**
     * One single piece.
     *
     * @param itemId the piece
     * @return the part
     */
    public static InventorySetPart piece(int itemId) {
        return new InventorySetPart(null, itemId, 1);
    }
}
