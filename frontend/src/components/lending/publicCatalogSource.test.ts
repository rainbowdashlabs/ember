/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {beforeEach, describe, expect, it, vi} from 'vitest'
import type {CartView} from '@/api/generated/schema'
import {checksOf, EMBED_RENTAL_ROUTES, publicCatalogSource, RENTAL_LISTS_KEY, windowTooLong} from './publicCatalogSource'

const get = vi.hoisted(() => vi.fn())
vi.mock('@/api/client', () => ({default: {get: (url: string, config: unknown) => get(url, config)}}))

const stored = vi.hoisted(() => ({values: new Map<string, string>(), allowed: true}))
vi.mock('@/api/storage', () => ({
    getItem: (key: string) => stored.values.get(key) ?? null,
    setItem: (key: string, value: string) => { if (stored.allowed) stored.values.set(key, value) },
}))

function list(lines: Array<{id: number, artId?: number, itemId?: number, quantity: number}>, dateFrom: string | null = null, dateTo: string | null = null): CartView {
    return {
        dateFrom, dateTo, occasion: '', note: '', estimateCents: null, longestDays: null, depositCents: null,
        lines: lines.map(line => ({
            id: line.id, stationId: 'uid-1', stationName: '', inventoryId: 3, inventoryName: 'Bänke', artId: line.artId ?? null,
            itemId: line.itemId ?? null, setId: null, lineName: '', pictureKey: null, quantity: line.quantity,
            price: null, cover: null,
        })),
    }
}

/** A station's public rental as a catalog source. */
describe('publicCatalogSource', () => {
    beforeEach(() => {
        get.mockReset()
        stored.values.clear()
        stored.allowed = true
    })

    it('reads the station\'s public routes and leads to its public pages by the address it goes by', async () => {
        const source = publicCatalogSource('uid-1', 'ff-nord')
        get.mockResolvedValue({data: {products: [], emptyReason: null}})

        await source.listProducts({q: 'bank'})

        expect(get).toHaveBeenCalledWith('/public/station/uid-1/rental/products', {params: {q: 'bank'}})
        expect(source.pictureUrl('uid-1', 'k 1')).toBe('/public/station/uid-1/rental/pictures/k%201')
        expect(source.routes.product('uid-1', 7)).toEqual({name: 'public-station-rental-product', params: {stationUid: 'ff-nord', inventoryId: 7}, query: undefined})
        expect(source.routes.cart()).toEqual({name: 'public-station-rental-list', params: {stationUid: 'ff-nord'}, query: undefined})
        expect([source.showsStations, source.showsDistance, source.showsPrices]).toEqual([false, false, true])
        expect(source.labels.list.add).toBe('publicRentalList.add')
    })

    it('keeps every link inside the frame when shown on another site', () => {
        const source = publicCatalogSource('uid-1', 'uid-1', EMBED_RENTAL_ROUTES)

        expect(source.routes.catalog()).toEqual({name: 'embed-station-rental', params: {stationUid: 'uid-1'}, query: undefined})
        expect(source.routes.product('uid-1', 7)).toEqual({name: 'embed-station-rental-product', params: {stationUid: 'uid-1', inventoryId: 7}, query: undefined})
        expect(source.routes.cart()).toEqual({name: 'embed-station-rental-list', params: {stationUid: 'uid-1'}, query: undefined})
    })

    it('leaves sets out, since a guest cannot ask for one', async () => {
        const source = publicCatalogSource('uid-1', 'uid-1')
        get.mockResolvedValue({data: {stationId: 'uid-1', product: {inventoryId: 3, name: 'Bänke', sets: [{setId: 1}]}}})

        expect((await source.getProduct('uid-1', 3)).product.sets).toEqual([])
    })

    it('keeps the guest\'s list in the browser per station and reads it back', async () => {
        const first = publicCatalogSource('uid-1', 'uid-1')
        await first.cart.add({lendingStationUid: 'uid-1', inventoryId: 3, artId: 4, quantity: 20})
        await first.cart.setDetails({dateFrom: '2030-06-12', dateTo: '2030-06-13'})

        const again = await publicCatalogSource('uid-1', 'uid-1').cart.read()
        expect(again.lines.map(line => line.quantity)).toEqual([20])
        expect(again.dateFrom).toBe('2030-06-12')
        expect(Object.keys(JSON.parse(stored.values.get(RENTAL_LISTS_KEY)!))).toEqual(['uid-1'])
        expect((await publicCatalogSource('uid-2', 'uid-2').cart.read()).lines).toEqual([])
    })

    it('forgets a list two weeks after its last day', async () => {
        vi.useFakeTimers({toFake: ['Date']})
        try {
            vi.setSystemTime(new Date('2030-06-01T12:00:00Z'))
            const source = publicCatalogSource('uid-1', 'uid-1')
            await source.cart.add({lendingStationUid: 'uid-1', inventoryId: 3, quantity: 2})
            await source.cart.setDetails({dateFrom: '2030-06-12', dateTo: '2030-06-13'})

            vi.setSystemTime(new Date('2030-06-27T12:00:00Z'))
            expect((await publicCatalogSource('uid-1', 'uid-1').cart.read()).lines).toHaveLength(1)
            vi.setSystemTime(new Date('2030-06-28T12:00:00Z'))
            expect((await publicCatalogSource('uid-1', 'uid-1').cart.read()).lines).toEqual([])
        } finally {
            vi.useRealTimers()
        }
    })

    it('keeps the lists of ten stations at most, the ones touched last', async () => {
        for (let i = 0; i < 11; i++) {
            await publicCatalogSource(`uid-${i}`, `uid-${i}`).cart.add({lendingStationUid: `uid-${i}`, inventoryId: 3, quantity: 1})
        }

        expect(Object.keys(JSON.parse(stored.values.get(RENTAL_LISTS_KEY)!))).toHaveLength(10)
    })

    it('works without the browser keeping anything', async () => {
        stored.allowed = false
        const source = publicCatalogSource('uid-1', 'uid-1')

        expect((await source.cart.add({lendingStationUid: 'uid-1', inventoryId: 3, quantity: 2})).lines).toHaveLength(1)
        expect((await publicCatalogSource('uid-1', 'uid-1').cart.read()).lines).toEqual([])
    })

    it('checks the list over its days through the availability route', async () => {
        const source = publicCatalogSource('uid-1', 'uid-1')
        await source.cart.add({lendingStationUid: 'uid-1', inventoryId: 3, artId: 4, quantity: 20})
        expect(await source.cart.check()).toEqual([])

        await source.cart.setDetails({dateFrom: '2030-06-12', dateTo: '2030-06-13'})
        get.mockResolvedValue({data: [
            {day: '2030-06-12', lines: [{target: 'art-4', fits: true, upTo: 20}]},
            {day: '2030-06-13', lines: [{target: 'art-4', fits: false, upTo: 12}]},
        ]})

        expect(await source.cart.check()).toEqual([{lineId: 1, free: 12, state: 'SHORT'}])
        expect(get).toHaveBeenCalledWith('/public/station/uid-1/rental/availability',
            {params: {from: '2030-06-12', to: '2030-06-13', lines: 'art-4:20'}})
        await expect(source.cart.checkout()).rejects.toThrow()
    })
})

describe('windowTooLong', () => {
    it('finds days more than the availability is asked for at once', async () => {
        expect(windowTooLong({dateFrom: '2030-06-01', dateTo: '2030-08-01'})).toBe(false)
        expect(windowTooLong({dateFrom: '2030-06-01', dateTo: '2030-08-02'})).toBe(true)
        expect(windowTooLong({dateFrom: '2030-06-01', dateTo: null})).toBe(false)
        expect(windowTooLong({dateFrom: '2030-06-01', dateTo: '2030-06-03'}, 3)).toBe(false)
        expect(windowTooLong({dateFrom: '2030-06-01', dateTo: '2030-06-04'}, 3)).toBe(true)

        get.mockReset()
        const source = publicCatalogSource('uid-1', 'uid-1')
        await source.cart.add({lendingStationUid: 'uid-1', inventoryId: 3, quantity: 1})
        await source.cart.setDetails({dateFrom: '2030-06-01', dateTo: '2030-08-02'})
        expect(await source.cart.check()).toEqual([])
        expect(get).not.toHaveBeenCalled()
    })
})

describe('checksOf', () => {
    it('counts a day the station does not rent on as none free', () => {
        const days = {days: [{day: '2030-06-12', closed: false, lines: [{target: 'item-9', fits: true, upTo: 1}]}]}

        expect(checksOf(list([{id: 1, itemId: 9, quantity: 1}]), days, '2030-06-12', '2030-06-12')).toEqual([{lineId: 1, free: 1, state: 'FREE'}])
        expect(checksOf(list([{id: 1, itemId: 9, quantity: 1}]), days, '2030-06-12', '2030-06-13')).toEqual([{lineId: 1, free: 0, state: 'SHORT'}])
    })
})
