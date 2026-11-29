/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it} from 'vitest'
import type {SetOffer} from '@/api/generated/schema'
import type {CollectedEntry} from './CollectedList.vue'
import {canPickSet, entryKey, setsMessage, withPicked, withSet} from './collectSets'

const TENT: SetOffer = {
    inventoryId: 7, inventoryName: 'Fest', setId: 4, name: 'Zeltpaket', stationId: 'north', stationName: 'Nord',
    availableCount: 2, pictureKey: null,
    parts: [{artId: 3, itemId: null, quantity: 4, name: 'Bierbank'}, {artId: null, itemId: 14, quantity: 1, name: 'Lampe'}],
}

function bench(quantity: number): CollectedEntry {
    return {key: entryKey('north', 7, 3, null), owningStationId: 'north', stationName: 'Nord', inventoryId: 7,
        inventoryName: 'Fest', artId: 3, itemId: null, label: 'Bierbank', quantity, needId: null}
}

/** A picked set becomes the lines of its parts, merged per kind, and is named in the first message. */
describe('collectSets', () => {
    it('adds the parts of a set, merged with the line of the same kind', () => {
        const entries = withSet([bench(1)], TENT, label => label === 'Lampe' ? 9 : null)

        expect(entries.map(entry => [entry.label, entry.quantity, entry.itemId, entry.needId])).toEqual([
            ['Bierbank', 5, null, null],
            ['Lampe', 1, 14, 9],
        ])
    })

    it('keeps a single piece once when a second set holds it too', () => {
        const twice = withSet(withSet([], TENT, () => null), TENT, () => null)

        expect(twice.map(entry => [entry.label, entry.quantity])).toEqual([['Bierbank', 8], ['Lampe', 1]])
    })

    it('lets a set be picked only while sets are free and none of its pieces is on the list', () => {
        const once = withPicked([], TENT)
        const games = {...TENT, setId: 6, availableCount: 5, parts: [{artId: null, itemId: 14, quantity: 1, name: 'Lampe'}]}

        expect(canPickSet([], once, TENT)).toBe(true)
        expect(canPickSet([], withPicked(once, TENT), TENT)).toBe(false)
        expect(canPickSet(withSet([], TENT, () => null), once, games)).toBe(false)
        expect(canPickSet([bench(2)], [], games)).toBe(true)
    })

    it('names the sets of one station in its first message, a set picked twice counted twice', () => {
        const picked = withPicked(withPicked(withPicked([], TENT), TENT), {...TENT, setId: 5, name: 'Funkpaket'})

        expect(setsMessage(picked, 'north')).toBe('2x Zeltpaket, 1x Funkpaket')
        expect(setsMessage(picked, 'south')).toBe('')
    })
})
