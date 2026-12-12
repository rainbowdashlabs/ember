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
export type OfferFilter = 'all' | 'offered' | 'notOffered' | 'noDescription' | 'noPicture'

export const OFFER_FILTERS: readonly OfferFilter[] = ['all', 'offered', 'notOffered', 'noDescription', 'noPicture']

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

/** What the offer page shows of one level beside the one it edits: how each row is offered there. */
export type LevelMarks = ReadonlyMap<string, ShareChoice>

/** How every row of an offer is offered, by row key. */
export function choicesByRow(products: readonly OfferProduct[]): LevelMarks {
    return new Map(products.flatMap(rowsOf).map(row => [row.key, choiceOf(row.share, row.target)]))
}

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

/** The other level with terms, whose price a row shows beside its own. */
export function otherTermsAudience(audience: LendingAudience): LendingAudience {
    return audience === LendingAudience.MEMBERS ? LendingAudience.PUBLIC : LendingAudience.MEMBERS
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

export function matchesFilter(product: OfferProduct, filter: OfferFilter): boolean {
    switch (filter) {
        case 'offered': return product.offered
        case 'notOffered': return !product.offered
        case 'noDescription': return !product.description.trim()
        case 'noPicture': return !product.pictureKey
        default: return true
    }
}

/**
 * The level the offer page edits, with what it shows of the other two: how each row is offered there, the terms of
 * the edited level, and for the members or the public the other one's terms.
 */
export interface OfferLevel {
    audience: LendingAudience
    others: readonly {audience: LendingAudience; marks: LevelMarks}[]
    terms: ReadonlyMap<string, LendingTerms>
    otherTerms: {audience: LendingAudience; terms: ReadonlyMap<string, LendingTerms>} | null
}

/** The partner level alone, with nothing known of the others, as the help centre shows a card. */
export function partnerLevel(): OfferLevel {
    return {audience: LendingAudience.PARTNERS, others: [], terms: new Map(), otherTerms: null}
}

/** Whether a choice puts the row on offer at its level. */
export function offersAt(choice: ShareChoice): boolean {
    return choice === 'all' || choice === 'some'
}
