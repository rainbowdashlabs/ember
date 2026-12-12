/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {describe, expect, it} from 'vitest'
import type {FinanceDocument} from '@/api/generated/schema'
import {createFinanceReimbursement} from '@/test/mocks/factories'
import {documentColumns} from '../documentsview/documentColumns'
import {reimbursementColumns} from './reimbursementColumns'

const t = (key: string) => key

/** Days of filing and mailing are the station's days, so a moment just before midnight in UTC is already the next day. */
describe('finance columns of a moment', () => {
    it('files a reimbursement under the station\'s day across midnight', () => {
        const filed = reimbursementColumns(t, () => '', 'Europe/Berlin').find(column => column.key === 'createdAt')
        const late = createFinanceReimbursement({createdAt: '2026-03-31T22:30:00Z'})

        expect(filed?.value(late)).toBe('2026-04-01')
    })

    it('dates the last mailing of a document on the station\'s day, and leaves an unmailed one empty', () => {
        const sent = documentColumns(t, 'Europe/Berlin').find(column => column.key === 'sent')

        expect(sent?.value({lastSentAt: '2026-12-31T23:15:00Z'} as FinanceDocument)).toBe('2027-01-01')
        expect(sent?.value({lastSentAt: null} as FinanceDocument)).toBe('')
    })
})
