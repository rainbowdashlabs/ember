/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {enableAutoUnmount, flushPromises, shallowMount} from '@vue/test-utils'
import {ref} from 'vue'
import {createI18n} from 'vue-i18n'
import {afterEach, beforeEach, describe, expect, it, vi} from 'vitest'
import {clearNuxtState} from '#app'
import type {ProductDetail} from '@/api/generated/schema'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import ViewContent from '@/components/layout/ViewContent.vue'
import type {CatalogSource} from '@/components/lending/catalogSource'
import {stubCatalogSource} from '@/test/catalogSource'
import AvailabilityCalendar from './lendingproductview/AvailabilityCalendar.vue'
import KindRows from './lendingproductview/KindRows.vue'
import PieceList from './lendingproductview/PieceList.vue'
import SetRows from './lendingproductview/SetRows.vue'
import PiecePanel from './lendingproductview/PiecePanel.vue'
import {kindRowKey} from './lendingproductview/calendarCells'
import LendingProductView from './LendingProductView.vue'

enableAutoUnmount(afterEach)

const getProduct = vi.fn()
let source: CatalogSource
vi.mock('@/api/federationGroups', () => ({
    overview: () => Promise.resolve({groups: [], waiting: []}),
    detail: () => Promise.resolve({members: []}),
}))

const setDays = vi.fn()
const query = {dateFrom: ref('2030-06-12'), dateTo: ref(''), search: ref(''), station: ref(''), sort: ref('best'), onlyInCart: ref(false), setDays}
vi.mock('./lendingcatalogview/useCatalogQuery', () => ({useCatalogQuery: () => query}))

const push = vi.fn()
const routeQuery: Record<string, string> = {org: 'own', q: 'funk'}
vi.mock('vue-router', async original => ({
    ...(await original<typeof import('vue-router')>()),
    useRoute: () => ({params: {stationId: 'b1', inventoryId: '7'}, query: routeQuery}),
    useRouter: () => ({push}),
}))

const i18n = createI18n({legacy: false, locale: 'de-DE', messages: {'de-DE': {}, en: {}}, missingWarn: false, fallbackWarn: false})

const DETAIL: ProductDetail = {
    stationId: 'b1',
    stationName: 'FF Nord',
    distanceKm: 4.2,
    terms: [],
    longestDays: 14,
    product: {
        inventoryId: 7, name: 'Spiele', description: '', pictureKey: null, icon: null, color: null, address: null,
        kinds: [
            {artId: null, name: '', description: '', pictureKey: null, icon: null, color: null, free: 2, fields: null, pieces: null},
            {artId: 3, name: 'Kartenspiele', description: '', pictureKey: null, icon: null, color: null, free: 4, fields: null, pieces: null},
        ],
        pieces: [{itemId: 14, name: 'Siedler von Catan', description: '', pictureKey: null, free: true, fields: null}],
        sets: [],
        viaGroups: [], longestDays: null,
    },
}

async function view() {
    const wrapper = shallowMount(LendingProductView, {props: {source}, global: {plugins: [i18n], renderStubDefaultSlot: true}})
    await flushPromises()
    return wrapper
}

/** A product page asks its source with the chosen days and shows kinds and single pieces apart. */
describe('LendingProductView', () => {
    beforeEach(() => {
        clearNuxtState('useCatalogCart')
        source = stubCatalogSource({getProduct: (...args) => getProduct(...args)})
        query.dateFrom.value = '2030-06-12'
        query.dateTo.value = ''
        setDays.mockReset()
        getProduct.mockReset().mockResolvedValue(DETAIL)
        push.mockReset()
        delete routeQuery.set
        delete routeQuery.kind
    })

    it('lists the sets with a calendar row each, and marks the set a tile opened the page for', async () => {
        const set = {setId: 5, name: 'Spieleabend', description: '', pictureKey: null, free: 1,
            parts: [{artId: 3, itemId: null, quantity: 2, name: 'Kartenspiele'}]}
        getProduct.mockResolvedValue({...DETAIL, product: {...DETAIL.product, sets: [set]}})
        routeQuery.set = '5'

        const wrapper = await view()

        expect(wrapper.findComponent(SetRows).props('sets')).toEqual([set])
        expect(wrapper.findComponent(SetRows).props('chosen')).toBe(5)
        expect(wrapper.findComponent(AvailabilityCalendar).props('rows').at(-1)).toEqual({key: 'set-5', label: 'lendingCalendar.setRow'})
        expect(wrapper.findComponent(AvailabilityCalendar).props('initialRow')).toBe('set-5')

        await wrapper.findComponent(SecondaryButton).vm.$emit('click')
        expect(push).toHaveBeenCalledWith({name: 'inventory-lending-catalog', query: {org: 'own', q: 'funk'}})
    })

    it('marks the kind a tile opened the page for and opens its calendar row', async () => {
        routeQuery.kind = '3'

        const wrapper = await view()

        expect(wrapper.findComponent(KindRows).props('chosen')).toBe(3)
        expect(wrapper.findComponent(AvailabilityCalendar).props('initialRow')).toBe(kindRowKey(3))

        await wrapper.findComponent(SecondaryButton).vm.$emit('click')
        expect(push).toHaveBeenCalledWith({name: 'inventory-lending-catalog', query: {org: 'own', q: 'funk'}})
    })

    it('shows no sets section for a product without sets', async () => {
        const wrapper = await view()

        expect(wrapper.findComponent(SetRows).exists()).toBe(false)
    })

    it('asks for the product with the chosen days and is named after it', async () => {
        const wrapper = await view()

        expect(getProduct).toHaveBeenCalledWith('b1', 7, {from: '2030-06-12', to: undefined})
        expect(wrapper.findComponent(ViewContent).props('title')).toBe('Spiele')
        expect(wrapper.findComponent(KindRows).props('kinds')).toEqual(DETAIL.product.kinds)
        expect(wrapper.findComponent(PieceList).props('windowed')).toBe(true)
    })

    it('keys the calendar rows as the lending station keys its counts', async () => {
        const wrapper = await view()

        expect(wrapper.findComponent(AvailabilityCalendar).props('rows')).toEqual([
            {key: 'copies', label: 'Spiele'},
            {key: '3', label: 'Kartenspiele'},
            {key: 'singles', label: 'lendingCalendar.singles'},
        ])
    })

    it('asks again when the days change and hands a pick to the address', async () => {
        const wrapper = await view()

        query.dateTo.value = '2030-06-14'
        await flushPromises()
        expect(getProduct).toHaveBeenLastCalledWith('b1', 7, {from: '2030-06-12', to: '2030-06-14'})

        wrapper.findComponent(AvailabilityCalendar).vm.$emit('pick', '2030-06-20', '')
        expect(setDays).toHaveBeenCalledWith('2030-06-20', '')
    })

    it('opens a single piece in detail', async () => {
        const wrapper = await view()

        wrapper.findComponent(PieceList).vm.$emit('open', DETAIL.product.pieces[0])
        await wrapper.vm.$nextTick()
        expect(wrapper.findComponent(PiecePanel).props('piece')).toEqual(DETAIL.product.pieces[0])
    })

    it('goes back to the catalog with its filters', async () => {
        const wrapper = await view()

        await wrapper.findComponent(SecondaryButton).vm.$emit('click')
        expect(push).toHaveBeenCalledWith({name: 'inventory-lending-catalog', query: {org: 'own', q: 'funk'}})
    })
})
