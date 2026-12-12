/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it} from 'vitest'
import {centsOf, formatCents} from './price'

/** Prices are typed in euros, kept in cents and shown in euros again. */
describe('price', () => {
    it('turns typed euros into whole cents, rounding half a cent up', () => {
        expect(centsOf(12.5)).toBe(1250)
        expect(centsOf('2.345')).toBe(235)
        expect(centsOf('0')).toBe(0)
    })

    it('takes nothing typed, or no number, as no price', () => {
        expect(centsOf(undefined)).toBeNull()
        expect(centsOf(null)).toBeNull()
        expect(centsOf('')).toBeNull()
        expect(centsOf('zehn')).toBeNull()
    })

    it('shows cents as euros with the euro sign', () => {
        expect(formatCents(5000)).toMatch(/^50,00\s€$/)
        expect(formatCents(99)).toMatch(/^0,99\s€$/)
    })
})
