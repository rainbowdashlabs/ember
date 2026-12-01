/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {ProcurementStage, type InventoryItem, type ProcurementResponse, type RequiredInventoryItem} from '@/api/generated/schema'
import {pieceLabel} from '@/util/pieceLabel'

/**
 * What a new order starts with when it is placed for one thing in particular: a lost or damaged piece
 * it replaces, or a piece a member is owed and nobody holds for them.
 */
export interface ReplacementSeed {
    /** The piece the order replaces, or null where it fills a gap instead. */
    itemId: number | null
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

/** The order that fills a gap in a member's gear: the required inventory, for that member. */
export function gapOrderOf(requirement: RequiredInventoryItem, memberId: number): ReplacementSeed {
    return {itemId: null, inventoryId: requirement.inventoryId, sizeId: null, memberId, notes: ''}
}

/** How far an open order has come. */
export function stageOf(order: ProcurementResponse): ProcurementStage {
    return order.orderedAt ? ProcurementStage.ORDERED : ProcurementStage.PLANNED
}
