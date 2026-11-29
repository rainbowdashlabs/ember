/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import type {InventoryItem} from '@/api/generated/schema'
import {pieceLabel} from '@/util/pieceLabel'

/** What a new order starts with when it replaces a lost or damaged piece. */
export interface ReplacementSeed {
    itemId: number
    inventoryId: number
    sizeId: number | null
    memberId: number | null
    notes: string
}

/**
 * The order that replaces a piece: the same inventory and size, for whoever had it, noting what it
 * replaces.
 */
export function replacementOf(item: InventoryItem, notes: (piece: string) => string): ReplacementSeed {
    return {
        itemId: item.id,
        inventoryId: item.inventoryId,
        sizeId: item.sizeId ?? null,
        memberId: item.assignedTo ?? null,
        notes: notes(pieceLabel(item)),
    }
}
