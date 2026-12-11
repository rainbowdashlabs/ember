/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import type {ProcurementResponse} from '@/api/generated/schema'

/** An open, planned order of its own for tests, with what the test cares about laid over it. */
export function testOrder(overrides: Partial<ProcurementResponse> = {}): ProcurementResponse {
    return {
        id: 1, inventoryId: 2, inventoryName: 'Jacken', memberId: null, memberName: '', memberIdentity: null,
        sizeId: null, sizeLabel: null, notes: '', requestedAt: '2026-05-01T08:00:00Z', fulfilledAt: null,
        stock: [], movementId: null, owner: 'STATION', orderedAt: null, orderedByName: null, replaces: null, priceCents: null, invoice: null,
        budget: null, reimbursement: null,
        ...overrides,
    }
}
