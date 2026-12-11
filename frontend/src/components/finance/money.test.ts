/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it} from 'vitest'
import {centsAsInput, formatCents, parseEuro} from './money'

const NBSP = '\u00a0'

describe('formatCents', () => {
    it('writes cents as German euros with grouped thousands', () => {
        expect(formatCents(123456)).toBe(`1.234,56${NBSP}€`)
        expect(formatCents(5)).toBe(`0,05${NBSP}€`)
        expect(formatCents(0)).toBe(`0,00${NBSP}€`)
    })

    it('marks money going out with a minus', () => {
        expect(formatCents(-2050)).toBe(`-20,50${NBSP}€`)
    })
})

describe('parseEuro', () => {
    it('reads the German way of writing an amount', () => {
        expect(parseEuro('1.234,56')).toBe(123456)
        expect(parseEuro('1234,5')).toBe(123450)
        expect(parseEuro('0,07 €')).toBe(7)
        expect(parseEuro(',50')).toBe(50)
    })

    it('reads grouped thousands without cents as thousands', () => {
        expect(parseEuro('1.234')).toBe(123400)
        expect(parseEuro('12.345.678')).toBe(1234567800)
    })

    it('reads any other full stop as separating the cents', () => {
        expect(parseEuro('12.5')).toBe(1250)
        expect(parseEuro('1234.56')).toBe(123456)
    })

    it('keeps a minus and ignores spaces', () => {
        expect(parseEuro(' -20,00 ')).toBe(-2000)
        expect(parseEuro(`1${NBSP}000`)).toBe(100000)
    })

    it('refuses what is not an amount, and does not round away a third digit of cents', () => {
        expect(parseEuro('')).toBeNull()
        expect(parseEuro('-')).toBeNull()
        expect(parseEuro('abc')).toBeNull()
        expect(parseEuro('1,234')).toBeNull()
        expect(parseEuro('1.23.4')).toBeNull()
        expect(parseEuro('12,3,4')).toBeNull()
    })

    it('reads back what it writes into an input', () => {
        for (const cents of [0, 7, 1250, 123456, -999]) expect(parseEuro(centsAsInput(cents))).toBe(cents)
    })
})
