/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {LendingAudience, type LendingTerms, type OfferProduct, type OfferShare} from '@/api/generated/schema'
import type {ShareTarget} from '@/api/lending'

/** One row of the offer page: a product, one of its kinds, or one of its pieces. */
export interface OfferRow {
    key: string
    target: ShareTarget
    id: number
    inventoryId: number
    artId: number | null
    name: string
    detail: string
    description: string
    pictureKey: string | null
    share: OfferShare | null
    visible: boolean | null
    /** How far the row sits below its product: 0 for the product, 1 for a kind, 2 for a piece of a kind. */
    depth: number
}

/** What one share control can set. A product has no "as product"; kinds and pieces have no "none". */
export type ShareChoice = 'none' | 'inherit' | 'all' | 'some' | 'withheld'

/** The filters the offer page offers. */
export type OfferFilter = 'all' | 'offered' | 'notOffered' | LendingAudience | 'noDescription' | 'noPicture'

export const OFFER_FILTERS: readonly OfferFilter[] = [
    'all', 'offered', 'notOffered', LendingAudience.PARTNERS, LendingAudience.MEMBERS, LendingAudience.PUBLIC, 'noDescription', 'noPicture',
]

/** The choice a rule written at one level stands for. */
export function choiceOf(share: OfferShare | null, target: ShareTarget): ShareChoice {
    if (!share) return target === 'inventory' ? 'none' : 'inherit'
    if (share.grant === 'WITHHOLD') return target === 'inventory' ? 'none' : 'withheld'
    return share.scope === 'SPECIFIC' ? 'some' : 'all'
}

/**
 * The choices a level offers, in the order they are listed. Only partner stations can be chosen one by one, so the
 * members and the public get no "some".
 */
export function choicesFor(target: ShareTarget, audience: LendingAudience = LendingAudience.PARTNERS): ShareChoice[] {
    const choices: ShareChoice[] = target === 'inventory' ? ['none', 'all', 'some'] : ['inherit', 'all', 'some', 'withheld']
    return audience === LendingAudience.PARTNERS ? choices : choices.filter(choice => choice !== 'some')
}

/** The three levels the station offers gear at, in the order the offer page lists them. */
export const LENDING_AUDIENCES: readonly LendingAudience[] = [LendingAudience.PARTNERS, LendingAudience.MEMBERS, LendingAudience.PUBLIC]

/** The row key the terms of an inventory, a kind or a piece belong to. */
export function termsRowKey(terms: LendingTerms): string {
    if (terms.itemId != null) return `item:${terms.itemId}`
    if (terms.artId != null) return `art:${terms.artId}`
    return `inventory:${terms.inventoryId}`
}

/** The terms of a level by row key. */
export function termsByRow(terms: readonly LendingTerms[]): ReadonlyMap<string, LendingTerms> {
    return new Map(terms.map(entry => [termsRowKey(entry), entry]))
}

/**
 * The terms a row lends on where it has none of its own: those of the nearest row above it that has some, a piece
 * following its kind and then its product, a kind its product.
 */
export function inheritedTerms(row: OfferRow, terms: ReadonlyMap<string, LendingTerms>): LendingTerms | undefined {
    if (row.target === 'inventory') return undefined
    const ofKind = row.target === 'item' && row.artId != null ? terms.get(`art:${row.artId}`) : undefined
    return ofKind ?? terms.get(`inventory:${row.inventoryId}`)
}

/** Whether a level has terms of its own; partners lend without terms. */
export function hasTerms(audience: LendingAudience): boolean {
    return audience !== LendingAudience.PARTNERS
}

/**
 * The product row and the rows below it: each kind followed by its pieces, and in an inventory of
 * different things the pieces without a kind last.
 */
export function rowsOf(product: OfferProduct): OfferRow[] {
    const rows: OfferRow[] = [{
        key: `inventory:${product.inventoryId}`, target: 'inventory', id: product.inventoryId, inventoryId: product.inventoryId,
        artId: null, name: product.name, detail: '', description: product.description, pictureKey: product.pictureKey,
        share: product.share, visible: product.visible, depth: 0,
    }]
    const pieceRow = (piece: OfferProduct['pieces'][number], depth: number): OfferRow => ({
        key: `item:${piece.itemId}`, target: 'item', id: piece.itemId, inventoryId: product.inventoryId, artId: piece.artId,
        name: piece.name, detail: piece.internalId ?? '', description: piece.description, pictureKey: piece.pictureKey,
        share: piece.share, visible: piece.visible, depth,
    })
    for (const kind of product.kinds) {
        rows.push({
            key: `art:${kind.artId}`, target: 'art', id: kind.artId, inventoryId: product.inventoryId, artId: kind.artId,
            name: kind.name, detail: '', description: kind.description, pictureKey: kind.pictureKey, share: kind.share,
            visible: kind.visible, depth: 1,
        })
        rows.push(...product.pieces.filter(piece => piece.artId === kind.artId).map(piece => pieceRow(piece, 2)))
    }
    const kinds = new Set(product.kinds.map(kind => kind.artId))
    rows.push(...product.pieces.filter(piece => piece.artId == null || !kinds.has(piece.artId)).map(piece => pieceRow(piece, 1)))
    return rows
}

/**
 * Whether a product shows under a filter: offered at any of the three levels, at none, at one level named, or
 * lacking a text or a photo.
 */
export function matchesFilter(product: OfferProduct, filter: OfferFilter, levels: OfferLevels): boolean {
    const offeredAt = (audience: LendingAudience) => levels.offered.get(audience)?.has(product.inventoryId) ?? false
    switch (filter) {
        case 'offered': return LENDING_AUDIENCES.some(offeredAt)
        case 'notOffered': return !LENDING_AUDIENCES.some(offeredAt)
        case LendingAudience.PARTNERS:
        case LendingAudience.MEMBERS:
        case LendingAudience.PUBLIC: return offeredAt(filter)
        case 'noDescription': return !product.description.trim()
        case 'noPicture': return !product.pictureKey
        default: return true
    }
}

/**
 * How the station offers its rows at all three levels at once: the rule of every row and which products are on offer,
 * per level, and the terms of the members and the public by row.
 */
export interface OfferLevels {
    shares: ReadonlyMap<LendingAudience, ReadonlyMap<string, OfferShare | null>>
    offered: ReadonlyMap<LendingAudience, ReadonlySet<number>>
    terms: ReadonlyMap<LendingAudience, ReadonlyMap<string, LendingTerms>>
}

/** Nothing known of any level, as the help centre shows a card from its own sample. */
export function noLevels(): OfferLevels {
    return {shares: new Map(), offered: new Map(), terms: new Map()}
}

/**
 * The levels as the offer of each reads them.
 *
 * @param offers the offer of each level, as the station reads it
 * @param terms  the terms of the members and the public
 */
export function levelsOf(
    offers: ReadonlyMap<LendingAudience, readonly OfferProduct[]>,
    terms: ReadonlyMap<LendingAudience, readonly LendingTerms[]>,
): OfferLevels {
    const entries = [...offers.entries()]
    return {
        shares: new Map(entries.map(([audience, products]) =>
            [audience, new Map(products.flatMap(rowsOf).map(row => [row.key, row.share]))])),
        offered: new Map(entries.map(([audience, products]) =>
            [audience, new Set(products.filter(product => product.offered).map(product => product.inventoryId))])),
        terms: new Map([...terms.entries()].map(([audience, list]) => [audience, termsByRow(list)])),
    }
}

/**
 * The rule of a row at one level: what that level's offer read, and where nothing was read the row's own, as the help
 * centre's sample carries it for the partners.
 */
export function shareAt(row: OfferRow, audience: LendingAudience, levels: OfferLevels): OfferShare | null {
    const read = levels.shares.get(audience)
    if (read) return read.get(row.key) ?? null
    return audience === LendingAudience.PARTNERS ? row.share : null
}
