/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {CategoryDirection, type BudgetDraft, type FinanceBudget, type FinanceCategory, type RestrictionAudience} from '@/api/generated/schema'
import type {RestrictionSelection} from '@/api/types'
import {toRestriction} from '@/components/input/restriction'
import {categoryTree} from '@/components/finance/categories'
import {centsAsInput, parseEuro} from '@/components/finance/money'

/** A budget as its dialog edits it. */
export interface BudgetFormDraft {
    categoryId: number | null
    /** The account, or nothing for a budget of the whole station. */
    accountId: number | null
    name: string
    /** The financial year, named after the calendar year it starts in. */
    year: number
    /** The money planned to go out, in euros as typed, empty for none. */
    spending: string
    /** The income expected, in euros as typed, empty for none. */
    income: string
    /** Who owns the budget and so splits it further; nobody unless named. */
    owners: RestrictionSelection
    /** The fund of its account the budget is kept for, or null for the account's first fund and for no account. */
    fundId: number | null
}

/**
 * The draft a dialog opens with: the budget as it is, or a new one in the year given. A new part starts with
 * the category, the account and the year of the budget it is split from.
 *
 * @param budget the budget to change, or nothing for a new one
 * @param parent the budget a new part is split from, or nothing
 * @param year   the financial year a new budget is for
 * @param owners the owners of the budget to change, as far as the reader sees them
 */
export function budgetDraft(budget: FinanceBudget | null, parent: FinanceBudget | null, year: number, owners?: RestrictionAudience | null): BudgetFormDraft {
    if (budget) {
        return {
            categoryId: budget.categoryId,
            accountId: budget.accountId,
            name: budget.name,
            year: budget.year,
            spending: budget.spendingCents > 0 ? centsAsInput(budget.spendingCents) : '',
            income: budget.incomeCents > 0 ? centsAsInput(budget.incomeCents) : '',
            owners: toRestriction(owners),
            fundId: budget.fundId ?? null,
        }
    }
    return {
        categoryId: parent?.categoryId ?? null,
        accountId: parent?.accountId ?? null,
        name: '',
        year: parent?.year ?? year,
        spending: '',
        income: '',
        owners: toRestriction(),
        fundId: parent?.fundId ?? null,
    }
}

/** Which sides a category lets a budget plan: spending where it takes money out, income where it takes it in. */
export interface PlannableSides {
    spending: boolean
    income: boolean
}

/**
 * The sides a budget on a category can plan, both while no category is chosen.
 *
 * @param category the category, or nothing
 */
export function plannableSides(category: FinanceCategory | undefined): PlannableSides {
    return {
        spending: category?.direction !== CategoryDirection.INCOME,
        income: category?.direction !== CategoryDirection.EXPENSE,
    }
}

/**
 * An amount as typed, in cents: zero for an empty field, null for something that is no amount or is below zero.
 *
 * @param typed the field's text
 */
export function typedCents(typed: string): number | null {
    if (typed.trim() === '') return 0
    const cents = parseEuro(typed)
    return cents === null || cents < 0 ? null : cents
}

/** What keeps a draft from being saved, the first thing found, as the key of its message. */
export type BudgetProblem = 'category' | 'year' | 'spending' | 'income' | 'empty'

/**
 * What keeps a draft from being saved, checked the way the server checks it: a category, a whole year from 2000 on
 * (how far ahead is left to the server), amounts of zero or more on each side, and spending or income above zero.
 * A side the category does not take counts as empty.
 *
 * @param draft the draft as the dialog holds it
 * @param sides the sides the chosen category takes
 */
export function budgetProblem(draft: BudgetFormDraft, sides: PlannableSides = {spending: true, income: true}): BudgetProblem | null {
    if (draft.categoryId === null) return 'category'
    if (!Number.isInteger(draft.year) || draft.year < 2000) return 'year'
    const spending = sides.spending ? typedCents(draft.spending) : 0
    const income = sides.income ? typedCents(draft.income) : 0
    if (spending === null) return 'spending'
    if (income === null) return 'income'
    if (spending === 0 && income === 0) return 'empty'
    return null
}

/**
 * What a budget plans on either side, as it would be saved: a side the category does not take is nothing.
 *
 * @param draft the draft as the dialog holds it
 * @param sides the sides the chosen category takes
 */
export function plannedCents(draft: BudgetFormDraft, sides: PlannableSides): {spendingCents: number, incomeCents: number} {
    return {
        spendingCents: sides.spending ? typedCents(draft.spending) ?? 0 : 0,
        incomeCents: sides.income ? typedCents(draft.income) ?? 0 : 0,
    }
}

/**
 * What is sent for a draft that passed {@link budgetProblem}. The owners always go along, so naming nobody takes
 * the owners away.
 *
 * @param draft    the draft as the dialog holds it
 * @param parentId the budget a new part is split from, or nothing
 * @param sides    the sides the chosen category takes
 */
export function budgetRequest(draft: BudgetFormDraft, parentId: number | null, sides: PlannableSides = {spending: true, income: true}): BudgetDraft {
    return {
        categoryId: draft.categoryId ?? undefined,
        accountId: draft.accountId,
        fundId: draft.fundId,
        parentId,
        name: draft.name.trim() || null,
        year: draft.year,
        ...plannedCents(draft, sides),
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
