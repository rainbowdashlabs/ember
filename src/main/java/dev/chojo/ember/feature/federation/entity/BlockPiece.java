/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federation.entity;

import org.jspecify.annotations.Nullable;

/**
 * A piece a block names, with the kind it belongs to.
 *
 * @param blockId the block
 * @param itemId  the piece
 * @param artId   its kind, or {@code null}
 * @param name    what it is called
 */
public record BlockPiece(int blockId, int itemId, @Nullable Integer artId, String name) {}
