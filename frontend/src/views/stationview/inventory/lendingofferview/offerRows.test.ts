/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it} from 'vitest'
import type {OfferProduct} from '@/api/generated/schema'
import {choiceOf, choicesFor, inheritedTerms, levelsOf, matchesFilter, noLevels, rowsOf, shareAt, termsByRow} from './offerRows'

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

    it('filters by what is on offer at any level, at none, or at one, and counts what lacks a text or photo', () => {
        const partnersOnly = product({offered: true})
        const described = product({inventoryId: 2, description: 'Text', pictureKey: 'p', offered: true})
        const hidden = product({inventoryId: 3})
        const levels = levelsOf(new Map([
            ['PARTNERS', [product({offered: false}), product({inventoryId: 2, offered: true}), hidden]],
            ['MEMBERS', [partnersOnly, product({inventoryId: 2, offered: false}), hidden]],
            ['PUBLIC', []],
        ]), new Map())
        const ids = (filter: Parameters<typeof matchesFilter>[1]) =>
            [partnersOnly, described, hidden].filter(p => matchesFilter(p, filter, levels)).map(p => p.inventoryId)

        expect(ids('offered')).toEqual([1, 2])
        expect(ids('notOffered')).toEqual([3])
        expect(ids('PARTNERS')).toEqual([2])
        expect(ids('MEMBERS')).toEqual([1])
        expect(ids('PUBLIC')).toEqual([])
        expect(matchesFilter(described, 'noDescription', noLevels())).toBe(false)
    })

    it('offers chosen partners only at the partner level, and reads each row\'s rule per level', () => {
        expect(choicesFor('art', 'MEMBERS')).toEqual(['inherit', 'all', 'withheld'])
        expect(choicesFor('inventory', 'PUBLIC')).toEqual(['none', 'all'])
        expect(choicesFor('inventory', 'PARTNERS')).toContain('some')

        const granted = {grant: 'GRANT' as const, scope: 'ALL_PARTNERS' as const, partnerIds: [], groups: []}
        const offered = product({share: granted})
        const row = rowsOf(offered)[0]!
        const levels = levelsOf(new Map([['MEMBERS', [offered]], ['PUBLIC', [product()]]]), new Map())
        expect(shareAt(row, 'MEMBERS', levels)).toEqual(granted)
        expect(shareAt(row, 'PUBLIC', levels)).toBeNull()
        expect(shareAt(row, 'PARTNERS', noLevels())).toEqual(granted)
        expect(shareAt(row, 'MEMBERS', noLevels())).toBeNull()
    })

    it('files terms under the row they belong to, and lets a row without terms lend on those above it', () => {
        const base = {id: 1, stationId: 's1', audience: 'MEMBERS' as const, inventoryId: null, artId: null, itemId: null,
            price: {dayCents: 1000, weekendCents: null, weekCents: null, rentalCents: null, note: null}, maxPerRequest: null, longestDays: null, position: 0, depositCents: null}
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
