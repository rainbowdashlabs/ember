/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {enableAutoUnmount, flushPromises, mount} from '@vue/test-utils'
import {defineComponent, h, ref} from 'vue'
import {afterEach, beforeEach, describe, expect, it, vi} from 'vitest'
import {clearNuxtState} from '#app'
import type {CatalogSource} from '@/components/lending/catalogSource'
import {useCatalogCart} from './useCatalogCart'
import {providePublicCatalogSource} from './useCatalogSource'

enableAutoUnmount(afterEach)

const storage = vi.hoisted(() => ({values: new Map<string, string>()}))
vi.mock('@/api/storage', () => ({
    getItem: (key: string) => storage.values.get(key) ?? null,
    setItem: () => {},
    isStorageAllowed: () => false,
}))
vi.mock('@/composables/usePublicStationAddress', () => ({
    usePublicStationAddress: () => ({stationUid: ref('uid-1'), stationAddress: ref('ff-nord')}),
}))

/** A public page that hands the station's rental to the parts below it, as each page of the rental does. */
function publicPage(use: (source: CatalogSource) => Promise<void>) {
    return mount(defineComponent({
        setup() {
            const source = providePublicCatalogSource()
            void use(source.value)
            return () => h('div')
        },
    }))
}

/** A guest's list on the public pages of a station's rental. */
describe('providePublicCatalogSource', () => {
    beforeEach(() => {
        clearNuxtState('useCatalogCart')
        storage.values.clear()
    })

    it('keeps the list from page to page where the browser may keep nothing', async () => {
        const product = publicPage(async source => {
            await useCatalogCart(source).add({lendingStationUid: 'uid-1', inventoryId: 3, artId: 4, quantity: 20})
        })
        await flushPromises()
        product.unmount()

        let read: number[] = []
        publicPage(async source => {
            const cart = useCatalogCart(source)
            await cart.load()
            read = cart.lines.value.map(line => line.quantity)
        })
        await flushPromises()

        expect(read).toEqual([20])
        expect(storage.values.size).toBe(0)
    })

    it('builds the source once per station, however the list changes', async () => {
        const sources: CatalogSource[] = []
        publicPage(async source => {
            sources.push(source)
            await useCatalogCart(source).add({lendingStationUid: 'uid-1', inventoryId: 3, quantity: 1})
        })
        await flushPromises()

        expect(sources).toHaveLength(1)
    })
})
