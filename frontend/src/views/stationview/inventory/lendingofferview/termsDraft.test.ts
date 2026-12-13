/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it} from 'vitest'
import type {LendingTerms} from '@/api/generated/schema'
import {anyPrice, changeOf, draftOf} from './termsDraft'

const TERMS: LendingTerms = {
    id: 1, stationId: 's1', audience: 'PUBLIC', inventoryId: 1, artId: null, itemId: null,
    price: {dayCents: 5000, weekendCents: null, weekCents: 20000, rentalCents: null, note: 'Kaution 50 €'},
    maxPerRequest: 4, longestDays: 21, position: 0, depositCents: null,
}

const NO_EUROS = {PER_DAY: undefined, PER_WEEKEND: undefined, PER_WEEK: undefined, PER_RENTAL: undefined}

/** A row's terms are typed as a draft and written as the station takes them. */
describe('termsDraft', () => {
    it('starts from the stored terms, each price in euros', () => {
        expect(draftOf(TERMS)).toEqual({
            pricing: 'LENGTH',
            euros: {PER_DAY: 50, PER_WEEKEND: undefined, PER_WEEK: 200, PER_RENTAL: undefined},
            note: 'Kaution 50 €', maxPerRequest: 4, longestDays: 21, deposit: undefined,
        })
        expect(draftOf(undefined)).toEqual({pricing: 'LENGTH', euros: NO_EUROS, note: '', maxPerRequest: undefined, longestDays: undefined, deposit: undefined})
    })

    it('writes each typed price of its pricing in cents and every empty field or price of the other pricing as nothing', () => {
        const typed = {euros: {...NO_EUROS, PER_DAY: '2.345', PER_RENTAL: 10}, note: '  bar  ', maxPerRequest: '3', longestDays: '7', deposit: '25'}
        expect(changeOf({...typed, pricing: 'LENGTH'}))
            .toEqual({dayCents: 235, weekendCents: null, weekCents: null, rentalCents: null, priceNote: 'bar', maxPerRequest: 3, longestDays: 7, depositCents: 2500})
        expect(changeOf({...typed, pricing: 'FLAT'}))
            .toEqual({dayCents: null, weekendCents: null, weekCents: null, rentalCents: 1000, priceNote: 'bar', maxPerRequest: 3, longestDays: 7, depositCents: 2500})
        expect(changeOf(draftOf(undefined))).toEqual({
            dayCents: null, weekendCents: null, weekCents: null, rentalCents: null, priceNote: null, maxPerRequest: null, longestDays: null,
            depositCents: null,
        })
    })

    it('knows whether any price is typed', () => {
        expect(anyPrice(draftOf(undefined))).toBe(false)
        expect(anyPrice({...draftOf(undefined), euros: {...NO_EUROS, PER_WEEKEND: '7'}})).toBe(true)
        expect(anyPrice({...draftOf(undefined), pricing: 'FLAT', euros: {...NO_EUROS, PER_WEEKEND: '7'}})).toBe(false)
    })

    it('opens a row with a flat price on the flat pricing', () => {
        expect(draftOf({...TERMS, price: {...TERMS.price, dayCents: null, weekCents: null, rentalCents: 4000}}).pricing).toBe('FLAT')
    })
})
