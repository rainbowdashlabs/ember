/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import type {FinanceCategory, FinanceOverviewCategory} from '@/api/generated/schema'

/**
 * What came in and went out on a top-level category, its child categories included, with the child
 * categories that were booked on listed below it.
 */
export interface CategorySum {
    id: number
    /** Empty when the category is no longer known. */
    name: string
    incomeCents: number
    expenseCents: number
    parts: CategorySum[]
}

/**
 * Rolls the sums per category up to their top-level categories. A top-level category carries what was
 * booked on it directly and on every child below it; the children booked on are listed as its parts.
 * A parent nothing was booked on directly still appears, named from the station's categories.
 *
 * @param totals     the sums per category as the overview reports them
 * @param categories the station's categories, for the names of parents nothing was booked on directly
 * @return the top-level categories, the one that moved the most money first, then by name
 */
export function rollUpCategories(totals: readonly FinanceOverviewCategory[], categories: readonly FinanceCategory[]): CategorySum[] {
    const tops = new Map<number, CategorySum>()
    const topOf = (id: number, name: string): CategorySum => {
        const existing = tops.get(id)
        if (existing) return existing
        const created: CategorySum = {id, name, incomeCents: 0, expenseCents: 0, parts: []}
        tops.set(id, created)
        return created
    }
    for (const total of totals) {
        const top = total.parentId === null
            ? topOf(total.categoryId, total.name)
            : topOf(total.parentId, nameOf(total.parentId, totals, categories))
        if (total.parentId === null) top.name = total.name
        top.incomeCents += total.incomeCents
        top.expenseCents += total.expenseCents
        if (total.parentId !== null) {
            top.parts.push({id: total.categoryId, name: total.name, incomeCents: total.incomeCents, expenseCents: total.expenseCents, parts: []})
        }
    }
    const ordered = [...tops.values()].sort(byMoneyThenName)
    for (const top of ordered) top.parts.sort(byMoneyThenName)
    return ordered
}

function nameOf(id: number, totals: readonly FinanceOverviewCategory[], categories: readonly FinanceCategory[]): string {
    return categories.find(category => category.id === id)?.name
        ?? totals.find(total => total.categoryId === id)?.name
        ?? ''
}

function byMoneyThenName(first: CategorySum, second: CategorySum): number {
    const moved = (sum: CategorySum) => sum.incomeCents + sum.expenseCents
    return moved(second) - moved(first) || first.name.localeCompare(second.name, 'de')
}
