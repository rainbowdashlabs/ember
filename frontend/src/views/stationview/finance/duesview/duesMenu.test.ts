/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it} from 'vitest'
import {DuesEntryAction, DuesStatus} from '@/api/generated/schema'
import {createFinanceDuesEntry} from '@/test/mocks/factories'
import {duesMenu} from './duesMenu'

const actions = (...args: Parameters<typeof duesMenu>) => duesMenu(...args).map(entry => entry.action)

const KEPT_OPEN = [DuesEntryAction.PAY, DuesEntryAction.ISSUE_INVOICE, DuesEntryAction.CHANGE_AMOUNT, DuesEntryAction.RELEASE, DuesEntryAction.REMOVE]

/** What a dues row offers besides paying, from what the server marks as the reader's and where the row stands. */
describe('duesMenu', () => {
    it('offers the invoice, a changed amount, letting go and removal the server marks, removal last', () => {
        expect(actions(createFinanceDuesEntry({status: DuesStatus.OPEN, actions: KEPT_OPEN}), false))
            .toEqual(['invoice', 'amount', 'waive', 'remove'])
    })

    it('offers owing waived dues again where marked, and nothing that changes them', () => {
        expect(actions(createFinanceDuesEntry({status: DuesStatus.WAIVED, actions: [DuesEntryAction.REOPEN, DuesEntryAction.REMOVE]}), false))
            .toEqual(['unwaive', 'remove'])
    })

    it('offers the payments and the issued invoice of paid dues to every reader', () => {
        expect(actions(createFinanceDuesEntry({status: DuesStatus.PAID, paidCents: 3000, documentId: 9}), false))
            .toEqual(['invoiceFile', 'payments'])
    })

    it('offers a row across plans its payments only, and a row without marked actions nothing that changes it', () => {
        expect(actions(createFinanceDuesEntry({status: DuesStatus.OPEN, paidCents: 2000, actions: KEPT_OPEN}), true)).toEqual(['payments'])
        expect(actions(createFinanceDuesEntry({status: DuesStatus.OPEN}), false)).toEqual([])
    })
})
