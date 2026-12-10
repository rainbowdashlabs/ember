/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {beforeEach, describe, expect, it, vi} from 'vitest'
import {flushPromises, shallowMount} from '@vue/test-utils'
import RentalCatalogCell from './RentalCatalogCell.vue'
import ProductTile from '@/components/lending/ProductTile.vue'

const listProducts = vi.fn()
const cellSource = vi.fn((stationUid: string, inventoryIds: number[] | null | undefined) => ({
    key: `public-${stationUid}`,
    named: inventoryIds,
    listProducts,
    labels: {title: 'publicRental.title', nothingShared: 'publicRental.nothingOffered'},
    routes: {product: (_station: string, inventoryId: number) => ({name: 'public-station-rental-product', params: {inventoryId}})},
}))
vi.mock('../rentalCatalogCell', () => ({
    rentalCatalogCellSource: (stationUid: string, inventoryIds: number[] | null | undefined) => cellSource(stationUid, inventoryIds),
}))

function product(inventoryId: number) {
    return {stationId: 'uid-1', stationName: 'Nord', distanceKm: null, product: {inventoryId, name: `Zelt ${inventoryId}`}, terms: []}
}

async function shown(config: Record<string, unknown>, stationUid: string | null = 'uid-1') {
    const view = shallowMount(RentalCatalogCell, {props: {config, stationUid}, global: {renderStubDefaultSlot: true}})
    await flushPromises()
    return view
}

/** A rental block on a public page: tiles leading into the public rental, or the catalog itself. */
describe('RentalCatalogCell', () => {
    beforeEach(() => {
        listProducts.mockReset().mockResolvedValue({products: [product(4), product(9)], emptyReason: null})
        cellSource.mockClear()
    })

    it('shows a tile per product leading to the product in the public rental', async () => {
        const view = await shown({title: 'Mieten', inventoryIds: [4, 9]})

        expect(cellSource).toHaveBeenCalledWith('uid-1', [4, 9])
        const tiles = view.findAllComponents(ProductTile)
        expect(tiles.map(tile => tile.props('link'))).toEqual([
            {name: 'public-station-rental-product', params: {inventoryId: 4}},
            {name: 'public-station-rental-product', params: {inventoryId: 9}},
        ])
        expect(view.text()).toContain('Mieten')
    })

    it('shows the catalog itself through the station\'s embedded rental, growing with the height it sends', async () => {
        const view = await shown({display: 'CATALOG'})

        const frame = view.get('[data-testid="rental-catalog-frame"]')
        expect(frame.attributes('src')).toBe('/embed/station/uid-1/rental')

        const own = (frame.element as HTMLIFrameElement).contentWindow
        window.dispatchEvent(new MessageEvent('message', {data: {type: 'ember-rental-height', height: 900}, origin: window.location.origin, source: own}))
        window.dispatchEvent(new MessageEvent('message', {data: {type: 'ember-rental-height', height: 50}, origin: 'https://other.example', source: own}))
        await view.vm.$nextTick()
        expect(frame.attributes('style')).toContain('height: 900px')
    })

    it('shows no catalog frame while the rental is closed', async () => {
        listProducts.mockRejectedValue(new Error('404'))
        const view = await shown({display: 'CATALOG'})

        expect(view.find('[data-testid="rental-catalog-frame"]').exists()).toBe(false)
        expect(view.find('[data-testid="rental-catalog-cell"]').exists()).toBe(false)
    })

    it('shows nothing while the rental is closed, and nothing without a station', async () => {
        listProducts.mockRejectedValue(new Error('404'))
        expect((await shown({})).find('[data-testid="rental-catalog-cell"]').exists()).toBe(false)
        expect((await shown({}, null)).find('[data-testid="rental-catalog-cell"]').exists()).toBe(false)
    })
})
