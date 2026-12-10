/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {beforeEach, describe, expect, it, vi} from 'vitest'
import {flushPromises, mount} from '@vue/test-utils'
import RentalCatalogEditor from './RentalCatalogEditor.vue'

const listProducts = vi.fn()
vi.mock('@/components/lending/publicCatalogSource', () => ({
    publicCatalogSource: () => ({listProducts}),
}))

function product(inventoryId: number, name: string) {
    return {stationId: 'uid-1', stationName: 'Nord', distanceKm: null, product: {inventoryId, name}, terms: []}
}

async function editing(config: Record<string, unknown>) {
    const view = mount(RentalCatalogEditor, {props: {config, stationUid: 'uid-1'}})
    await flushPromises()
    return view
}

/** The rental block is set up from what the station's public rental offers. */
describe('RentalCatalogEditor', () => {
    beforeEach(() => {
        listProducts.mockReset().mockResolvedValue({products: [product(4, 'Zelte'), product(9, 'Bänke')], emptyReason: null})
    })

    it('picks products from the public offer and drops the choice when the last one is unpicked', async () => {
        const view = await editing({inventoryIds: [4]})

        await view.get('[data-testid="rental-cell-product-9"]').trigger('click')
        await view.get('[data-testid="rental-cell-product-4"]').trigger('click')

        const patches = view.emitted('update:config')!.map(([config]) => (config as {inventoryIds: unknown}).inventoryIds)
        expect(patches).toEqual([[4, 9], null])
    })

    it('shows why there is nothing to pick while the rental offers nothing', async () => {
        listProducts.mockRejectedValue(new Error('404'))
        const view = await editing({})

        expect(view.find('[data-testid="rental-cell-none"]').exists()).toBe(true)
    })
})
