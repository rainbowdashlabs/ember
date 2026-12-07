/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {describe, expect, it} from 'vitest'
import {hasLeftDistractors, leftEntriesOf, orderedPlaces, rightEntriesOf} from './connectEntries'

const pairs = [{left: 'LF', right: 'Löschfahrzeug'}, {left: 'DLK', right: 'Drehleiter'}]

/** Distractors join the end of their side, so answers keep naming pairs by their place. */
describe('connectEntries', () => {
    it('puts right distractors after the right terms', () => {
        const config = {pairs, distractors: ['Rüstwagen']}

        expect(leftEntriesOf(config)).toEqual(['LF', 'DLK'])
        expect(rightEntriesOf(config)).toEqual(['Löschfahrzeug', 'Drehleiter', 'Rüstwagen'])
        expect(hasLeftDistractors(config)).toBe(false)
    })

    it('puts left distractors after the left terms', () => {
        const config = {pairs, distractors: ['RW'], distractorSide: 'LEFT'}

        expect(leftEntriesOf(config)).toEqual(['LF', 'DLK', 'RW'])
        expect(rightEntriesOf(config)).toEqual(['Löschfahrzeug', 'Drehleiter'])
        expect(hasLeftDistractors(config)).toBe(true)
    })

    it('takes the entries a test sends without the solution', () => {
        expect(leftEntriesOf({leftItems: ['B', 'A']})).toEqual(['B', 'A'])
        expect(rightEntriesOf({rightItems: ['x']})).toEqual(['x'])
    })

    it('keeps config order when an order does not fit', () => {
        expect(orderedPlaces([2, 0, 1], 3)).toEqual([2, 0, 1])
        expect(orderedPlaces([1, 0], 3)).toEqual([0, 1, 2])
        expect(orderedPlaces(undefined, 2)).toEqual([0, 1])
        expect(orderedPlaces([0, 0, 1], 3)).toEqual([0, 1, 2])
    })
})
