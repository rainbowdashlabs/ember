/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {beforeEach, describe, expect, it, vi} from 'vitest'
import {rentalCatalogCellSource} from './rentalCatalogCell'

const listProducts = vi.fn()
vi.mock('@/components/lending/publicCatalogSource', () => ({
    publicCatalogSource: (stationUid: string, address: string) => ({key: `public-${stationUid}`, address, listProducts}),
}))

function product(inventoryId: number) {
    return {stationId: 'uid-1', stationName: 'Nord', distanceKm: null, product: {inventoryId}, terms: []}
}

/** A rental block shows the station's public rental, all of it or the products it names. */
describe('rentalCatalogCellSource', () => {
    beforeEach(() => {
        listProducts.mockReset().mockResolvedValue({products: [product(4), product(7), product(9)], emptyReason: null})
    })

    it('shows everything the rental offers where the block names nothing', async () => {
        for (const ids of [null, undefined, []]) {
            const answer = await rentalCatalogCellSource('uid-1', ids).listProducts({})
            expect(answer.products.map(entry => entry.product.inventoryId)).toEqual([4, 7, 9])
        }
    })

    it('narrows to the products the block names and leaves out one the rental no longer offers', async () => {
        const answer = await rentalCatalogCellSource('uid-1', [9, 4, 12]).listProducts({q: 'Zelt'})

        expect(answer.products.map(entry => entry.product.inventoryId)).toEqual([4, 9])
        expect(listProducts).toHaveBeenCalledWith({q: 'Zelt'})
    })
})
