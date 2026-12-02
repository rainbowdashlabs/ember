/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {BudgetInterval, CategoryDirection, type BudgetView, type FinanceBudget, type FinanceCategory} from '@/api/generated/schema'
import {formatDate, shiftIsoDate} from '@/util/format'
import {formatCents} from './money'

/**
 * Budgets as the plan shows them. A budget is money set aside for a category, once until a use-by
 * date or again every period. It can be split into parts, each a budget of its own that can be
 * split again; a running part sets its amount aside from the budget above it.
 */

/** The intervals in the order every choice offers them, the shortest first. */
export const BUDGET_INTERVAL_ORDER: readonly BudgetInterval[] = [
    BudgetInterval.MONTHLY, BudgetInterval.QUARTERLY, BudgetInterval.HALF_YEARLY, BudgetInterval.YEARLY,
]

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

/** Where a budget stands today: in a period, not started yet, or over for good. */
export type BudgetState = 'running' | 'upcoming' | 'expired'

/**
 * Where a budget stands on a given day. One with a period running is running; one whose start is
 * still ahead is upcoming; anything else has ended.
 *
 * @param view  the budget with what it holds today
 * @param today the day to judge it on, as an ISO date
 */
export function budgetState(view: BudgetView, today: string): BudgetState {
    if (view.period) return 'running'
    return view.budget.startsOn > today ? 'upcoming' : 'expired'
}

/** The slice of vue-i18n's translate the labels need. */
type Translate = (key: string, named?: Record<string, unknown>) => string

/**
 * How a budget runs, in words: `bis 31.12.2026` for a one-time budget, `monatlich ab 01.01.2026`
 * for a recurring one, with `bis …` added where it ends.
 *
 * @param budget the budget
 * @param t      the translator
 */
export function budgetSchedule(budget: FinanceBudget, t: Translate): string {
    if (!budget.repeatInterval) return t('finance.budgets.until', {date: formatDate(budget.endsOn)})
    const from = t('finance.budgets.repeatsFrom', {interval: t(`finance.budgets.interval.${budget.repeatInterval}`), date: formatDate(budget.startsOn)})
    return budget.endsOn ? `${from} ${t('finance.budgets.until', {date: formatDate(budget.endsOn)})}` : from
}

/**
 * The period running today in words, its first and its last day, or that the budget has not started
 * or has run out.
 *
 * @param view  the budget with what it holds today
 * @param today the day to judge it on, as an ISO date
 * @param t     the translator
 */
export function budgetPeriodText(view: BudgetView, today: string, t: Translate): string {
    if (view.period) {
        return t('finance.budgets.currentPeriod', {first: formatDate(view.period.start), last: formatDate(shiftIsoDate(view.period.end, -1))})
    }
    return budgetState(view, today) === 'upcoming' ? t('finance.budgets.notYet') : t('finance.budgets.expired')
}

/** What the running budgets set aside, in cents, by the direction of their category. */
export interface BudgetTotals {
    income: number
    expense: number
}

/**
 * The sums of the top-level budgets running today by the direction of their category. Parts are
 * never counted, since they are carved out of a budget already counted, not even a part whose budget
 * the reader does not see and that therefore stands at the top of their tree. A category taking money both
 * ways budgets what it pays out, so it counts as spending.
 *
 * @param nodes      the budget tree
 * @param categories the station's categories
 */
export function runningTotals(nodes: readonly BudgetNode[], categories: readonly FinanceCategory[]): BudgetTotals {
    const totals: BudgetTotals = {income: 0, expense: 0}
    for (const {view} of nodes) {
        if (!view.period || view.budget.parentId !== null) continue
        const direction = categories.find(category => category.id === view.budget.categoryId)?.direction
        if (direction === CategoryDirection.INCOME) totals.income += view.budget.amountCents
        else totals.expense += view.budget.amountCents
    }
    return totals
}

/**
 * The top-level budgets split into those still to come or running, and those that have run out.
 *
 * @param nodes the budget tree
 * @param today the day to judge them on, as an ISO date
 */
export function splitByState(nodes: readonly BudgetNode[], today: string): {current: BudgetNode[], expired: BudgetNode[]} {
    return {
        current: nodes.filter(node => budgetState(node.view, today) !== 'expired'),
        expired: nodes.filter(node => budgetState(node.view, today) === 'expired'),
    }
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

/** What decides on which days a budget runs and how much it sets aside. */
export type BudgetSpan = Pick<FinanceBudget, 'amountCents' | 'startsOn' | 'endsOn'>

/**
 * Whether a budget runs on a day: from its start through its use-by date or end, or with no end
 * for as long as it repeats.
 *
 * @param budget the budget
 * @param day    the day, as an ISO date
 */
export function runsOn(budget: BudgetSpan, day: string): boolean {
    return budget.startsOn <= day && (budget.endsOn === null || day <= budget.endsOn)
}

/**
 * Whether parts would set aside more than their budget holds on some day it runs. Only the days a
 * period could change on are looked at: the start of the budget and the start of every part. A
 * recurring part is counted at its amount per period against the budget's amount per period, which
 * is what a period holds.
 *
 * @param frame the budget the parts are split from
 * @param parts the parts, with the one being edited as it would be saved
 */
export function partsExceedFrame(frame: BudgetSpan, parts: readonly BudgetSpan[]): boolean {
    const days = [frame.startsOn, ...parts.map(part => part.startsOn)].filter(day => runsOn(frame, day))
    return days.some(day => parts.filter(part => runsOn(part, day)).reduce((sum, part) => sum + part.amountCents, 0) > frame.amountCents)
}

/** The translation keys a budget's use is written with, one for spending and one for income. */
export interface BudgetUsageKeys {
    spending: string
    income: string
}

/** How the budget plan writes a budget's use. */
export const PLAN_USAGE_KEYS: BudgetUsageKeys = {spending: 'finance.budgets.usage', income: 'finance.budgets.usageIncome'}

/** A budget's use in its running period, written out, and whether it calls for a warning. */
export interface BudgetUsageLine {
    text: string
    /** Whether an expense budget is overspent. An income budget beyond its plan is no warning. */
    warning: boolean
}

/**
 * How a running budget's use reads: what an expense budget used and has left, or what an income budget
 * took in and still has open. An overspent expense budget calls for a warning.
 *
 * @param usedCents   what the bookings used, or null where the reader may not see it
 * @param leftCents   what is left, below zero when used beyond the amount, or null where withheld
 * @param takesIncome whether the budget plans income
 * @param t           the translator
 * @param keys        the keys to write it with, the budget plan's where none are given
 * @return the line, or null where the use is withheld
 */
export function budgetUsage(
    usedCents: number | null | undefined,
    leftCents: number | null | undefined,
    takesIncome: boolean,
    t: Translate,
    keys: BudgetUsageKeys = PLAN_USAGE_KEYS,
): BudgetUsageLine | null {
    if (usedCents === null || usedCents === undefined || leftCents === null || leftCents === undefined) return null
    return {
        text: t(takesIncome ? keys.income : keys.spending, {used: formatCents(usedCents), left: formatCents(leftCents)}),
        warning: !takesIncome && leftCents < 0,
    }
}
