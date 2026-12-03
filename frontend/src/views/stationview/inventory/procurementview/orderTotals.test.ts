/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it} from 'vitest'
import {InvoiceStatus} from '@/api/generated/schema'
import {costsOf, keptFilter, totalKeyOf, totalsOf} from './orderTotals'
import {testOrder} from './testOrders'

/** How much is still to be procured, per inventory and size. */
describe('orderTotals', () => {
    it('sums open orders per inventory and size, planned and ordered apart, and leaves delivered ones out', () => {
        const totals = totalsOf([
            testOrder({id: 1, inventoryId: 2, inventoryName: 'Jacken', sizeId: 7, sizeLabel: '52'}),
            testOrder({id: 2, inventoryId: 2, inventoryName: 'Jacken', sizeId: 7, sizeLabel: '52', orderedAt: '2026-05-02T08:00:00Z'}),
            testOrder({id: 3, inventoryId: 2, inventoryName: 'Jacken', sizeId: 6, sizeLabel: '48'}),
            testOrder({id: 4, inventoryId: 3, inventoryName: 'Helme'}),
            testOrder({id: 5, inventoryId: 3, inventoryName: 'Helme', fulfilledAt: '2026-05-04T08:00:00Z'}),
        ])

        expect(totals.map(total => [total.inventoryName, total.sizeLabel, total.planned, total.ordered])).toEqual([
            ['Helme', null, 1, 0],
            ['Jacken', '48', 1, 0],
            ['Jacken', '52', 1, 1],
        ])
    })

    it('drops the chosen line once it is no longer among the totals', () => {
        const totals = totalsOf([testOrder({inventoryId: 2, sizeId: 7})])

        expect(keptFilter('2:7', totals)).toBe('2:7')
        expect(keptFilter('2:7', [])).toBeNull()
        expect(keptFilter(null, totals)).toBeNull()
    })

    it('keys an order by its inventory and size', () => {
        expect(totalKeyOf(testOrder({inventoryId: 2, sizeId: 7}))).toBe('2:7')
        expect(totalKeyOf(testOrder({inventoryId: 3}))).toBe('3:')
    })

    it('sums the cost per inventory over what is on its way and what was delivered in the financial year', () => {
        const cancelled = {status: InvoiceStatus.CANCELLED, procurements: 1, readable: false, id: null, invoiceNumber: null, counterpartyName: null, amountCents: null}
        const costs = costsOf([
            testOrder({id: 1, inventoryId: 2, inventoryName: 'Jacken', orderedAt: '2026-08-02T08:00:00Z', priceCents: 12_000}),
            testOrder({id: 2, inventoryId: 2, inventoryName: 'Jacken', orderedAt: '2026-08-02T08:00:00Z'}),
            testOrder({id: 3, inventoryId: 2, inventoryName: 'Jacken', fulfilledAt: '2026-09-04T08:00:00Z', priceCents: 11_500}),
            testOrder({id: 4, inventoryId: 2, inventoryName: 'Jacken', fulfilledAt: '2026-06-30T08:00:00Z', priceCents: 99_999}),
            testOrder({id: 5, inventoryId: 2, inventoryName: 'Jacken', priceCents: 50_000}),
            testOrder({id: 6, inventoryId: 3, inventoryName: 'Helme', fulfilledAt: '2026-07-10T08:00:00Z', priceCents: 30_000, invoice: cancelled}),
        ], {year: 2026, startMonth: 7})

        expect(costs.map(cost => [cost.inventoryName, cost.orderedCents, cost.deliveredCents, cost.withoutPrice])).toEqual([
            ['Helme', 0, 0, 1],
            ['Jacken', 12_000, 11_500, 1],
        ])
    })
})
