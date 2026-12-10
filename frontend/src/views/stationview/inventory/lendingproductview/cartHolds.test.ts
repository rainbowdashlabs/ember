/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it} from 'vitest'
import type {CartLineView, RemoteProduct} from '@/api/generated/schema'
import {kindHeld, pieceHeld, setsLeft} from './cartHolds'

const BENCHES = {setId: 5, name: 'Sitzgruppe', description: '', pictureKey: null, free: 3,
    parts: [{artId: 3, itemId: null, quantity: 2, name: 'Bierbank'}]}
const PRODUCT = {
    inventoryId: 7, name: 'Fest', description: '', pictureKey: null, icon: null, color: null, address: null,
    kinds: [{artId: 3, name: 'Bierbank', description: '', pictureKey: null, icon: null, color: null, free: 6, fields: null, pieces: null}],
    pieces: [{itemId: 14, name: 'Lampe', description: '', pictureKey: null, free: true, fields: null}],
    sets: [BENCHES],
    viaGroups: [],
} satisfies RemoteProduct

function line(values: Partial<CartLineView>): CartLineView {
    return {id: 1, stationId: 'b1', stationName: 'Nord', inventoryId: 7, artId: null, itemId: null, quantity: 1,
        inventoryName: 'Fest', lineName: '', pictureKey: null, setId: null, priceCents: null, priceUnit: null, priceNote: null, ...values}
}

/** A set in the cart holds its parts, so a set and its kinds together never ask for more than is free. */
describe('cartHolds', () => {
    it('counts the benches of a kind line and of the sets holding them', () => {
        const lines = [line({artId: 3, quantity: 1}), line({setId: 5, quantity: 2})]

        expect(kindHeld(lines, PRODUCT, 3)).toBe(5)
        expect(kindHeld(lines, PRODUCT, null)).toBe(0)
    })

    it('leaves only as many sets as the benches still free make whole', () => {
        expect(setsLeft([], PRODUCT, BENCHES)).toBe(3)
        expect(setsLeft([line({artId: 3, quantity: 3})], PRODUCT, BENCHES)).toBe(1)
        expect(setsLeft([line({setId: 5, quantity: 3})], PRODUCT, BENCHES)).toBe(0)
    })

    it('holds a piece once, whether on its own or in a set', () => {
        const withLamp = {...PRODUCT, sets: [{...BENCHES, setId: 6, parts: [{artId: null, itemId: 14, quantity: 1, name: 'Lampe'}]}]}

        expect(pieceHeld([line({setId: 6})], withLamp, 14)).toBe(true)
        expect(setsLeft([line({itemId: 14})], withLamp, withLamp.sets[0]!)).toBe(0)
        expect(pieceHeld([], withLamp, 14)).toBe(false)
    })

    it('counts a chosen piece of a kind against the kind it is listed under', () => {
        const chosen = {itemId: 31, name: 'Bank lang', description: '', pictureKey: null, free: true, fields: null}
        const listing = {...PRODUCT, kinds: [{...PRODUCT.kinds[0]!, pieces: [chosen]}]}

        expect(kindHeld([line({itemId: 31}), line({artId: 3, quantity: 2})], listing, 3)).toBe(3)
        expect(kindHeld([line({itemId: 31})], PRODUCT, 3)).toBe(0)
    })
})
