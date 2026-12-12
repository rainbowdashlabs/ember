/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {DuesStatus, type FinanceOwnDues} from '@/api/generated/schema'

/**
 * The dues that wait for the reader's payment among their own and those they look after: open, asked already, and
 * not reported as paid.
 *
 * @param own   the reader's dues and those of the members in their care
 * @param today the station's day
 */
export function openPayments(own: readonly FinanceOwnDues[], today: string): FinanceOwnDues[] {
    return own.filter(item => item.entry.status === DuesStatus.OPEN && item.entry.reportedPaidAt === null
        && (item.entry.requestedFrom === null || item.entry.requestedFrom <= today))
}
