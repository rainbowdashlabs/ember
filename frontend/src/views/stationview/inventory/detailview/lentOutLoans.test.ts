/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it} from 'vitest'
import type {LentOutItem} from '@/api/generated/schema'
import {lentOutLoans} from './lentOutLoans'

function line(requestItemId: number, requestId: number, quantity: number, assignedItemId: number | null, borrower: string): LentOutItem {
    return {
        requestItemId, requestId, itemId: null, quantity, assignedItemId, status: 'LENT', dateFrom: '2026-12-01', dateTo: '2026-12-13',
        requestingStationName: borrower, borrowerMemberId: null,
    }
}

describe('lentOutLoans', () => {
    it('counts each line of a loan once however many pieces it holds, and keeps loans apart', () => {
        const lines = [
            line(1, 10, 6, 101, 'Kita Sonnenschein'),
            line(1, 10, 6, 102, 'Kita Sonnenschein'),
            line(2, 10, 2, null, 'Kita Sonnenschein'),
            line(3, 11, 1, 103, 'Mia Muster'),
        ]

        expect(lentOutLoans(lines)).toEqual([
            {requestId: 10, borrower: 'Kita Sonnenschein', quantity: 8, dateTo: '2026-12-13', status: 'LENT'},
            {requestId: 11, borrower: 'Mia Muster', quantity: 1, dateTo: '2026-12-13', status: 'LENT'},
        ])
    })
})
