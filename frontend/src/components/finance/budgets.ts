/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import type {BudgetSide, BudgetView, FinanceBudget} from '@/api/generated/schema'
import {formatCents} from './money'

/**
 * Budgets as the plan shows them. A budget is what a station plans for a category in one financial year: money to
 * spend, income it expects, or both, the balance of the two showing what the station carries or keeps. It can be split into
 * parts, each a budget of its own that can be split again; a part sets its amounts aside from the budget above it.
 */

/** One budget in the tree, with the parts it is split into, each again with its own. */
export interface BudgetNode {
    view: BudgetView
    parts: BudgetNode[]
}

/**
 * The budgets as a tree: every budget whose parent is not among them at the top, and below each its
 * parts, all in the order they came in. A part whose budget the reader does not see stands at the
 * top rather than vanishing.
 *
 * @param views the budgets as the server sent them
 */
export function budgetTree(views: readonly BudgetView[]): BudgetNode[] {
    const known = new Set(views.map(view => view.budget.id))
    const nodeOf = (view: BudgetView): BudgetNode => ({
        view,
        parts: views.filter(part => part.budget.parentId === view.budget.id).map(nodeOf),
    })
    return views.filter(view => view.budget.parentId === null || !known.has(view.budget.parentId)).map(nodeOf)
}

/**
 * The budgets the reader owns, each with everything below it: every budget they may split whose own
 * budget they may not split, so a budget they own inside another they own is shown within that one.
 *
 * @param nodes the budget tree
 */
export function ownedTrees(nodes: readonly BudgetNode[]): BudgetNode[] {
    return nodes.flatMap(node => node.view.maySplit ? [node] : ownedTrees(node.parts))
}

/**
 * The name a budget carries beyond its category, empty where it has none or only repeats the category.
 *
 * @param name         the budget's own name
 * @param categoryName the name of its category, where known
 */
export function ownBudgetName(name: string, categoryName: string | undefined): string {
    return name === categoryName ? '' : name
}

/** What the top-level budgets of a year plan together, in cents. */
export interface BudgetTotals {
    spending: number
    income: number
}

/**
 * What the top-level budgets of the tree plan together. Parts are never counted, since they are carved out of a
 * budget already counted, not even a part whose budget the reader does not see and that therefore stands at the
 * top of their tree.
 *
 * @param nodes the budget tree of one year
 */
export function planTotals(nodes: readonly BudgetNode[]): BudgetTotals {
    return nodes
        .filter(node => node.view.budget.parentId === null)
        .reduce((sum, node) => ({
            spending: sum.spending + node.view.budget.spendingCents,
            income: sum.income + node.view.budget.incomeCents,
        }), {spending: 0, income: 0})
}

/**
 * What a budget or a sum leaves to the station: its income less its spending, below zero where the station
 * carries the difference itself.
 *
 * @param planned what is planned on either side
 */
export function balanceOf(planned: BudgetTotals): number {
    return planned.income - planned.spending
}

/** What decides whether parts fit into their budget. */
export type BudgetAmounts = Pick<FinanceBudget, 'spendingCents' | 'incomeCents'>

/**
 * Whether parts would set aside more than their budget plans on a side.
 *
 * @param frame the budget the parts are split from
 * @param parts the parts, with the one being edited as it would be saved
 */
export function partsExceedFrame(frame: BudgetAmounts, parts: readonly BudgetAmounts[]): boolean {
    const spending = parts.reduce((sum, part) => sum + part.spendingCents, 0)
    const income = parts.reduce((sum, part) => sum + part.incomeCents, 0)
    return spending > frame.spendingCents || income > frame.incomeCents
}

/** The translation keys a budget's use is written with, one for spending and one for income. */
export interface BudgetUsageKeys {
    spending: string
    income: string
}

/** How the budget plan writes a budget's use. */
export const PLAN_USAGE_KEYS: BudgetUsageKeys = {spending: 'finance.budgets.usage', income: 'finance.budgets.usageIncome'}

/** One side's use, written out and as the amounts a bar is drawn from, and whether it calls for a warning. */
export interface BudgetUsageLine {
    side: 'spending' | 'income'
    /** What was spent or came in, in cents, the parts' bookings included. */
    used: number
    /** What the side plans, in cents. */
    planned: number
    /** What procurements ordered against it and is not paid yet, in cents; zero where nothing is or it is withheld. */
    ordered: number
    text: string
    /** Whether what was spent and what is ordered went beyond what is planned. Income beyond its plan is no warning. */
    warning: boolean
}

/** The slice of vue-i18n's translate the labels need. */
type Translate = (key: string, named?: Record<string, unknown>) => string

/**
 * How far a budget has come per side: what was spent of the spending planned and what came in of the income
 * expected, the bookings of its parts included, with what is ordered against the spending and not paid yet. A side
 * with nothing planned, used or ordered is left out, and so is a side whose use is withheld. Spending and orders
 * beyond the plan call for a warning.
 *
 * @param spending its spending side
 * @param income   its income side
 * @param t        the translator
 * @param keys     the keys to write it with, the budget plan's where none are given
 */
export function budgetUsage(spending: BudgetSide, income: BudgetSide, t: Translate, keys: BudgetUsageKeys = PLAN_USAGE_KEYS): BudgetUsageLine[] {
    const lines: BudgetUsageLine[] = []
    const add = (side: 'spending' | 'income', of: BudgetSide) => {
        const used = of.usedCents
        const ordered = of.orderedCents ?? 0
        if (used === null || used === undefined || (of.plannedCents === 0 && used === 0 && ordered === 0)) return
        const text = t(keys[side], {used: formatCents(used), planned: formatCents(of.plannedCents)})
        lines.push({
            side,
            used,
            planned: of.plannedCents,
            ordered,
            text: ordered > 0 ? `${text}, ${t('finance.budgets.usageOrdered', {ordered: formatCents(ordered)})}` : text,
            warning: side === 'spending' && (of.leftCents ?? 0) < 0,
        })
    }
    add('spending', spending)
    add('income', income)
    return lines
}

/**
 * The room the content of a budget cell leaves for the level strips in front of it, beside the cell's own padding.
 *
 * @param depth how many budgets the part sits below
 */
export function depthIndent(depth: number): {paddingLeft: string} | undefined {
    return depth > 0 ? {paddingLeft: `${depth * 0.75}rem`} : undefined
}
