/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {describe, expect, it, vi} from 'vitest'
import type {CartLineView, CartView} from '@/api/generated/schema'
import {mergedCatalogSource} from '@/components/lending/catalogSource'
import {stubCatalogSource} from '@/test/catalogSource'
import {useCatalogCart} from './useCatalogCart'

function line(id: number, stationId: string, inventoryId: number, quantity: number): CartLineView {
    return {id, stationId, stationName: stationId, inventoryId, artId: null, itemId: null, quantity, inventoryName: '', lineName: '', pictureKey: null, setId: null, price: null, cover: null}
}

function view(lines: CartLineView[]): CartView {
    return {dateFrom: null, dateTo: null, occasion: '', note: '', estimateCents: null, longestDays: null, depositCents: null, lines}
}

/** The list the catalog, the product pages and the list page of one source share. */
describe('useCatalogCart', () => {
    it('sums what it holds of a product and knows its stations', async () => {
        const source = stubCatalogSource({key: 'sums', cart: {read: vi.fn(async () => view([line(1, 'a', 7, 2), line(2, 'a', 7, 1), line(3, 'b', 8, 1)]))}})
        const cart = useCatalogCart(source)
        await cart.load()

        expect(cart.shareOf('a', 7)?.quantity).toBe(3)
        expect(cart.shareOf('b', 7)).toBeUndefined()
        expect([...cart.stations.value]).toEqual(['a', 'b'])
    })

    it('takes the answer of a change as the list, for every part reading the same source', async () => {
        const source = stubCatalogSource({key: 'changes', cart: {add: vi.fn(async () => view([line(9, 'c', 1, 1)]))}})

        await useCatalogCart(source).add({lendingStationUid: 'c', inventoryId: 1, artId: null, itemId: null, quantity: 1})

        expect(source.cart.add).toHaveBeenCalledWith({lendingStationUid: 'c', inventoryId: 1, artId: null, itemId: null, quantity: 1})
        expect(useCatalogCart(source).lines.value.map(entry => entry.id)).toEqual([9])
    })

    it('keeps a list per source', async () => {
        const partners = stubCatalogSource({key: 'partners-apart', cart: {read: vi.fn(async () => view([line(1, 'a', 7, 1)]))}})
        const own = stubCatalogSource({key: 'own-apart', cart: {read: vi.fn(async () => view([line(5, 'own', 2, 4)]))}})

        await useCatalogCart(partners).load()
        await useCatalogCart(own).load()

        expect(useCatalogCart(partners).lines.value.map(entry => entry.id)).toEqual([1])
        expect(useCatalogCart(own).lines.value.map(entry => entry.id)).toEqual([5])
    })

    it('shows a merged source as the lists of its parts, and changes a line in the list of its station', async () => {
        const partners = stubCatalogSource({key: 'partners-merged', cart: {read: vi.fn(async () => view([line(1, 'p1', 7, 1)]))}})
        const own = stubCatalogSource({
            key: 'own-merged', stationUid: 'own',
            cart: {
                read: vi.fn(async () => view([line(5, 'own', 2, 4)])),
                setQuantity: vi.fn(async () => view([line(5, 'own', 2, 2)])),
            },
        })
        const merged = mergedCatalogSource(partners, own)

        await useCatalogCart(merged).load()
        expect(useCatalogCart(merged).lines.value.map(entry => entry.id)).toEqual([1, 5])

        await useCatalogCart(merged).setQuantity(5, 2)
        expect(own.cart.setQuantity).toHaveBeenCalledWith(5, 2)
        expect(partners.cart.setQuantity).not.toHaveBeenCalled()
        expect(useCatalogCart(own).shareOf('own', 2)?.quantity).toBe(2)

        vi.mocked(partners.cart.read).mockResolvedValue(view([]))
        await useCatalogCart(partners).load()
        expect(useCatalogCart(merged).lines.value.map(entry => entry.id)).toEqual([5])
    })

    it('reads every part of a merged source not read yet, and leaves the parts already read', async () => {
        const partners = stubCatalogSource({key: 'partners-unread', cart: {read: vi.fn(async () => view([line(1, 'p1', 7, 1)]))}})
        const own = stubCatalogSource({key: 'own-unread', stationUid: 'own', cart: {read: vi.fn(async () => view([line(5, 'own', 2, 4)]))}})
        await useCatalogCart(partners).load()

        const merged = useCatalogCart(mergedCatalogSource(partners, own))
        merged.ensureLoaded()
        await vi.waitFor(() => expect(merged.lines.value.map(entry => entry.id)).toEqual([1, 5]))
        expect(partners.cart.read).toHaveBeenCalledTimes(1)
        expect(own.cart.read).toHaveBeenCalledTimes(1)
    })

    it('keeps the lists that could be read when one part cannot be, and fails only when none can', async () => {
        const partners = stubCatalogSource({key: 'partners-failing', cart: {read: vi.fn(async () => view([line(1, 'p1', 7, 1)]))}})
        const own = stubCatalogSource({key: 'own-failing', stationUid: 'own', cart: {read: vi.fn(async () => { throw new Error('403') })}})
        const merged = useCatalogCart(mergedCatalogSource(partners, own))

        expect((await merged.load()).lines.map(entry => entry.id)).toEqual([1])

        vi.mocked(partners.cart.read).mockRejectedValue(new Error('offline'))
        await expect(merged.load()).rejects.toThrow('offline')
    })
})
