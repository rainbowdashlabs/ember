/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it} from 'vitest'
import {createFinanceDuesFee} from '@/test/mocks/factories'
import {duesRateDraft} from './dues'
import {currentPeriod, daysOf, defaultFirstYear, duesFeeChange, duesFeeDraft, duesFeeProblem, duesFeeRequest} from './duesFees'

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
        expect(duesFeeProblem({...draft, rates: [duesRateDraft(1, {amountCents: 1000})]})).toBe('rate')
    })

    it('keeps the stored values through the dialog, and opens on the latest period', () => {
        const fee = createFinanceDuesFee({rates: [{groupId: null, tagId: 7, amountCents: 3000}], firstYear: 2026})

        expect(duesFeeChange(duesFeeDraft(fee))).toEqual(expect.objectContaining({rates: fee.rates, firstYear: 2026, amountCents: 6000}))
        expect(currentPeriod(fee)?.year).toBe(2026)
        expect(currentPeriod({periods: []})).toBeNull()
    })

    it('pays a new fee into an own account with its fund, or collects it on a partner\'s account without one', () => {
        const draft = {...duesFeeDraft(null), name: 'Beitrag', accountId: 1, fundId: 4, categoryId: 1, amountCents: 6000}

        expect(duesFeeRequest(draft)).toEqual(expect.objectContaining({accountId: 1, fundId: 4, partnerAccountId: null}))
        const partner = duesFeeRequest({...draft, accountId: null, partnerAccountId: 9})
        expect(partner).toEqual(expect.objectContaining({fundId: null, partnerAccountId: 9}))
        expect(partner).not.toHaveProperty('accountId')
    })
})
