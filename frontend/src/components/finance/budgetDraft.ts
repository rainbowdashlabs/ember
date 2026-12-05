/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {BudgetInterval, type BudgetRequest, type FinanceBudget, type FinanceCategory, type RestrictionAudience} from '@/api/generated/schema'
import type {RestrictionSelection} from '@/api/types'
import {toRestriction} from '@/components/input/restriction'
import {categoryTree} from '@/components/finance/categories'
import {centsAsInput, parseEuro} from '@/components/finance/money'

/** Whether a budget is set aside once until a use-by date, or topped up again every period. */
export type BudgetKind = 'ONCE' | 'REPEAT'

/** A budget as its dialog edits it. */
export interface BudgetDraft {
    categoryId: number | null
    /** The account, or nothing for a budget of the whole station. */
    accountId: number | null
    name: string
    /** The amount in euros as typed. */
    amount: string
    kind: BudgetKind
    startsOn: string
    /** The use-by date of a one-time budget, or the optional end of a recurring one, or empty. */
    endsOn: string
    interval: BudgetInterval
    /** Who owns the budget and so splits it further; nobody unless named. */
    owners: RestrictionSelection
}

/**
 * The draft a dialog opens with: the budget as it is, or a new one-time budget starting today. A new
 * part starts with the category, the account and the end of the budget it is split from.
 *
 * @param budget the budget to change, or nothing for a new one
 * @param parent the budget a new part is split from, or nothing
 * @param today  the day a new budget starts on, as an ISO date
 * @param owners the owners of the budget to change, as far as the reader sees them
 */
export function budgetDraft(budget: FinanceBudget | null, parent: FinanceBudget | null, today: string, owners?: RestrictionAudience | null): BudgetDraft {
    if (budget) {
        return {
            categoryId: budget.categoryId,
            accountId: budget.accountId,
            name: budget.name,
            amount: centsAsInput(budget.amountCents),
            kind: budget.repeatInterval ? 'REPEAT' : 'ONCE',
            startsOn: budget.startsOn,
            endsOn: budget.endsOn ?? '',
            interval: budget.repeatInterval ?? BudgetInterval.YEARLY,
            owners: toRestriction(owners),
        }
    }
    return {
        categoryId: parent?.categoryId ?? null,
        accountId: parent?.accountId ?? null,
        name: '',
        amount: '',
        kind: 'ONCE',
        startsOn: today,
        endsOn: parent?.endsOn ?? '',
        interval: BudgetInterval.YEARLY,
        owners: toRestriction(),
    }
}

/** What keeps a draft from being saved, the first thing found, as the key of its message. */
export type BudgetProblem = 'category' | 'amount' | 'start' | 'useBy' | 'endBeforeStart'

/**
 * What keeps a draft from being saved, checked the way the server checks it: a category, an amount
 * of zero or more, a start, a use-by date for a one-time budget, and no end before the start.
 *
 * @param draft the draft as the dialog holds it
 */
export function budgetProblem(draft: BudgetDraft): BudgetProblem | null {
    const cents = parseEuro(draft.amount)
    if (draft.categoryId === null) return 'category'
    if (cents === null || cents < 0) return 'amount'
    if (draft.startsOn === '') return 'start'
    if (draft.kind === 'ONCE' && draft.endsOn === '') return 'useBy'
    if (draft.endsOn !== '' && draft.endsOn < draft.startsOn) return 'endBeforeStart'
    return null
}

/**
 * What is sent for a draft that passed {@link budgetProblem}. A one-time budget sends no interval, a
 * recurring one its interval and its end only where one is given. The owners always go along, so
 * naming nobody takes the owners away.
 *
 * @param draft    the draft as the dialog holds it
 * @param parentId the budget a new part is split from, or nothing
 */
export function budgetRequest(draft: BudgetDraft, parentId: number | null): BudgetRequest {
    return {
        categoryId: draft.categoryId ?? undefined,
        accountId: draft.accountId,
        parentId,
        name: draft.name.trim() || null,
        amountCents: parseEuro(draft.amount) ?? 0,
        startsOn: draft.startsOn,
        endsOn: draft.endsOn || null,
        repeatInterval: draft.kind === 'REPEAT' ? draft.interval : null,
        owners: draft.owners,
    }
}

/** A category as a budget can choose it, named with the category it sits below. */
export interface CategoryChoice {
    id: number
    label: string
}

/**
 * The categories a budget can take, in tree order, a child named after its parent. A part takes its
 * budget's category or one below it; any other budget takes any category in use. The category the
 * budget already has is always among them.
 *
 * @param categories the station's categories
 * @param parent     the budget a part is split from, or nothing
 * @param current    the category the budget has now, or nothing
 */
export function budgetCategoryChoices(categories: readonly FinanceCategory[], parent: FinanceBudget | null, current: number | null): CategoryChoice[] {
    const nameOf = (id: number | null) => categories.find(category => category.id === id)?.name
    return categoryTree(categories)
        .filter(({category}) => category.id === current || !category.archived)
        .filter(({category}) => !parent || category.id === parent.categoryId || category.parentId === parent.categoryId || category.id === current)
        .map(({category, depth}) => ({
            id: category.id,
            label: depth === 1 ? `${nameOf(category.parentId) ?? ''} / ${category.name}` : category.name,
        }))
}
