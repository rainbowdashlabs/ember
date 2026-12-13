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
import RentalRequestForm from './publicrentallistview/RentalRequestForm.vue'
import RentalRequestSent from './publicrentallistview/RentalRequestSent.vue'

const TERMS = {
    termsText: 'Bedingungen', privacyLink: null, questions: [], noticeDays: 2, longestDays: 14, horizonMonths: 12,
    defaultMaxPerRequest: 10, firstDay: '2030-06-03', lastDay: '2031-06-01',
}

const GUEST = {name: 'Mia', mail: 'mia@example.org', phone: '', occasion: 'Fest', answers: {}, consent: true, website: ''}

enableAutoUnmount(afterEach)

const rental = vi.hoisted(() => ({
    getRentalTerms: vi.fn(),
    getRentalEstimate: vi.fn(),
    sendRentalRequest: vi.fn(),
}))
vi.mock('@/api/publicRental', async original => ({
    ...(await original<typeof import('@/api/publicRental')>()),
    ...rental,
}))

vi.mock('@/composables/usePublicStationAddress', () => ({
    usePublicStationAddress: () => ({station: ref({name: 'FF Nord'}), stationUid: ref('uid-1')}),
}))
vi.mock('vue-router', async original => ({
    ...(await original<typeof import('vue-router')>()),
    useRoute: () => ({query: {}}),
    useRouter: () => ({push: vi.fn()}),
}))

const i18n = createI18n({
    legacy: false,
    locale: 'de-DE',
    messages: {'de-DE': {publicRental: {estimate: 'Voraussichtlich {price}'}}, en: {}},
    missingWarn: false,
    fallbackWarn: false,
})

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
        vi.clearAllMocks()
        rental.getRentalTerms.mockResolvedValue(TERMS)
        rental.getRentalEstimate.mockResolvedValue({lines: [{target: 'art-4', price: {dayCents: 250, weekendCents: null, weekCents: null, rentalCents: null, note: null},
            cover: {cents: 750, parts: [{unit: 'PER_DAY', count: 3, cents: 750}]}}], estimateCents: 15000, depositCents: 4000})
    })

    it('sends the request with the list\'s lines and days and empties the list only once it went out', async () => {
        const {wrapper, source} = await page()
        wrapper.findComponent(ListAvailabilityCalendar).vm.$emit('pick', '2030-06-12', '2030-06-14')
        await flushPromises()
        expect(wrapper.findComponent(RentalRequestForm).props('listReady')).toBe(true)

        rental.sendRentalRequest.mockRejectedValueOnce(new Error('refused'))
        wrapper.findComponent(RentalRequestForm).vm.$emit('send', GUEST)
        await flushPromises()
        expect((await source.cart.read()).lines).toHaveLength(2)
        expect(wrapper.findComponent(RentalRequestSent).exists()).toBe(false)

        rental.sendRentalRequest.mockResolvedValueOnce(undefined)
        wrapper.findComponent(RentalRequestForm).vm.$emit('send', GUEST)
        await flushPromises()
        expect(rental.sendRentalRequest).toHaveBeenLastCalledWith('uid-1', {
            ...GUEST, dateFrom: '2030-06-12', dateTo: '2030-06-14',
            lines: [{target: 'art-4', quantity: 20}, {target: 'item-9', quantity: 1}],
        })
        expect((await source.cart.read()).lines).toEqual([])
        expect((await source.cart.read()).dateFrom).toBeNull()
        expect(wrapper.findComponent(RentalRequestSent).props('mail')).toBe('mia@example.org')
    })

    it('asks for the estimate once the list and its days have settled, and prices the lines with it', async () => {
        vi.useFakeTimers()
        try {
            const {wrapper} = await page()
            wrapper.findComponent(ListAvailabilityCalendar).vm.$emit('pick', '2030-06-12', '2030-06-14')
            await flushPromises()
            wrapper.findAllComponents(CartLineRow)[0]!.vm.$emit('quantity', 21)
            await flushPromises()
            expect(rental.getRentalEstimate).not.toHaveBeenCalled()

            await vi.runAllTimersAsync()
            await flushPromises()
            expect(rental.getRentalEstimate).toHaveBeenCalledTimes(1)
            expect(rental.getRentalEstimate).toHaveBeenCalledWith('uid-1', '2030-06-12', '2030-06-14',
                [{target: 'art-4', quantity: 21}, {target: 'item-9', quantity: 1}])
            expect(wrapper.findAllComponents(CartLineRow)[0]!.props('line').price?.dayCents).toBe(250)
            expect(wrapper.find('[data-testid="public-rental-estimate"]').text()).toContain('150,00')
            expect(wrapper.find('[data-testid="public-rental-deposit"]').exists()).toBe(true)
        } finally {
            vi.useRealTimers()
        }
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

    it('holds the days to the longest a loan of the station lasts', async () => {
        rental.getRentalTerms.mockResolvedValue({...TERMS, longestDays: 3})
        const {wrapper} = await page()

        wrapper.findComponent(ListAvailabilityCalendar).vm.$emit('pick', '2030-06-12', '2030-06-15')
        await flushPromises()
        expect(wrapper.find('[data-testid="public-rental-too-long"]').exists()).toBe(true)
        expect(rental.getRentalEstimate).not.toHaveBeenCalled()

        wrapper.findComponent(ListAvailabilityCalendar).vm.$emit('pick', '2030-06-12', '2030-06-14')
        await flushPromises()
        expect(wrapper.find('[data-testid="public-rental-too-long"]').exists()).toBe(false)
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
