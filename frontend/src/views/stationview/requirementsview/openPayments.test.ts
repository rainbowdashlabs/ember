/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it} from 'vitest'
import {DuesStatus, type FinanceOwnDues} from '@/api/generated/schema'
import {createFinanceDuesEntry} from '@/test/mocks/factories'
import {openPayments} from './openPayments'

function own(id: number, entry: Partial<FinanceOwnDues['entry']>): FinanceOwnDues {
    return {entry: createFinanceDuesEntry({id, ...entry}), iban: 'DE89370400440532013000', bic: null, payee: 'Förderverein',
        purpose: `Beitrag ${id}`, invoice: null, mayRaise: false, minimumCents: 0, ward: false}
}

/** The payments the tasks page lists: open, asked already, not reported as paid. */
describe('openPayments', () => {
    it('keeps open dues asked by today and leaves out paid, reported and not yet asked ones', () => {
        const dues = [
            own(1, {status: DuesStatus.OPEN}),
            own(2, {status: DuesStatus.PAID}),
            own(3, {status: DuesStatus.OPEN, reportedPaidAt: '2026-12-01T10:00:00Z'}),
            own(4, {status: DuesStatus.OPEN, requestedFrom: '2026-12-12'}),
            own(5, {status: DuesStatus.OPEN, requestedFrom: '2026-12-11'}),
            own(6, {status: DuesStatus.WAIVED}),
        ]

        expect(openPayments(dues, '2026-12-11').map(item => item.entry.id)).toEqual([1, 5])
    })
})
