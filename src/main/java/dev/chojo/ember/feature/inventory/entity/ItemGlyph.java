/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.inventory.entity;

import org.jspecify.annotations.Nullable;

/**
 * What a piece is drawn with, as its kind and its inventory set it.
 *
 * @param itemId         the piece
 * @param artIcon        its kind's icon, or {@code null}
 * @param artColor       its kind's colour, or {@code null}
 * @param inventoryIcon  its inventory's icon, or {@code null}
 * @param inventoryColor its inventory's colour, or {@code null}
 * @param homogeneous    whether its inventory holds one thing in many copies
 */
public record ItemGlyph(
        int itemId,
        @Nullable String artIcon,
        @Nullable String artColor,
        @Nullable String inventoryIcon,
        @Nullable String inventoryColor,
        boolean homogeneous) {}
