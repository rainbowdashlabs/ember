/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import type {BudgetSide} from '@/api/generated/schema'
import type {BudgetNode} from './budgets'

/**
 * The planned amount, the actual amount and the deviation of one side, in cents; the actual amount and the deviation
 * are null where the use is withheld.
 */
export interface SideDeviation {
    planned: number
    actual: number | null
    /** Above zero where it went better than planned: less spent, or more taken in. */
    deviation: number | null
}

/** One budget of the plan against actual table, with how deep it sits below the budgets it is part of. */
export interface DeviationRow {
    node: BudgetNode
    depth: number
    spending: SideDeviation
    income: SideDeviation
}

/**
 * Planned amount, actual amount and deviation of one side. Spending went better the less was spent, income the more
 * came in.
 * @param side the side as the plan sends it, its use including its parts
 * @param kind which side it is
 */
export function sideDeviation(side: BudgetSide, kind: 'spending' | 'income'): SideDeviation {
    const actual = side.usedCents ?? null
    if (actual === null) return {planned: side.plannedCents, actual: null, deviation: null}
    return {planned: side.plannedCents, actual, deviation: kind === 'spending' ? side.plannedCents - actual : actual - side.plannedCents}
}

/**
 * The budgets of a tree as the rows of the plan against actual table, each followed by its parts.
 *
 * @param nodes the budget tree of one year
 */
export function deviationRows(nodes: readonly BudgetNode[]): DeviationRow[] {
    const rows: DeviationRow[] = []
    const add = (node: BudgetNode, depth: number) => {
        rows.push({node, depth, spending: sideDeviation(node.view.spending, 'spending'), income: sideDeviation(node.view.income, 'income')})
        node.parts.forEach(part => add(part, depth + 1))
    }
    nodes.forEach(node => add(node, 0))
    return rows
}

/**
 * What the top-level budgets of a year plan and took together per side, counted as the plan's sums are. Parts are
 * never added, not even one whose budget the reader does not see, since a budget's use already includes them; a
 * use withheld from the reader leaves the year's actual amount and deviation open.
 *
 * @param rows the rows of the table
 */
export function deviationTotals(rows: readonly DeviationRow[]): {spending: SideDeviation, income: SideDeviation} {
    const tops = rows.filter(row => row.node.view.budget.parentId === null)
    const total = (pick: (row: DeviationRow) => SideDeviation, kind: 'spending' | 'income'): SideDeviation => {
        const planned = tops.reduce((sum, row) => sum + pick(row).planned, 0)
        if (tops.some(row => pick(row).actual === null)) return {planned, actual: null, deviation: null}
        const actual = tops.reduce((sum, row) => sum + (pick(row).actual ?? 0), 0)
        return {planned, actual, deviation: kind === 'spending' ? planned - actual : actual - planned}
    }
    return {spending: total(row => row.spending, 'spending'), income: total(row => row.income, 'income')}
}
