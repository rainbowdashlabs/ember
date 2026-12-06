/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it} from 'vitest'
import {bookingReference, financialYearLabel, financialYearOf} from './financialYear'

describe('financialYearLabel', () => {
    it('names a year starting in January after its calendar year alone', () => {
        expect(financialYearLabel(2026, 1)).toBe('2026')
    })

    it('names a year starting later after both calendar years it touches', () => {
        expect(financialYearLabel(2026, 4)).toBe('2026/27')
        expect(financialYearLabel(2099, 7)).toBe('2099/00')
    })
})

describe('financialYearOf', () => {
    it('puts a day before the start month into the year that began the calendar year before', () => {
        expect(financialYearOf('2027-03-31', 4)).toBe(2026)
        expect(financialYearOf('2027-04-01', 4)).toBe(2027)
        expect(financialYearOf('2027-01-01', 1)).toBe(2027)
    })
})

describe('bookingReference', () => {
    it('labels a booking with its financial year and its number four digits wide', () => {
        expect(bookingReference(2026, 7, 1)).toBe('2026-0007')
        expect(bookingReference(2026, 7, 4)).toBe('2026/27-0007')
        expect(bookingReference(2026, 12345, 1)).toBe('2026-12345')
    })
})
