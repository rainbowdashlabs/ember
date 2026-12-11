/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import type {FinanceYearState} from '@/api/generated/schema'

/** What keeps an open financial year from being closed now. */
export type YearBlocker = 'running' | 'earlier' | 'inbox'

/**
 * What keeps a financial year from being closed, in the order a bookkeeper deals with them: a year still running,
 * an earlier year still open, invoices of the year still in the inbox. A closed year has none.
 *
 * @param state where the year stands
 */
export function yearBlockers(state: FinanceYearState): YearBlocker[] {
    if (state.closed) return []
    const blockers: YearBlocker[] = []
    if (!state.over) blockers.push('running')
    if (state.earlierOpenYear !== null) blockers.push('earlier')
    if (state.inboxInvoices > 0) blockers.push('inbox')
    return blockers
}

/**
 * The name a downloaded year report is saved under: the account, the word for the report and the year, without
 * characters a file name cannot hold.
 *
 * @param accountName the account's name
 * @param word        the word for the report in the reader's language
 * @param year        the financial year
 * @param kind        the PDF report or the ZIP with everything behind it
 */
export function yearReportName(accountName: string, word: string, year: number, kind: 'report' | 'archive'): string {
    const base = `${accountName} ${word} ${year}`.replace(/[\\/:*?"<>|]+/g, ' ').replace(/\s+/g, ' ').trim()
    return `${base}.${kind === 'report' ? 'pdf' : 'zip'}`
}
