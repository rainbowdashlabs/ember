/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.event.events;

import dev.chojo.ember.event.DomainEvent;
import org.jspecify.annotations.Nullable;

/**
 * A piece of the station's gear was newly marked damaged or lost, so the people who look after the
 * inventory can act on it.
 *
 * @param mark        what happened to the piece
 * @param stationId   the station whose list now shows the piece
 * @param inventoryId the inventory the piece belongs to
 * @param itemName    the piece's name
 * @param internalId  the piece's number, or {@code null} where it has none
 * @param markedBy    the member who marked it, or {@code null} where nobody did by hand
 */
public record PieceMarked(
        Mark mark,
        int stationId,
        int inventoryId,
        String itemName,
        @Nullable String internalId,
        @Nullable Integer markedBy)
        implements DomainEvent {

    /** What a piece was marked as. */
    public enum Mark {
        DAMAGED,
        LOST
    }

    /** The piece as a reader finds it on the shelf: its name, followed by its number where it has one. */
    public String pieceLabel() {
        return internalId == null || internalId.isBlank() ? itemName : itemName + " " + internalId;
    }
}
