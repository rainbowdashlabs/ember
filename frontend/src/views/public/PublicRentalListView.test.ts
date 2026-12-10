/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {enableAutoUnmount, flushPromises, shallowMount} from '@vue/test-utils'
import {computed, ref} from 'vue'
import {createI18n} from 'vue-i18n'
import {afterEach, beforeEach, describe, expect, it, vi} from 'vitest'
import {clearNuxtState} from '#app'
import {draftCatalogCart} from '@/components/lending/draftCart'
import {CATALOG_SOURCE} from '@/composables/useCatalogSource'
import {stubCatalogSource} from '@/test/catalogSource'
import CartLineRow from '@/views/stationview/inventory/lendingcartview/CartLineRow.vue'
import ListAvailabilityCalendar from '@/views/stationview/inventory/lendingproductview/ListAvailabilityCalendar.vue'
import PublicRentalListView from './PublicRentalListView.vue'

enableAutoUnmount(afterEach)

vi.mock('@/composables/usePublicStationAddress', () => ({
    usePublicStationAddress: () => ({station: ref({name: 'FF Nord'}), stationUid: ref('uid-1')}),
}))
vi.mock('vue-router', async original => ({
    ...(await original<typeof import('vue-router')>()),
    useRoute: () => ({query: {}}),
    useRouter: () => ({push: vi.fn()}),
}))

const i18n = createI18n({legacy: false, locale: 'de-DE', messages: {'de-DE': {}, en: {}}, missingWarn: false, fallbackWarn: false})

async function page() {
    const source = stubCatalogSource({key: 'public-uid-1', stationUid: 'uid-1', cart: draftCatalogCart('uid-1')})
    await source.cart.add({lendingStationUid: 'uid-1', inventoryId: 3, artId: 4, quantity: 20, inventoryName: 'Bänke'})
    await source.cart.add({lendingStationUid: 'uid-1', inventoryId: 5, itemId: 9, quantity: 1, inventoryName: 'Zelt', lineName: 'Zelt groß'})
    const wrapper = shallowMount(PublicRentalListView, {
        global: {plugins: [i18n], renderStubDefaultSlot: true, provide: {[CATALOG_SOURCE]: computed(() => source)}},
    })
    await flushPromises()
    return {wrapper, source}
}

/** A guest's list of gear to rent from one station. */
describe('PublicRentalListView', () => {
    beforeEach(() => {
        clearNuxtState('useCatalogCart')
    })

    it('shows the lines and asks the calendar about each of them by its target', async () => {
        const {wrapper} = await page()

        expect(wrapper.findAllComponents(CartLineRow)).toHaveLength(2)
        expect(wrapper.findComponent(ListAvailabilityCalendar).props('lines')).toEqual([
            {target: 'art-4', quantity: 20, name: 'Bänke'},
            {target: 'item-9', quantity: 1, name: 'Zelt groß'},
        ])
    })

    it('takes the days picked in the calendar into the list', async () => {
        const {wrapper, source} = await page()

        wrapper.findComponent(ListAvailabilityCalendar).vm.$emit('pick', '2030-06-12', '2030-06-14')
        await flushPromises()

        expect((await source.cart.read()).dateFrom).toBe('2030-06-12')
        expect(wrapper.findComponent(ListAvailabilityCalendar).props()).toEqual(expect.objectContaining({dateFrom: '2030-06-12', dateTo: '2030-06-14'}))
    })

    it('shows days too long to rent as such', async () => {
        const {wrapper} = await page()
        expect(wrapper.find('[data-testid="public-rental-too-long"]').exists()).toBe(false)

        wrapper.findComponent(ListAvailabilityCalendar).vm.$emit('pick', '2030-06-01', '2030-08-02')
        await flushPromises()
        expect(wrapper.find('[data-testid="public-rental-too-long"]').exists()).toBe(true)
    })

    it('changes and removes lines in the list', async () => {
        const {wrapper, source} = await page()

        wrapper.findAllComponents(CartLineRow)[0]!.vm.$emit('quantity', 12)
        await flushPromises()
        wrapper.findAllComponents(CartLineRow)[1]!.vm.$emit('remove')
        await flushPromises()

        expect((await source.cart.read()).lines.map(line => line.quantity)).toEqual([12])
    })
})
