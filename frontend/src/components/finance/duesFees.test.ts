/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it} from 'vitest'
import {createFinanceDuesFee} from '@/test/mocks/factories'
import {currentPeriod, daysOf, defaultFirstYear, duesFeeChange, duesFeeDraft, duesFeeProblem} from './duesFees'

/** A standing fee as its dialog edits it: the first year by the request date, dates every year has, the rates kept. */
describe('duesFees', () => {
    it('starts this year while the request date has not passed, and next year once it has', () => {
        expect(defaultFirstYear('2026-01-15', 1, 15)).toBe(2026)
        expect(defaultFirstYear('2026-01-16', 1, 15)).toBe(2027)
        expect(defaultFirstYear('2026-11-30', 12, 1)).toBe(2026)
    })

    it('offers only days every year has, and holds back a due date before the request', () => {
        expect(daysOf(2)).toBe(28)
        expect(daysOf(4)).toBe(30)
        const draft = {...duesFeeDraft(null), name: 'Beitrag', accountId: 1, categoryId: 1, amountCents: 6000}

        expect(duesFeeProblem(draft)).toBeNull()
        expect(duesFeeProblem({...draft, dueMonth: 1, dueDay: 10})).toBe('dates')
        expect(duesFeeProblem({...draft, name: 'x'.repeat(96)})).toBe('name')
        expect(duesFeeProblem({...draft, rates: [{groupId: null, tagId: null, amount: '10'}]})).toBe('rate')
    })

    it('keeps the stored values through the dialog, and opens on the latest period', () => {
        const fee = createFinanceDuesFee({rates: [{groupId: null, tagId: 7, amountCents: 3000}], firstYear: 2026})

        expect(duesFeeChange(duesFeeDraft(fee))).toEqual(expect.objectContaining({rates: fee.rates, firstYear: 2026, amountCents: 6000}))
        expect(currentPeriod(fee)?.year).toBe(2026)
        expect(currentPeriod({periods: []})).toBeNull()
    })
})
