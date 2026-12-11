/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it} from 'vitest'
import type {ProductSummary} from '@/api/generated/schema'
import {tilesOf} from './catalogTiles'

/** A product and each of its sets are tiles of their own, the sets right after their product. */
describe('catalogTiles', () => {
    it('puts a tile per kind a search reached right after the product, before its sets', () => {
        const summary = {
            stationId: 'north', stationName: 'Nord', distanceKm: null,
            product: {
                inventoryId: 3, name: 'Bierzeltgarnitur',
                matchedKinds: [{artId: 9, name: 'Bank', teaser: '', pictureKey: null, icon: null, color: null, free: 6}],
                sets: [{setId: 4, name: 'Garnitur komplett', teaser: '', pictureKey: null, free: 2}],
            },
        } as unknown as ProductSummary

        expect(tilesOf(summary).map(tile => [tile.key, tile.name, tile.kind?.artId, tile.set?.setId])).toEqual([
            ['north-3', 'Bierzeltgarnitur', undefined, undefined],
            ['north-3-kind-9', 'Bank', 9, undefined],
            ['north-3-set-4', 'Garnitur komplett', undefined, 4],
        ])
    })

    it('puts a tile per set after the product, each keyed apart', () => {
        const summary = {
            stationId: 'north', stationName: 'Nord', distanceKm: null,
            product: {inventoryId: 7, name: 'Festzelte', sets: [{setId: 4, name: 'Zeltpaket', teaser: '', pictureKey: null, free: 2}]},
        } as unknown as ProductSummary

        const tiles = tilesOf(summary)

        expect(tiles.map(tile => [tile.key, tile.name, tile.set?.setId])).toEqual([
            ['north-7', 'Festzelte', undefined],
            ['north-7-set-4', 'Zeltpaket', 4],
        ])
    })
})
