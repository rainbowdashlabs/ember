/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {AxiosError, type AxiosResponse} from 'axios'
import {beforeEach, describe, expect, it, vi} from 'vitest'
import type {CartLineView, CartView, OwnLoanView, ProductSummary} from '@/api/generated/schema'
import {emptyCartView, stubCatalogSource} from '@/test/catalogSource'
import {mergedCatalogSource, ownCatalogSource, ownStockForAppointment, partnerCatalogSource, type CatalogSource} from './catalogSource'

const carts = vi.hoisted(() => ({
    getCart: vi.fn(),
    addCartLine: vi.fn(),
    setCartQuantity: vi.fn(),
    removeCartLine: vi.fn(),
    setCartDetails: vi.fn(),
    checkCart: vi.fn(),
    checkoutCart: vi.fn(),
}))
vi.mock('@/api/lendingCart', () => carts)

const ownApi = vi.hoisted(() => ({
    getOwnCart: vi.fn(),
    addOwnCartLine: vi.fn(),
    setOwnCartQuantity: vi.fn(),
    removeOwnCartLine: vi.fn(),
    setOwnCartDetails: vi.fn(),
    checkOwnCart: vi.fn(),
    checkoutOwnCart: vi.fn(),
}))
vi.mock('@/api/lendingOwn', () => ownApi)

const ownOffers = vi.hoisted(() => vi.fn())
vi.mock('@/api/equipment', () => ({ownOffers}))

function summary(stationId: string, name: string): ProductSummary {
    return {
        stationId, stationName: stationId, distanceKm: null, terms: [],
        product: {inventoryId: 1, name, teaser: '', pictureKey: null, icon: null, color: null, kinds: 1, pieces: 0, free: 1, matched: [], rank: 0, sets: [], viaGroups: [], matchedKinds: []},
    }
}

function line(id: number, stationId: string): CartLineView {
    return {id, stationId, stationName: stationId, inventoryId: 1, artId: null, itemId: null, quantity: 1, inventoryName: '', lineName: '', pictureKey: null, setId: null, price: null, cover: null}
}

/** How the server refuses a call, as the API client hands it on. */
function refusal(status: number): AxiosError {
    return new AxiosError('refused', String(status), undefined, undefined, {status} as AxiosResponse)
}

const OWN_LOAN: OwnLoanView = {
    id: 9, status: 'REQUESTED', dateFrom: '2030-06-12', dateTo: '2030-06-12', occasion: '', borrowerMemberId: 11,
    borrowerName: 'Mia', estimateCents: null, createdAt: '2030-06-01T00:00:00Z', canWithdraw: true, overdue: false, deposit: null,
}

function holding(...lines: CartLineView[]): CartView {
    return {...emptyCartView(), lines}
}

/** The station's own stock as a source of one station, as the own catalog will be. */
function ownSource(): CatalogSource {
    return stubCatalogSource({
        key: 'own',
        stationUid: 'own',
        showsStations: false,
        showsDistance: false,
        pictureUrl: (_stationId, pictureKey) => `/own/pictures/${pictureKey}`,
        listProducts: vi.fn(async () => ({products: [summary('own', 'Zelt')], emptyReason: null})),
        cart: {read: vi.fn(async () => holding(line(5, 'own')))},
    })
}

/** The partner source as the station's catalog reads it today. */
describe('partnerCatalogSource', () => {
    beforeEach(() => {
        vi.clearAllMocks()
    })

    it('keeps its list in the station\'s request list', async () => {
        const source = partnerCatalogSource()
        carts.getCart.mockResolvedValue(holding())
        carts.checkoutCart.mockResolvedValue({sent: [], failed: [], notesMissing: []})

        await source.cart.read()
        await source.cart.add({lendingStationUid: 'p1', inventoryId: 1, quantity: 1})
        await source.cart.setQuantity(4, 3)
        await source.cart.remove(5)
        await source.cart.setDetails({dateFrom: '2030-06-12', note: 'Abholung'})
        await source.cart.check()
        await source.cart.checkout()

        expect(carts.getCart).toHaveBeenCalledWith()
        expect(carts.addCartLine).toHaveBeenCalledWith({lendingStationUid: 'p1', inventoryId: 1, quantity: 1})
        expect(carts.setCartQuantity).toHaveBeenCalledWith(4, 3)
        expect(carts.removeCartLine).toHaveBeenCalledWith(5)
        expect(carts.setCartDetails).toHaveBeenCalledWith({dateFrom: '2030-06-12', note: 'Abholung'})
        expect(carts.checkCart).toHaveBeenCalledWith()
        expect(carts.checkoutCart).toHaveBeenCalledWith()
    })

    it('leads to the station\'s catalog pages and shows stations and distances without prices', () => {
        const source = partnerCatalogSource()

        expect(source.routes.product('p1', 7, {q: 'funk'})).toEqual({name: 'inventory-lending-product', params: {stationId: 'p1', inventoryId: 7}, query: {q: 'funk'}})
        expect(source.routes.cart()).toEqual({name: 'inventory-lending-cart', query: undefined})
        expect(source.pictureUrl('p1', 'k-1', 64)).toBe('/federated/lending/pictures/p1/k-1?size=64')
        expect([source.showsStations, source.showsDistance, source.showsPrices]).toEqual([true, true, false])
    })
})

/** The station's own gear as its members borrow it. */
describe('ownCatalogSource', () => {
    beforeEach(() => {
        vi.clearAllMocks()
    })

    it('keeps its list in the member\'s own list and sends it as a loan of the station', async () => {
        const source = ownCatalogSource('own-uid')
        ownApi.checkoutOwnCart.mockResolvedValue(OWN_LOAN)

        await source.cart.read()
        await source.cart.add({lendingStationUid: 'own-uid', inventoryId: 1, quantity: 2})
        await source.cart.setQuantity(4, 3)
        await source.cart.remove(5)
        await source.cart.setDetails({dateFrom: '2030-06-12'})
        await source.cart.check()

        expect(await source.cart.checkout()).toEqual({outcome: {sent: [], failed: [], notesMissing: []}, loans: [OWN_LOAN]})
        expect(ownApi.getOwnCart).toHaveBeenCalledWith()
        expect(ownApi.addOwnCartLine).toHaveBeenCalledWith({lendingStationUid: 'own-uid', inventoryId: 1, quantity: 2})
        expect(ownApi.setOwnCartQuantity).toHaveBeenCalledWith(4, 3)
        expect(ownApi.removeOwnCartLine).toHaveBeenCalledWith(5)
        expect(ownApi.setOwnCartDetails).toHaveBeenCalledWith({dateFrom: '2030-06-12'})
        expect(ownApi.checkOwnCart).toHaveBeenCalledWith()
        expect(carts.checkoutCart).not.toHaveBeenCalled()
    })

    it('leads to the members\' pages and shows prices without stations or distances', () => {
        const source = ownCatalogSource('own-uid')

        expect(source.stationUid).toBe('own-uid')
        expect(source.routes.product('own-uid', 7)).toEqual({name: 'inventory-lending-own-product', params: {inventoryId: 7}, query: undefined})
        expect(source.routes.cart()).toEqual({name: 'inventory-lending-own-cart', query: undefined})
        expect(source.pictureUrl('own-uid', 'k-1', 64)).toBe('/lending/own/pictures/k-1?size=64')
        expect(source.productDocumentUrl('own-uid', 7, 2)).toBe('/lending/own/products/7/documents/2/file')
        expect([source.showsStations, source.showsDistance, source.showsPrices]).toEqual([false, false, true])
        expect(source.listKindOffers).toBeUndefined()
        expect(source.labels.list.add).toBe('lendingOwnList.add')
        expect(partnerCatalogSource().labels.list.add).toBe('lendingCart.add')
    })
})

/** Two sources shown as one catalog, each product and line served by the source it came from. */
describe('mergedCatalogSource', () => {
    let partners: CatalogSource
    let own: CatalogSource
    let merged: CatalogSource

    beforeEach(() => {
        partners = stubCatalogSource({
            key: 'partners',
            listProducts: vi.fn(async () => ({products: [summary('p1', 'Funk')], emptyReason: null})),
            cart: {read: vi.fn(async () => holding(line(1, 'p1')))},
        })
        own = ownSource()
        merged = mergedCatalogSource(partners, own)
    })

    it('lists the tiles of both and serves each product by the source offering its station', async () => {
        const answer = await merged.listProducts({q: 'z'})

        expect(answer.products.map(product => product.product.name)).toEqual(['Funk', 'Zelt'])
        await merged.getProductDays('own', 1, '2030-06')
        await merged.getProductDays('p1', 1, '2030-06')
        expect(own.getProductDays).toHaveBeenCalledWith('own', 1, '2030-06', undefined)
        expect(partners.getProductDays).toHaveBeenCalledWith('p1', 1, '2030-06', undefined)
        expect(merged.pictureUrl('own', 'k-1')).toBe('/own/pictures/k-1')
        expect(merged.showsStations).toBe(true)
    })

    it('keeps why nothing is offered only where neither offers anything', async () => {
        vi.mocked(partners.listProducts).mockResolvedValue({products: [], emptyReason: 'NOTHING_SHARED'})
        vi.mocked(own.listProducts).mockResolvedValue({products: [], emptyReason: null})

        expect((await merged.listProducts()).emptyReason).toBe('NOTHING_SHARED')
    })

    it('reads both lists as one and puts a line in the list of the source serving its station', async () => {
        expect((await merged.cart.read()).lines.map(entry => entry.id)).toEqual([1, 5])

        vi.mocked(own.cart.add).mockResolvedValue(holding(line(5, 'own'), line(6, 'own')))
        const added = await merged.cart.add({lendingStationUid: 'own', inventoryId: 1, quantity: 1})
        expect(partners.cart.add).not.toHaveBeenCalled()
        expect(added.lines.map(entry => entry.id)).toEqual([5, 6])
    })

    it('takes the estimate of the list that has one', async () => {
        expect((await merged.cart.read()).estimateCents).toBeNull()

        vi.mocked(own.cart.read).mockResolvedValue({...holding(line(5, 'own')), estimateCents: 500})
        expect((await merged.cart.read()).estimateCents).toBe(500)
    })

    it('holds the joined list to the shortest bound of the lists that have one', async () => {
        expect((await merged.cart.read()).longestDays).toBeNull()

        vi.mocked(own.cart.read).mockResolvedValue({...holding(line(5, 'own')), longestDays: 7})
        expect((await merged.cart.read()).longestDays).toBe(7)
        vi.mocked(partners.cart.read).mockResolvedValue({...holding(line(6, 'b')), longestDays: 3})
        expect((await merged.cart.read()).longestDays).toBe(3)
    })

    it('reads the list of one source when the other cannot be read, and fails only when neither can', async () => {
        vi.mocked(own.cart.read).mockRejectedValue(new Error('403'))
        expect((await merged.cart.read()).lines.map(entry => entry.id)).toEqual([1])

        vi.mocked(partners.cart.read).mockRejectedValue(new Error('offline'))
        await expect(merged.cart.read()).rejects.toThrow('offline')
    })

    it('changes a line in the first list that takes it, and the details in both', async () => {
        vi.mocked(partners.cart.setQuantity).mockRejectedValue(refusal(404))
        vi.mocked(own.cart.setQuantity).mockResolvedValue(holding(line(5, 'own')))
        expect((await merged.cart.setQuantity(5, 3)).lines.map(entry => entry.id)).toEqual([5])
        expect(own.cart.setQuantity).toHaveBeenCalledWith(5, 3)

        await merged.cart.remove(1)
        expect(partners.cart.remove).toHaveBeenCalledWith(1)
        expect(own.cart.remove).not.toHaveBeenCalled()

        await merged.cart.setDetails({dateFrom: '2030-06-12'})
        expect(partners.cart.setDetails).toHaveBeenCalledWith({dateFrom: '2030-06-12'})
        expect(own.cart.setDetails).toHaveBeenCalledWith({dateFrom: '2030-06-12'})
    })

    it('tries the other list only where the first holds no such line', async () => {
        vi.mocked(partners.cart.remove).mockRejectedValue(refusal(403))

        await expect(merged.cart.remove(5)).rejects.toMatchObject({response: {status: 403}})
        expect(own.cart.remove).not.toHaveBeenCalled()
    })

    it('checks both lists and merges the kind offers of both', async () => {
        vi.mocked(partners.cart.check).mockResolvedValue([{lineId: 1, free: 1, state: 'FREE'}])
        vi.mocked(own.cart.check).mockResolvedValue([{lineId: 5, free: 0, state: 'SHORT'}])
        expect((await merged.cart.check()).map(check => check.lineId)).toEqual([1, 5])

        const offer = {inventoryId: 1, inventoryName: 'Zelte', artId: null, artName: null, availableCount: 2, pictureKey: null,
            icon: null, color: null, homogeneous: true, stationName: ''}
        vi.mocked(partners.listKindOffers!).mockResolvedValue({offers: [{...offer, stationId: 'p1'}], sets: [], emptyReason: null})
        vi.mocked(own.listKindOffers!).mockResolvedValue({offers: [{...offer, stationId: 'own'}], sets: [], emptyReason: null})
        expect((await merged.listKindOffers!({from: '2030-06-12'})).offers.map(entry => entry.stationId)).toEqual(['p1', 'own'])
        expect(own.listKindOffers).toHaveBeenCalledWith({from: '2030-06-12'})
    })

    it('still lists the tiles of one source when the other refuses, and fails only when both do', async () => {
        vi.mocked(own.listProducts).mockRejectedValue(new Error('403'))
        expect((await merged.listProducts()).products.map(product => product.product.name)).toEqual(['Funk'])

        vi.mocked(partners.listProducts).mockRejectedValue(new Error('offline'))
        await expect(merged.listProducts()).rejects.toThrow('offline')
    })

    it('keeps what one list sent when the other could not be sent, naming its stations as failed', async () => {
        vi.mocked(partners.cart.checkout).mockResolvedValue({outcome: {sent: [], failed: [], notesMissing: ['p1']}, loans: []})
        vi.mocked(own.cart.checkout).mockRejectedValue(new Error('403'))

        expect(await merged.cart.checkout()).toEqual({outcome: {sent: [], failed: ['own'], notesMissing: ['p1']}, loans: []})

        vi.mocked(partners.cart.checkout).mockRejectedValue(new Error('offline'))
        await expect(merged.cart.checkout()).rejects.toThrow('offline')
    })

    it('sends both lists and reports what came of both', async () => {
        vi.mocked(partners.cart.checkout).mockResolvedValue({outcome: {sent: [], failed: ['p1'], notesMissing: []}, loans: []})
        vi.mocked(own.cart.checkout).mockResolvedValue({outcome: {sent: [], failed: [], notesMissing: ['own']}, loans: [OWN_LOAN]})

        expect(await merged.cart.checkout()).toEqual({outcome: {sent: [], failed: ['p1'], notesMissing: ['own']}, loans: [OWN_LOAN]})
    })
})

/** The own gear of a station offered on the page that collects an appointment's equipment. */
describe('ownStockForAppointment', () => {
    it('lists the own offers of the appointment\'s date and shows the station\'s own photos', async () => {
        ownOffers.mockResolvedValue({offers: [], sets: [], emptyReason: null})
        const source = ownStockForAppointment(3, '2030-06-12')

        await source.listKindOffers!()

        expect(ownOffers).toHaveBeenCalledWith(3, '2030-06-12')
        expect(source.pictureUrl('any', 'k-1', 64)).toBe('/inventory-pictures/k-1?size=64')
        expect(source.showsStations).toBe(false)
        expect(source.key).toBe('own-appointment-3-2030-06-12')
    })
})
