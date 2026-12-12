/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it} from 'vitest'
import type {OfferProduct} from '@/api/generated/schema'
import {choiceOf, choicesByRow, choicesFor, inheritedTerms, matchesFilter, otherTermsAudience, rowsOf, termsByRow} from './offerRows'

function product(overrides: Partial<OfferProduct> = {}): OfferProduct {
    return {
        inventoryId: 1, name: 'Spiele', description: '', pictureKey: null, icon: null, color: null, homogeneous: false,
        pieceCount: 2, share: null, offered: false, visible: null, kinds: [], pieces: [], sets: [], ...overrides,
    }
}

/** How the offer page reads rules into choices, rows and filters. */
describe('offerRows', () => {
    it('reads a rule as the choice it stands for, per level', () => {
        expect(choiceOf(null, 'inventory')).toBe('none')
        expect(choiceOf(null, 'art')).toBe('inherit')
        expect(choiceOf({grant: 'GRANT', scope: 'ALL_PARTNERS', partnerIds: [], groups: []}, 'item')).toBe('all')
        expect(choiceOf({grant: 'GRANT', scope: 'SPECIFIC', partnerIds: [3], groups: []}, 'art')).toBe('some')
        expect(choiceOf({grant: 'WITHHOLD', scope: 'ALL_PARTNERS', partnerIds: [], groups: []}, 'art')).toBe('withheld')
        expect(choiceOf({grant: 'WITHHOLD', scope: 'ALL_PARTNERS', partnerIds: [], groups: []}, 'inventory')).toBe('none')
        expect(choicesFor('inventory')).not.toContain('inherit')
    })

    it('lists each kind followed by its pieces, and pieces without a kind last', () => {
        const piece = (itemId: number, artId: number | null) => ({itemId, name: 'P', internalId: 'SP-1', artId, description: '', pictureKey: 'box', share: null, visible: true})
        const kind = (artId: number) => ({artId, name: 'K', description: '', pictureKey: null, pieceCount: 1, share: null, visible: null})
        const rows = rowsOf(product({kinds: [kind(5), kind(6)], pieces: [piece(9, 6), piece(8, 5), piece(7, null)]}))

        expect(rows.map(row => [row.key, row.depth])).toEqual([
            ['inventory:1', 0], ['art:5', 1], ['item:8', 2], ['art:6', 1], ['item:9', 2], ['item:7', 1],
        ])
        expect(rows[2]).toMatchObject({detail: 'SP-1', pictureKey: 'box', visible: true})
    })

    it('takes a product as offered where the server resolved it so, and counts what lacks a text or photo', () => {
        const offeredByPiece = product({offered: true})
        const described = product({inventoryId: 2, description: 'Text', pictureKey: 'p', offered: true})
        const hidden = product({inventoryId: 3})

        expect([offeredByPiece, described, hidden].filter(p => matchesFilter(p, 'offered')).map(p => p.inventoryId)).toEqual([1, 2])
        expect(matchesFilter(hidden, 'notOffered')).toBe(true)
        expect(matchesFilter(described, 'noDescription')).toBe(false)
    })

    it('offers chosen partners only at the partner level, and reads how another level offers each row', () => {
        expect(choicesFor('art', 'MEMBERS')).toEqual(['inherit', 'all', 'withheld'])
        expect(choicesFor('inventory', 'PUBLIC')).toEqual(['none', 'all'])
        expect(choicesFor('inventory', 'PARTNERS')).toContain('some')

        const marks = choicesByRow([product({share: {grant: 'GRANT', scope: 'ALL_PARTNERS', partnerIds: [], groups: []},
            kinds: [{artId: 5, name: 'K', description: '', pictureKey: null, pieceCount: 1, share: null, visible: null}]})])
        expect([...marks]).toEqual([['inventory:1', 'all'], ['art:5', 'inherit']])
        expect(otherTermsAudience('MEMBERS')).toBe('PUBLIC')
        expect(otherTermsAudience('PUBLIC')).toBe('MEMBERS')
    })

    it('files terms under the row they belong to, and lets a row without terms lend on those above it', () => {
        const base = {id: 1, stationId: 's1', audience: 'MEMBERS' as const, inventoryId: null, artId: null, itemId: null,
            price: {dayCents: 1000, weekendCents: null, weekCents: null, rentalCents: null, note: null}, maxPerRequest: null, longestDays: null, position: 0}
        const byRow = termsByRow([{...base, inventoryId: 1}, {...base, id: 2, artId: 5}, {...base, id: 3, itemId: 9}])
        expect([...byRow.keys()]).toEqual(['inventory:1', 'art:5', 'item:9'])

        const piece = (artId: number | null) => ({key: 'item:8', target: 'item' as const, id: 8, inventoryId: 1, artId, name: 'P', detail: '',
            description: '', pictureKey: null, share: null, visible: null, depth: 2})
        expect(inheritedTerms(piece(5), byRow)?.id).toBe(2)
        expect(inheritedTerms(piece(6), byRow)?.id).toBe(1)
        expect(inheritedTerms(piece(null), byRow)?.id).toBe(1)
        expect(inheritedTerms({...piece(null), key: 'inventory:1', target: 'inventory', depth: 0}, byRow)).toBeUndefined()
    })

})
