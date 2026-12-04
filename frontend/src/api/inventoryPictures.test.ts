/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it} from 'vitest'
import client from './client'
import {artPictureUrl, inventoryPictureUrl, itemPictureUrl, partnerPictureUrl, pictureUrl} from './inventoryPictures'

/** Where the API client sends a request for the address, which is what `AuthImage` fetches. */
function requested(url: string): string {
    return client.getUri({url})
}

/** The photo addresses are fetched through the API client, which puts the base path in front exactly once. */
describe('inventory photo addresses', () => {
    it('reach a set, kind or inventory photo by its key under the base path once', () => {
        expect(requested(pictureUrl('k-1', 320))).toBe('/api/v1/inventory-pictures/k-1?size=320')
    })

    it('reach the photo of an inventory, a kind and a piece under the base path once', () => {
        expect(requested(inventoryPictureUrl(3, 'k-2', 256))).toBe('/api/v1/inventories/3/picture?v=k-2&size=256')
        expect(requested(artPictureUrl(3, 4, 'k-3'))).toBe('/api/v1/inventories/3/arts/4/picture?v=k-3')
        expect(requested(itemPictureUrl(5, 'k-4', 64))).toBe('/api/v1/inventory-items/5/picture?v=k-4&size=64')
    })

    it('reach a partner photo under the base path once', () => {
        expect(requested(partnerPictureUrl('uid-1', 'k-5', 128)))
            .toBe('/api/v1/federated/lending/pictures/uid-1/k-5?size=128')
    })
})
