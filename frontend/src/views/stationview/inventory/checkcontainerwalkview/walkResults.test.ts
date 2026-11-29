/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it} from 'vitest'
import type {InventoryItem} from '@/api/generated/schema'
import type {ExpectedRow} from './types'
import {countWalkResults, toCheckItems} from './walkResults'

function row(id: number, result: ExpectedRow['result']): ExpectedRow {
    return {item: {id, inventoryId: 3} as InventoryItem, result, lastCheck: null} as unknown as ExpectedRow
}

/** A walk counts what it found and sends each result, a damaged piece as there and damaged. */
describe('walkResults', () => {
    it('counts a damaged piece as there and sends it as damaged', () => {
        const rows = [row(1, 'CONFIRMED'), row(2, 'DAMAGED'), row(3, 'LOST'), row(4, 'PENDING')]

        expect(countWalkResults(rows, [])).toEqual({confirmed: 2, missing: 1, pending: 1, extra: 0})
        expect(toCheckItems(rows, []).map(item => item.result)).toEqual(['CONFIRMED', 'DAMAGED', 'LOST', 'NOT_IN_POSSESSION'])
    })
})
