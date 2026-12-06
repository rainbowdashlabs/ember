/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {DuesStatus, type FinanceDuesEntry} from '@/api/generated/schema'

/** What an entry of a dues row's menu does. */
export type DuesMenuAction = 'invoiceFile' | 'invoice' | 'payments' | 'amount' | 'waive' | 'unwaive' | 'remove'

/** One entry of a dues row's menu: what it does, its icon, its text and what it answers to in a test. */
export interface DuesMenuEntry {
    action: DuesMenuAction
    icon: string
    label: string
    testId: string
}

/**
 * What a reader may do to one dues row besides paying, the removal last. The invoice, a changed amount, letting
 * dues go and removing them are for whoever keeps the books, and only on a plan's own page; across plans a row
 * offers its payments only. Dues of a standing fee's period are never removed by hand, since the fee's payers decide
 * who owes; they are let go instead.
 *
 * @param row       the dues
 * @param keeps     whether the reader keeps the books of the plan's account
 * @param linkPlans whether the row stands in a list across plans
 * @param keepsWhole whether the reader keeps the books of the whole account, who alone issues an invoice from a template
 * @param period    whether the row belongs to a period of a standing fee
 */
export function duesMenu(row: FinanceDuesEntry, keeps: boolean, linkPlans: boolean, keepsWhole = true, period = false): DuesMenuEntry[] {
    const open = row.status === DuesStatus.OPEN
    const manages = keeps && !linkPlans
    const entries: (DuesMenuEntry | false)[] = [
        row.documentId !== null && !linkPlans && {action: 'invoiceFile', icon: 'file-invoice-dollar', label: 'finance.dues.invoiceFile', testId: 'invoice-file'},
        row.documentId === null && manages && keepsWhole && open && {action: 'invoice', icon: 'receipt', label: 'finance.dues.issueInvoice', testId: 'invoice'},
        row.paidCents > 0 && {action: 'payments', icon: 'list', label: 'finance.dues.payments', testId: 'payments'},
        manages && open && {action: 'amount', icon: 'pen', label: 'finance.dues.changeAmount', testId: 'amount'},
        manages && open && {action: 'waive', icon: 'hand', label: 'finance.dues.waive', testId: 'waive'},
        manages && row.status === DuesStatus.WAIVED && {action: 'unwaive', icon: 'rotate-left', label: 'finance.dues.unwaive', testId: 'unwaive'},
        manages && !period && row.paidCents === 0 && {action: 'remove', icon: 'trash', label: 'finance.dues.removeEntry', testId: 'remove'},
    ]
    return entries.filter((entry): entry is DuesMenuEntry => entry !== false)
}
