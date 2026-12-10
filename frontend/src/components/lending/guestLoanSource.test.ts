/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it, vi} from 'vitest'
import {guestLoanSource, GUEST_LOAN_KEY} from './guestLoanSource'

const get = vi.hoisted(() => vi.fn())
vi.mock('@/api/client', () => ({default: {get: (url: string, config: unknown) => get(url, config)}}))

/** The station's gear at the public level as a manager lends from it to a guest. */
describe('guestLoanSource', () => {
    it('reads the station\'s own catalog at the public level and keeps its list only in the dialog', async () => {
        get.mockResolvedValue({data: {products: [], emptyReason: null}})
        const source = guestLoanSource('own-uid')

        await source.listProducts()
        await source.cart.add({lendingStationUid: 'own-uid', inventoryId: 3, quantity: 1})

        expect(get).toHaveBeenCalledWith('/lending/own/products', {params: {audience: 'PUBLIC'}})
        expect(source.pictureUrl('own-uid', 'k-1', 64)).toBe('/lending/own/pictures/k-1?audience=PUBLIC&size=64')
        expect(source.productDocumentUrl('own-uid', 7, 2)).toBe('/lending/own/products/7/documents/2/file?audience=PUBLIC')
        expect(source.key).toBe(GUEST_LOAN_KEY)
        expect(source.labels.list.add).toBe('lendToMember.add')
        expect((await guestLoanSource('own-uid').cart.read()).lines).toEqual([])
        await expect(source.cart.checkout()).rejects.toThrow()
    })
})
