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
import type {CartLineView, ProductList, ProductSummary} from '@/api/generated/schema'
import AsyncSection from '@/components/feedback/AsyncSection.vue'
import GroupFilterChips from '@/components/input/GroupFilterChips.vue'
import type {CatalogSource} from '@/components/lending/catalogSource'
import {emptyCartView, stubCatalogSource} from '@/test/catalogSource'
import ProductTile from '@/components/lending/ProductTile.vue'
import CatalogFilters from './CatalogFilters.vue'
import CatalogSection from './CatalogSection.vue'
import type {CatalogSort} from './useCatalogQuery'

enableAutoUnmount(afterEach)

const listProducts = vi.fn()
let source: CatalogSource
const stationGroups = [{uid: 'g-north', name: 'Kreis Nord'}, {uid: 'g-idle', name: 'Kreis Ruhig'}]
vi.mock('@/api/federationGroups', () => ({
    overview: () => Promise.resolve({groups: stationGroups, waiting: []}),
    detail: () => Promise.resolve({members: []}),
}))

/** Puts lines of the partner `b`'s product 4 in the list the catalog reads when it opens. */
function holding(lines: Partial<CartLineView>[]) {
    vi.mocked(source.cart.read).mockResolvedValue({...emptyCartView(), lines: lines.map(line => ({
        id: 1, stationId: 'b', stationName: 'FF Süd', inventoryId: 4, artId: null, itemId: null, quantity: 1,
        inventoryName: 'Zelt', lineName: '', pictureKey: null, setId: null, price: null, cover: null, ...line,
    }))})
}

function freshQuery() {
    return {dateFrom: ref(''), dateTo: ref(''), search: ref(''), station: ref(''), sort: ref<CatalogSort>('best'), onlyInCart: ref(false)}
}

let query = freshQuery()
vi.mock('./useCatalogQuery', () => ({useCatalogQuery: () => query}))
const routeQuery: Record<string, string> = {org: 'own'}
vi.mock('vue-router', async original => ({
    ...(await original<typeof import('vue-router')>()),
    useRoute: () => ({query: routeQuery}),
}))

const i18n = createI18n({
    legacy: false,
    locale: 'de-DE',
    messages: {
        'de-DE': {
            lending: {nothingShared: 'shared', nothingFree: 'free', noAvailable: 'none'},
            lendingCatalog: {noMatch: 'nomatch', stationOffersNothing: 'stationempty', selectedStation: 'Ausgewählte Wache'},
        },
        en: {},
    },
    missingWarn: false,
    fallbackWarn: false,
})

function product(stationId: string, stationName: string, name: string): ProductSummary {
    return {
        stationId, stationName, distanceKm: null, terms: [],
        product: {inventoryId: name.length, name, teaser: '', pictureKey: null, icon: null, color: null, kinds: 1, pieces: 0, free: 1, matched: [], rank: 0, sets: [], viaGroups: [], matchedKinds: []},
    }
}

function answer(products: ProductSummary[], emptyReason: ProductList['emptyReason'] = null): ProductList {
    return {products, emptyReason}
}

async function section() {
    const wrapper = shallowMount(CatalogSection, {props: {source}, global: {plugins: [i18n], renderStubDefaultSlot: true}})
    await flushPromises()
    return wrapper
}

function names(wrapper: ReturnType<typeof shallowMount>) {
    return wrapper.findAllComponents(ProductTile).map(tile => (tile.props('summary') as ProductSummary).product.name)
}

function emptyMessage(wrapper: ReturnType<typeof shallowMount>) {
    return wrapper.findComponent(AsyncSection).props('emptyMessage')
}

/** The catalog asks its source with the days and the search, and narrows by station and order itself. */
describe('CatalogSection', () => {
    beforeEach(() => {
        clearNuxtState('useCatalogCart')
        source = stubCatalogSource({listProducts: options => listProducts(options)})
        holding([])
        delete routeQuery.set
        query = freshQuery()
        query.dateFrom.value = '2030-06-12'
        query.dateTo.value = ''
        query.search.value = ' funk '
        query.station.value = ''
        query.sort.value = 'best'
        listProducts.mockReset().mockResolvedValue(answer([product('b', 'FF Süd', 'Zelt'), product('a', 'FF Nord', 'Bänke')]))
    })

    afterEach(() => {
        vi.useRealTimers()
    })

    it('asks with the days and the trimmed search and keeps the partners order', async () => {
        const wrapper = await section()

        expect(listProducts).toHaveBeenCalledWith({q: 'funk', from: '2030-06-12', to: undefined})
        expect(names(wrapper)).toEqual(['Zelt', 'Bänke'])
        expect(wrapper.findComponent(ProductTile).props('link')).toEqual({
            name: 'inventory-lending-product', params: {stationId: 'b', inventoryId: 4}, query: {org: 'own'},
        })
        expect(wrapper.find('[data-testid="lending-catalog-today-hint"]').exists()).toBe(false)
    })

    /** A kind a search reached gets a tile beside its product, opening the product page at that kind. */
    it('opens the product page at a kind a search reached', async () => {
        const garniture = product('a', 'FF Nord', 'Bierzeltgarnitur')
        garniture.product.matchedKinds = [{artId: 9, name: 'Bank', teaser: '', pictureKey: null, icon: null, color: null, free: 6}]
        listProducts.mockResolvedValue(answer([garniture]))
        const wrapper = await section()

        const tiles = wrapper.findAllComponents(ProductTile)
        expect(tiles.map(tile => tile.props('kind')?.name ?? null)).toEqual([null, 'Bank'])
        expect(tiles[1]!.props('link')).toEqual({
            name: 'inventory-lending-product', params: {stationId: 'a', inventoryId: 16}, query: {org: 'own', kind: '9'},
        })
    })

    /** Gear a federation group brings is filtered by that group, and only groups some gear came through are offered. */
    it('narrows to the gear one federation group brings', async () => {
        const grouped = product('a', 'FF Nord', 'Bänke')
        grouped.product.viaGroups = ['g-north']
        listProducts.mockResolvedValue(answer([product('b', 'FF Süd', 'Zelt'), grouped]))
        const wrapper = await section()

        const chips = wrapper.findComponent(GroupFilterChips)
        expect(chips.props('groups')).toEqual([stationGroups[0]])
        chips.vm.$emit('update:modelValue', 'g-north')
        await flushPromises()

        expect(names(wrapper)).toEqual(['Bänke'])
    })

    it('narrows to one station and sorts by name on its own', async () => {
        const wrapper = await section()

        query.sort.value = 'name'
        await wrapper.vm.$nextTick()
        expect(names(wrapper)).toEqual(['Bänke', 'Zelt'])

        query.station.value = 'b'
        await wrapper.vm.$nextTick()
        expect(names(wrapper)).toEqual(['Zelt'])
    })

    it('marks what the cart holds and narrows to the stations in it', async () => {
        holding([{setId: null, quantity: 3}])
        const wrapper = await section()

        const zelt = wrapper.findAllComponents(ProductTile)[0]!
        expect(zelt.props('inCart')).toBe(3)
        expect(zelt.props('stationInCart')).toBe(true)

        query.onlyInCart.value = true
        await wrapper.vm.$nextTick()
        expect(names(wrapper)).toEqual(['Zelt'])
    })

    it('counts on a kind tile only the cart lines of its kind', async () => {
        holding([{id: 1, artId: 9, quantity: 2}, {id: 2, artId: 3, quantity: 5}])
        const zelt = product('b', 'FF Süd', 'Zelt')
        zelt.product.matchedKinds = [{artId: 9, name: 'Bank', teaser: '', pictureKey: null, icon: null, color: null, free: 6}]
        listProducts.mockResolvedValue(answer([zelt]))
        const wrapper = await section()

        const tiles = wrapper.findAllComponents(ProductTile)
        expect(tiles.map(tile => tile.props('inCart'))).toEqual([7, 2])
    })

    it('puts a tile per set after its product, linked to the set and sorted by its own name', async () => {
        const zelt = product('b', 'FF Süd', 'Zelt')
        zelt.product.sets = [{setId: 9, name: 'Aufbaupaket', teaser: '', pictureKey: null, free: 1}]
        listProducts.mockResolvedValue(answer([zelt, product('a', 'FF Nord', 'Bänke')]))
        holding([{id: 1, setId: 9, quantity: 2}, {id: 2, setId: null, quantity: 1}])
        routeQuery.set = '3'
        const wrapper = await section()

        const tiles = wrapper.findAllComponents(ProductTile)
        expect(tiles.map(tile => tile.props('set')?.name ?? tile.props('summary').product.name)).toEqual(['Zelt', 'Aufbaupaket', 'Bänke'])
        expect(tiles[0]!.props('link')).toEqual({name: 'inventory-lending-product', params: {stationId: 'b', inventoryId: 4}, query: {org: 'own'}})
        expect(tiles[1]!.props('link')).toEqual({name: 'inventory-lending-product', params: {stationId: 'b', inventoryId: 4}, query: {org: 'own', set: '9'}})
        expect(tiles.map(tile => tile.props('inCart'))).toEqual([1, 2, 0])

        query.sort.value = 'name'
        await wrapper.vm.$nextTick()
        expect(wrapper.findAllComponents(ProductTile).map(tile => tile.props('set')?.name ?? tile.props('summary').product.name))
            .toEqual(['Aufbaupaket', 'Bänke', 'Zelt'])
    })

    it('keeps a chosen station in the list when it offers nothing now', async () => {
        query.station.value = 'gone'
        const wrapper = await section()

        const stations = wrapper.findComponent(CatalogFilters).props('stations') as {id: string; name: string}[]
        expect(stations).toContainEqual({id: 'gone', name: 'Ausgewählte Wache'})
        expect(emptyMessage(wrapper)).toBe('stationempty')
    })

    it('offers the station filters only where the source holds several stations', async () => {
        expect((await section()).findComponent(CatalogFilters).props('showsStations')).toBe(true)

        source = {...source, showsStations: false}
        expect((await section()).findComponent(CatalogFilters).props('showsStations')).toBe(false)
    })

    it('shows that nothing is shared before blaming the search', async () => {
        listProducts.mockResolvedValue(answer([], 'NOTHING_SHARED'))
        expect(emptyMessage(await section())).toBe('shared')

        listProducts.mockResolvedValue(answer([], 'NOTHING_FREE'))
        expect(emptyMessage(await section())).toBe('nomatch')

        query.search.value = ''
        expect(emptyMessage(await section())).toBe('free')

        listProducts.mockResolvedValue(answer([], null))
        expect(emptyMessage(await section())).toBe('none')
    })

    it('shows the hint about today without days', async () => {
        query.dateFrom.value = ''
        expect((await section()).find('[data-testid="lending-catalog-today-hint"]').exists()).toBe(true)
    })

    it('asks once after typing pauses, at once on new days, and not after leaving', async () => {
        vi.useFakeTimers()
        const wrapper = await section()
        listProducts.mockClear()

        query.search.value = 'fu'
        await wrapper.vm.$nextTick()
        query.search.value = 'funk'
        await wrapper.vm.$nextTick()
        vi.advanceTimersByTime(299)
        expect(listProducts).not.toHaveBeenCalled()
        vi.advanceTimersByTime(1)
        expect(listProducts).toHaveBeenCalledTimes(1)

        query.search.value = 'funkg'
        await wrapper.vm.$nextTick()
        query.dateTo.value = '2030-06-14'
        await wrapper.vm.$nextTick()
        expect(listProducts).toHaveBeenCalledTimes(2)
        vi.advanceTimersByTime(500)
        expect(listProducts).toHaveBeenCalledTimes(2)

        query.search.value = 'funkge'
        await wrapper.vm.$nextTick()
        wrapper.unmount()
        vi.advanceTimersByTime(500)
        expect(listProducts).toHaveBeenCalledTimes(2)
    })

    it('keeps the later answer when an earlier one arrives after it', async () => {
        let resolveFirst!: (value: ProductList) => void
        listProducts
            .mockReset()
            .mockImplementationOnce(() => new Promise<ProductList>(resolve => { resolveFirst = resolve }))
            .mockResolvedValueOnce(answer([product('a', 'FF Nord', 'Neu')]))
        const wrapper = shallowMount(CatalogSection, {props: {source}, global: {plugins: [i18n], renderStubDefaultSlot: true}})
        await wrapper.vm.$nextTick()

        query.dateTo.value = '2030-06-13'
        await flushPromises()
        resolveFirst(answer([product('a', 'FF Nord', 'Alt')]))
        await flushPromises()

        expect(names(wrapper)).toEqual(['Neu'])
    })
})
