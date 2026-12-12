/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {describe, expect, it} from 'vitest'
import {centsIn, coverText, NO_PRICE, priceTexts} from './linePrice'

/** A row's prices per unit and the combination of them a loan is priced at, as text. */
describe('linePrice', () => {
    const price = {dayCents: 300, weekendCents: 700, weekCents: null, rentalCents: 4000, note: 'Kaution'}

    it('reads the cents of one unit', () => {
        expect(centsIn(price, 'PER_WEEKEND')).toBe(700)
        expect(centsIn(price, 'PER_WEEK')).toBeNull()
        expect(centsIn(null, 'PER_DAY')).toBeNull()
    })

    it('lists the prices that are set, the flat price last', () => {
        const texts = priceTexts(price, unit => unit)
        expect(texts).toHaveLength(3)
        expect(texts[0]).toMatch(/^3,00\s€ PER_DAY$/)
        expect(texts[2]).toMatch(/^40,00\s€ PER_RENTAL$/)
        expect(priceTexts(NO_PRICE, unit => unit)).toEqual([])
    })

    it('names each unit of a cover with its number', () => {
        const cover = {cents: 1300, parts: [{unit: 'PER_WEEKEND' as const, count: 1, cents: 700}, {unit: 'PER_DAY' as const, count: 2, cents: 600}]}
        expect(coverText(cover, (unit, count) => `${count} ${unit}`)).toBe('1 PER_WEEKEND, 2 PER_DAY')
        expect(coverText(null, (unit, count) => `${count} ${unit}`)).toBe('')
    })
})
