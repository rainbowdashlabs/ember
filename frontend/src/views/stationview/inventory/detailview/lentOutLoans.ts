/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import type {LentOutItem} from '@/api/generated/schema'

/** One loan of an inventory: who borrows it, how many of it, until when and how far it has come. */
export interface LentOutLoan {
    requestId: number
    borrower: string
    quantity: number
    dateTo: string
    status: string
}

/**
 * The loans an inventory is out on, one each: the lines of a loan are counted together, and a line comes once however
 * many of its pieces are set aside, since the server lists it once per piece.
 *
 * @param lines the lent-out lines of the inventory, the earliest return first
 * @returns the loans in the order of their lines
 */
export function lentOutLoans(lines: readonly LentOutItem[]): LentOutLoan[] {
    const loans = new Map<number, LentOutLoan>()
    const counted = new Set<number>()
    for (const line of lines) {
        const loan = loans.get(line.requestId) ?? {
            requestId: line.requestId, borrower: line.requestingStationName, quantity: 0, dateTo: line.dateTo, status: line.status,
        }
        if (!counted.has(line.requestItemId)) {
            counted.add(line.requestItemId)
            loan.quantity += line.quantity
        }
        loans.set(line.requestId, loan)
    }
    return [...loans.values()]
}
