/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it} from 'vitest'
import {blockTargetOf, coverReady, wholeCover} from './blockCover'

/** A block's cover turns into the fields of its request and shows whether it is complete. */
describe('blockCover', () => {
    it('writes a whole product, a kind, a number and chosen pieces', () => {
        expect(blockTargetOf(3, wholeCover())).toEqual({inventoryId: 3, artId: null, itemIds: [], quantity: null})
        expect(blockTargetOf(3, wholeCover(7))).toEqual({inventoryId: 3, artId: 7, itemIds: [], quantity: null})
        expect(blockTargetOf(3, {mode: 'COUNT', artId: 7, quantity: 4, itemIds: [1]}))
            .toEqual({inventoryId: 3, artId: 7, itemIds: [], quantity: 4})
        expect(blockTargetOf(3, {mode: 'PIECES', artId: 7, quantity: 4, itemIds: [1, 2]}))
            .toEqual({inventoryId: 3, artId: null, itemIds: [1, 2], quantity: null})
    })

    it('needs at least one piece for a number and at least one chosen piece', () => {
        expect(coverReady(wholeCover())).toBe(true)
        expect(coverReady({mode: 'COUNT', artId: null, quantity: 0, itemIds: []})).toBe(false)
        expect(coverReady({mode: 'COUNT', artId: null, quantity: 2, itemIds: []})).toBe(true)
        expect(coverReady({mode: 'PIECES', artId: null, quantity: 1, itemIds: []})).toBe(false)
        expect(coverReady({mode: 'PIECES', artId: null, quantity: 1, itemIds: [5]})).toBe(true)
    })
})
