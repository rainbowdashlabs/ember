/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import type {ProcurementResponse} from '@/api/generated/schema'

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
