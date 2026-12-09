/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {DuesEntryAction, type FinanceDuesEntry} from '@/api/generated/schema'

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
 * What a reader may do to one dues row besides paying, the removal last, each where the server marks the action as
 * theirs. The invoice file and the payments are open to every reader of the row. A list across plans offers the
 * payments only, since the rest belongs on a plan's own page.
 *
 * @param row       the dues, with what the reader may do with them
 * @param linkPlans whether the row stands in a list across plans
 */
export function duesMenu(row: FinanceDuesEntry, linkPlans: boolean): DuesMenuEntry[] {
    const may = (action: DuesEntryAction) => !linkPlans && row.actions.includes(action)
    const entries: (DuesMenuEntry | false)[] = [
        row.documentId !== null && !linkPlans && {action: 'invoiceFile', icon: 'file-invoice-dollar', label: 'finance.dues.invoiceFile', testId: 'invoice-file'},
        may(DuesEntryAction.ISSUE_INVOICE) && {action: 'invoice', icon: 'receipt', label: 'finance.dues.issueInvoice', testId: 'invoice'},
        row.paidCents > 0 && {action: 'payments', icon: 'list', label: 'finance.dues.payments', testId: 'payments'},
        may(DuesEntryAction.CHANGE_AMOUNT) && {action: 'amount', icon: 'pen', label: 'finance.dues.changeAmount', testId: 'amount'},
        may(DuesEntryAction.RELEASE) && {action: 'waive', icon: 'hand', label: 'finance.dues.waive', testId: 'waive'},
        may(DuesEntryAction.REOPEN) && {action: 'unwaive', icon: 'rotate-left', label: 'finance.dues.unwaive', testId: 'unwaive'},
        may(DuesEntryAction.REMOVE) && {action: 'remove', icon: 'trash', label: 'finance.dues.removeEntry', testId: 'remove'},
    ]
    return entries.filter((entry): entry is DuesMenuEntry => entry !== false)
}
