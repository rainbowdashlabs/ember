/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {describe, expect, it} from 'vitest'
import {duesKindOf} from '@/components/finance/dues'
import {createFinanceDuesPlan} from '@/test/mocks/factories'
import {duesPlanColumns} from './duesColumns'

const t = (key: string) => key

const COLLECTION = createFinanceDuesPlan({id: 1, name: 'Spendenlauf'})
const EVENT_FEE = createFinanceDuesPlan({id: 2, name: 'Zeltlager', sourceEventId: 40, sourceEventDate: '2026-07-01'})
const PERIOD = createFinanceDuesPlan({id: 3, name: 'Mitgliedsbeitrag 2026', feeId: 9})

/** The kind of a dues plan, and the column of the plans list that shows and filters it. */
describe('the kind of a dues plan', () => {
    it('is a membership fee where a fee opened the plan, the fee of an appointment where one asks it, and a collection otherwise', () => {
        expect(duesKindOf(PERIOD)).toBe('MEMBERSHIP_FEE')
        expect(duesKindOf(EVENT_FEE)).toBe('PARTICIPATION_FEE')
        expect(duesKindOf(COLLECTION)).toBe('COLLECTION')
    })

    it('is a column whose filter offers the kinds the list holds and narrows the rows to one', () => {
        const kind = duesPlanColumns(t, () => '').find(column => column.key === 'kind')!

        expect(kind.options?.map(option => option.value)).toEqual(['COLLECTION', 'PARTICIPATION_FEE'])
        expect(kind.options?.map(option => option.label)).toEqual(['finance.dues.kind.COLLECTION', 'finance.dues.kind.PARTICIPATION_FEE'])
        expect([COLLECTION, EVENT_FEE].filter(plan => kind.value(plan) === 'PARTICIPATION_FEE')).toEqual([EVENT_FEE])
    })
})
