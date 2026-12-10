/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it} from 'vitest'
import type {KindOffer} from '@/api/generated/schema'
import {offerLook} from './offerLook'

function pictureUrl(stationId: string, pictureKey: string, size?: number): string {
    return `/pictures/${stationId}/${pictureKey}?size=${size}`
}

function offer(over: Partial<KindOffer>): KindOffer {
    return {
        inventoryId: 1, inventoryName: 'Zelte', artId: null, artName: null, stationId: 'nord', stationName: 'Nord',
        availableCount: 2, pictureKey: null, icon: null, color: null, homogeneous: true, ...over,
    } as KindOffer
}

/** An offer is drawn with the photo and icon the lending station resolved for it. */
describe('offerLook', () => {
    it('asks the catalog the offer comes from for the photo by station and key', () => {
        expect(offerLook(offer({pictureKey: 'abc'}), pictureUrl).pictureSrc).toBe('/pictures/nord/abc?size=64')
    })

    it('draws the icon, or the collection shape where there is none', () => {
        expect(offerLook(offer({icon: 'tent'}), pictureUrl).glyph.icon).toBe('tent')
        expect(offerLook(offer({homogeneous: false}), pictureUrl).glyph.icon).toBe('box')
        expect(offerLook(offer({}), pictureUrl).pictureSrc).toBeNull()
    })
})
