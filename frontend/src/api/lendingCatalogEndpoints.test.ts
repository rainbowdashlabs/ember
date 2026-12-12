/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {afterEach, describe, expect, it, vi} from 'vitest'
import client from './client'
import {catalogEndpoints, PARTNER_CATALOG, type CatalogBases} from './lendingCatalogEndpoints'

/** One station's own catalog, addressed without the station, as the own and the public catalogs are. */
const ONE_STATION: CatalogBases = {
    products: '/own/products',
    product: (_stationId, inventoryId) => `/own/products/${inventoryId}`,
    picture: (_stationId, pictureKey) => `/own/pictures/${pictureKey}`,
}

function answering(data: unknown) {
    return vi.spyOn(client, 'get').mockResolvedValue({data})
}

/** Every catalog offers the same calls below the addresses it is given. */
describe('catalogEndpoints', () => {
    afterEach(() => {
        vi.restoreAllMocks()
    })

    it('asks partner stations through this station, with only the filters given', async () => {
        const get = answering({products: [], emptyReason: null})
        const partners = catalogEndpoints(PARTNER_CATALOG)

        await partners.listProducts({q: 'funk', from: '2030-06-12'})
        await partners.getProduct('uid-1', 7)
        await partners.getProductDays('uid-1', 7, '2030-06', 14)
        await partners.listProductDocuments('uid-1', 7)

        expect(get.mock.calls).toEqual([
            ['/federated/lending/products', {params: {q: 'funk', from: '2030-06-12'}}],
            ['/federated/lending/products/uid-1/7', {params: {}}],
            ['/federated/lending/products/uid-1/7/days', {params: {month: '2030-06', itemId: '14'}}],
            ['/federated/lending/products/uid-1/7/documents'],
        ])
    })

    it('reaches a partner photo and document under the base path once', () => {
        const partners = catalogEndpoints(PARTNER_CATALOG)

        expect(client.getUri({url: partners.pictureUrl('uid-1', 'k-5', 128)})).toBe('/api/v1/federated/lending/pictures/uid-1/k-5?size=128')
        expect(partners.pictureUrl('uid-1', 'a b')).toBe('/federated/lending/pictures/uid-1/a%20b')
        expect(partners.productDocumentUrl('uid-1', 7, 2)).toBe('/federated/lending/products/uid-1/7/documents/2/file')
    })

    it('addresses one station\'s own catalog without the station', async () => {
        const get = answering({days: []})
        const own = catalogEndpoints(ONE_STATION)

        await own.getProductDays('any', 7, '2030-06')

        expect(get).toHaveBeenCalledWith('/own/products/7/days', {params: {month: '2030-06'}})
        expect(own.pictureUrl('any', 'k-1', 64)).toBe('/own/pictures/k-1?size=64')
    })
})
