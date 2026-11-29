/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import type {CreateBlockRequest, InventoryArt, InventoryItem} from '@/api/generated/schema'
import {isAvailable} from '@/api/inventory'

/** How much of a product or kind a block holds back: all of it, a number of its pieces, or chosen pieces. */
export type BlockMode = 'ALL' | 'COUNT' | 'PIECES'

/** What a block being written covers inside one product. */
export interface BlockCover {
    mode: BlockMode
    /** The kind it covers, or null for the whole product; ignored for chosen pieces. */
    artId: number | null
    /** How many pieces, read for a number only. */
    quantity: number
    /** The chosen pieces, read for chosen pieces only. */
    itemIds: number[]
}

/** A kind a block can be narrowed to. */
export interface CoverKind {
    id: number
    name: string
}

/** A piece a block can name. */
export interface CoverPiece {
    id: number
    name: string
    internalId: string | null
    artId: number | null
}

/** A cover of everything, of one kind where one is given. */
export function wholeCover(artId: number | null = null): BlockCover {
    return {mode: 'ALL', artId, quantity: 1, itemIds: []}
}

/** The part of a block request that sets what it covers, for one product. */
export function blockTargetOf(
    inventoryId: number,
    cover: BlockCover,
): Pick<CreateBlockRequest, 'inventoryId' | 'artId' | 'itemIds' | 'quantity'> {
    if (cover.mode === 'PIECES') return {inventoryId, artId: null, itemIds: [...cover.itemIds], quantity: null}
    return {inventoryId, artId: cover.artId, itemIds: [], quantity: cover.mode === 'COUNT' ? cover.quantity : null}
}

/** Whether a cover can be written: a number needs at least one piece, chosen pieces at least one choice. */
export function coverReady(cover: BlockCover): boolean {
    if (cover.mode === 'COUNT') return Number.isInteger(cover.quantity) && cover.quantity >= 1
    if (cover.mode === 'PIECES') return cover.itemIds.length > 0
    return true
}

/** The kinds of a product as a block can be narrowed to them. */
export function coverKindsOf(arts: readonly Pick<InventoryArt, 'id' | 'name'>[]): CoverKind[] {
    return arts.map(art => ({id: art.id, name: art.name}))
}

/**
 * The pieces of a product a block can hold back by name: those free now. Free is read from the custody,
 * not the assignment: gear in transit or already with a partner is not free either.
 */
export function coverPiecesOf(items: readonly InventoryItem[]): CoverPiece[] {
    return items
        .filter(item => isAvailable(item.custody))
        .map(item => ({id: item.id, name: item.name ?? '', internalId: item.internalId ?? null, artId: item.artId ?? null}))
}

/** A piece as the block list shows it, with the station's own number where it has one. */
export function blockPieceLabel(piece: {name: string; internalId?: string | null}): string {
    return piece.internalId ? `${piece.name} (${piece.internalId})` : piece.name
}
