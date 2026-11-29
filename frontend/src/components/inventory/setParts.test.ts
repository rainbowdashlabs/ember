/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it} from 'vitest'
import {partsFrom, partsSummary, quantitiesOf} from './setParts'

/** What a set holds goes into the editor as numbers and choices and comes back out as parts. */
describe('setParts', () => {
    it('reads parts as a number per kind and the chosen pieces, and writes them back', () => {
        const parts = [{artId: 3, itemId: null, quantity: 4}, {artId: null, itemId: 9, quantity: 1}]

        const quantities = quantitiesOf(parts)

        expect([...quantities.kinds]).toEqual([[3, 4]])
        expect([...quantities.pieces]).toEqual([9])
        expect(partsFrom(quantities.kinds, quantities.pieces)).toEqual(parts)
    })

    it('leaves out a kind set to zero', () => {
        expect(partsFrom(new Map([[3, 0], [4, 2]]), new Set())).toEqual([{artId: 4, itemId: null, quantity: 2}])
    })

    it('describes a set by the names of its kinds and pieces', () => {
        const summary = partsSummary(
            [{artId: 3, itemId: null, quantity: 4}, {artId: null, itemId: 9, quantity: 1}],
            [{id: 3, name: 'Bierbank'}],
            [{id: 9, name: 'Lampe'}],
            'nicht verleihbar',
        )

        expect(summary).toBe('4× Bierbank, Lampe')
        expect(partsSummary([{artId: null, itemId: 7, quantity: 1}], [], [], 'nicht verleihbar')).toBe('nicht verleihbar')
    })
})
