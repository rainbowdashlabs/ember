/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it} from 'vitest'
import {compactIban, ibanChecksumFits} from './iban'

describe('compactIban', () => {
    it('drops the spaces and writes the letters large', () => {
        expect(compactIban(' de89 3704 0044 0532 0130 00 ')).toBe('DE89370400440532013000')
    })
})

describe('ibanChecksumFits', () => {
    it('accepts IBANs whose check digits fit, typed with or without spaces', () => {
        expect(ibanChecksumFits('DE89 3704 0044 0532 0130 00')).toBe(true)
        expect(ibanChecksumFits('gb82west12345698765432')).toBe(true)
        expect(ibanChecksumFits('NL91ABNA0417164300')).toBe(true)
    })

    it('refuses a typo in the digits and what is no IBAN at all', () => {
        expect(ibanChecksumFits('DE89370400440532013001')).toBe(false)
        expect(ibanChecksumFits('DE89')).toBe(false)
        expect(ibanChecksumFits('Hauptstraße 1')).toBe(false)
    })
})
