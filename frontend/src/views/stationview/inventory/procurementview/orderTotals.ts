/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {InvoiceStatus, type ProcurementResponse} from '@/api/generated/schema'
import {financialYearOf} from '@/components/finance/financialYear'
import {toIsoDate} from '@/util/format'

/** How much of one thing, in one size, is still to be procured. */
export interface ProcurementTotal {
    key: string
    inventoryName: string
    sizeLabel: string | null
    planned: number
    ordered: number
}

/** The line an order counts towards: its inventory, and its size where the inventory has sizes. */
export function totalKeyOf(entry: ProcurementResponse): string {
    return `${entry.inventoryId}:${entry.sizeId ?? ''}`
}

/**
 * The open orders summed up per inventory and size, planned and ordered apart, in the order of the
 * inventory's name and then the size's.
 */
export function totalsOf(entries: ProcurementResponse[]): ProcurementTotal[] {
    const totals = new Map<string, ProcurementTotal>()
    for (const entry of entries) {
        if (entry.fulfilledAt) continue
        const key = totalKeyOf(entry)
        const total = totals.get(key) ?? {
            key,
            inventoryName: entry.inventoryName,
            sizeLabel: entry.sizeLabel ?? null,
            planned: 0,
            ordered: 0,
        }
        if (entry.orderedAt) total.ordered++
        else total.planned++
        totals.set(key, total)
    }
    return [...totals.values()].sort((a, b) => a.inventoryName.localeCompare(b.inventoryName)
        || (a.sizeLabel ?? '').localeCompare(b.sizeLabel ?? '', undefined, {numeric: true}))
}

/**
 * The line the list stays narrowed to once the totals change: the chosen one while it is still among
 * them, otherwise none, so the last order of a line delivered or struck out does not leave the list
 * narrowed to a line that is no longer shown.
 */
export function keptFilter(filter: string | null, totals: ProcurementTotal[]): string | null {
    return filter !== null && totals.some(total => total.key === filter) ? filter : null
}

/** What the orders of one inventory cost: what is ordered and what was delivered in the financial year. */
export interface ProcurementCost {
    inventoryId: number
    inventoryName: string
    orderedCents: number
    deliveredCents: number
    /** How many of the counted orders have no price, or only one from an invoice that was cancelled. */
    withoutPrice: number
}

/** The financial year the costs are summed up for, and the month the station's financial years start in. */
export interface CostYear {
    year: number
    startMonth: number
}

/**
 * The price an order counts with: its own, unless the invoice it names was cancelled, which takes the
 * money out of the sum again.
 */
export function countedPrice(entry: ProcurementResponse): number | null {
    if (entry.invoice?.status === InvoiceStatus.CANCELLED) return null
    return entry.priceCents ?? null
}

/**
 * The cost of the orders per inventory, in the order of the inventory's name: every order still on its way,
 * and every order delivered within the financial year. Planned orders and those delivered in an earlier year
 * are left out, and an order without a price counts as one without a price rather than as nothing.
 */
export function costsOf(entries: ProcurementResponse[], year: CostYear): ProcurementCost[] {
    const costs = new Map<number, ProcurementCost>()
    for (const entry of entries) {
        const delivered = !!entry.fulfilledAt
            && financialYearOf(toIsoDate(new Date(entry.fulfilledAt)), year.startMonth) === year.year
        const onItsWay = !entry.fulfilledAt && !!entry.orderedAt
        if (!delivered && !onItsWay) continue
        const cost = costs.get(entry.inventoryId) ?? {
            inventoryId: entry.inventoryId,
            inventoryName: entry.inventoryName,
            orderedCents: 0,
            deliveredCents: 0,
            withoutPrice: 0,
        }
        const price = countedPrice(entry)
        if (price === null) cost.withoutPrice++
        else if (delivered) cost.deliveredCents += price
        else cost.orderedCents += price
        costs.set(entry.inventoryId, cost)
    }
    return [...costs.values()].sort((a, b) => a.inventoryName.localeCompare(b.inventoryName))
}
