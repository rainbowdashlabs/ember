/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it} from 'vitest'
import {DuesStatus} from '@/api/generated/schema'
import {createFinanceDuesEntry} from '@/test/mocks/factories'
import {duesMenu} from './duesMenu'

const actions = (...args: Parameters<typeof duesMenu>) => duesMenu(...args).map(entry => entry.action)

/** What a dues row offers besides paying, by who reads it and where. */
describe('duesMenu', () => {
    it('offers whoever keeps the books an invoice, a changed amount, letting go and removal on a plan, removal last', () => {
        expect(actions(createFinanceDuesEntry({status: DuesStatus.OPEN, paidCents: 0, documentId: null}), true, false))
            .toEqual(['invoice', 'amount', 'waive', 'remove'])
    })

    it('offers taking back a waiver on waived dues, and nothing that changes them', () => {
        expect(actions(createFinanceDuesEntry({status: DuesStatus.WAIVED, paidCents: 0, documentId: null}), true, false))
            .toEqual(['unwaive', 'remove'])
    })

    it('offers the payments and the issued invoice of paid dues', () => {
        expect(actions(createFinanceDuesEntry({status: DuesStatus.PAID, paidCents: 3000, documentId: 9}), true, false))
            .toEqual(['invoiceFile', 'payments'])
    })

    it('leaves nothing for a row across plans with nothing paid, nor for a reader who does not keep the books', () => {
        expect(actions(createFinanceDuesEntry({status: DuesStatus.OPEN, paidCents: 0, documentId: 9}), true, true)).toEqual([])
        expect(actions(createFinanceDuesEntry({status: DuesStatus.OPEN, paidCents: 0, documentId: null}), false, false)).toEqual([])
    })

    it('removes no dues of a period by hand, and still lets them go', () => {
        expect(actions(createFinanceDuesEntry({status: DuesStatus.OPEN, paidCents: 0, documentId: null}), true, false, true, true))
            .toEqual(['invoice', 'amount', 'waive'])
    })
})
