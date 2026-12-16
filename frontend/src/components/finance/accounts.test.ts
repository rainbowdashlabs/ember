/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it} from 'vitest'
import {AccountKind} from '@/api/generated/schema'
import {fundLabel, shownIban} from './accounts'
import {formatIban} from './iban'

describe('formatIban', () => {
    it('prints an IBAN in blocks of four, whatever spacing it was typed with', () => {
        expect(formatIban('de89 3704 00440532013000')).toBe('DE89 3704 0044 0532 0130 00')
    })

    it('leaves no space at the end of an IBAN whose length is a multiple of four', () => {
        expect(formatIban('NL91ABNA0417164300')).toBe('NL91 ABNA 0417 1643 00')
        expect(formatIban('ABCD1234')).toBe('ABCD 1234')
    })
})

describe('shownIban', () => {
    it('shows the IBAN of a bank account only', () => {
        expect(shownIban({kind: AccountKind.BANK, iban: 'DE89370400440532013000'})).toBe('DE89 3704 0044 0532 0130 00')
        expect(shownIban({kind: AccountKind.CASH, iban: 'DE89370400440532013000'})).toBe('')
        expect(shownIban({kind: AccountKind.BANK, iban: null})).toBe('')
    })
})

describe('fundLabel', () => {
    it('names a fund beside its account, and the fund carrying the account name by the account alone', () => {
        expect(fundLabel('Girokonto', 'Jugendfeuerwehr')).toBe('Girokonto · Jugendfeuerwehr')
        expect(fundLabel('Girokonto', 'Girokonto')).toBe('Girokonto')
    })
})
