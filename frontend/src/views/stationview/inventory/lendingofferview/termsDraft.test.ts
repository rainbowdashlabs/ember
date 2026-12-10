/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it} from 'vitest'
import type {LendingTerms} from '@/api/generated/schema'
import {changeOf, draftOf, priceIncomplete, priceText} from './termsDraft'

const TERMS: LendingTerms = {
    id: 1, stationId: 's1', audience: 'PUBLIC', inventoryId: 1, artId: null, itemId: null,
    priceCents: 5000, priceUnit: 'PER_DAY', priceNote: 'Kaution 50 €', maxPerRequest: 4, position: 0,
}

/** A row's terms are typed as a draft and written as the station takes them. */
describe('termsDraft', () => {
    it('starts from the stored terms, the price in euros', () => {
        expect(draftOf(TERMS)).toEqual({euros: 50, unit: 'PER_DAY', note: 'Kaution 50 €', maxPerRequest: 4})
        expect(draftOf(undefined)).toEqual({euros: undefined, unit: '', note: '', maxPerRequest: undefined})
    })

    it('writes euros as rounded cents and trims the note', () => {
        expect(changeOf({euros: '2.345', unit: 'PER_RENTAL', note: '  bar  ', maxPerRequest: '3'}))
            .toEqual({priceCents: 235, priceUnit: 'PER_RENTAL', priceNote: 'bar', maxPerRequest: 3})
    })

    it('writes an empty draft as nothing at all, which removes the row', () => {
        expect(changeOf(draftOf(undefined))).toEqual({priceCents: null, priceUnit: null, priceNote: null, maxPerRequest: null})
        expect(changeOf({euros: '', unit: '', note: ' ', maxPerRequest: ''}))
            .toEqual({priceCents: null, priceUnit: null, priceNote: null, maxPerRequest: null})
    })

    it('holds a price without its unit back, and a unit without its price', () => {
        expect(priceIncomplete({...draftOf(undefined), euros: 5})).toBe(true)
        expect(priceIncomplete({...draftOf(undefined), unit: 'PER_DAY'})).toBe(true)
        expect(priceIncomplete({...draftOf(undefined), euros: 5, unit: 'PER_DAY'})).toBe(false)
        expect(priceIncomplete(draftOf(undefined))).toBe(false)
    })

    it('shows a price with its unit, and nothing for terms without a price or without a unit', () => {
        const unit = (value: string) => value === 'PER_DAY' ? 'pro Tag' : value
        expect(priceText(TERMS, unit)).toMatch(/^50,00\s€ pro Tag$/)
        expect(priceText({...TERMS, priceUnit: null}, unit)).toBe('')
        expect(priceText({...TERMS, priceCents: null}, unit)).toBe('')
        expect(priceText(undefined, unit)).toBe('')
    })
})
