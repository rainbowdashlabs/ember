/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment node */
import {describe, expect, it} from 'vitest'
import type {FinanceYearState} from '@/api/generated/schema'
import {yearBlockers, yearReportName} from './yearClose'

const OPEN: FinanceYearState = {
    year: 2025, start: '2025-01-01', end: '2026-01-01', over: true, closed: false, closedAt: null, closedBy: null,
    countedCents: null, closingCents: 15000, inboxInvoices: 0, earlierOpenYear: null, laterClosed: false, reopenings: [],
}

/** What keeps a year from being closed, and how its report is named. */
describe('yearClose', () => {
    it('lists what keeps an open year from being closed, and nothing for a closed one', () => {
        expect(yearBlockers(OPEN)).toEqual([])
        expect(yearBlockers({...OPEN, over: false, earlierOpenYear: 2024, inboxInvoices: 2})).toEqual(['running', 'earlier', 'inbox'])
        expect(yearBlockers({...OPEN, closed: true, inboxInvoices: 2})).toEqual([])
    })

    it('builds the report file name from the account and the year', () => {
        expect(yearReportName('Kasse / Jugend', 'Jahresbericht', 2025, 'report')).toBe('Kasse Jugend Jahresbericht 2025.pdf')
        expect(yearReportName('Giro', 'Jahresbericht', 2025, 'archive')).toBe('Giro Jahresbericht 2025.zip')
    })
})
