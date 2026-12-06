/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it} from 'vitest'
import {AccountAccess} from '@/api/generated/schema'
import {createFinanceAccount, createFinanceFund} from '@/test/mocks/factories'
import {bookableAccounts, booksOn, wholeBookkeeping} from './reach'

const GIRO = createFinanceAccount({id: 1, name: 'Giro'})
const CASH = createFinanceAccount({id: 2, name: 'Kasse'})
const YOUTH = createFinanceFund({id: 9, accountId: 2, name: 'Jugend'})
const REACH = {
    accounts: [{account: GIRO, access: AccountAccess.BOOKKEEPER, fundId: null}],
    funds: [{account: CASH, fund: YOUTH, access: AccountAccess.BOOKKEEPER}],
}

/** What a reader keeps the books of: whole accounts, and on other accounts the funds they keep. */
describe('reach', () => {
    it('keeps the books of every record of a whole account, and of the own fund only elsewhere', () => {
        expect(booksOn(REACH, 1, null)).toBe(true)
        expect(booksOn(REACH, 2, 9)).toBe(true)
        expect(booksOn(REACH, 2, 10)).toBe(false)
        expect(booksOn(REACH, 2, null)).toBe(false)
    })

    it('books on both accounts, but sorts the inbox only through the whole one', () => {
        expect(bookableAccounts(REACH).map(account => account.id)).toEqual([1, 2])
        expect(wholeBookkeeping(REACH).map(account => account.id)).toEqual([1])
    })
})
