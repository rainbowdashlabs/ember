/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it} from 'vitest'
import {CategoryDirection} from '@/api/generated/schema'
import {createAudience, createFinanceBudget, createFinanceCategory} from '@/test/mocks/factories'
import {budgetCategoryChoices, budgetDraft, budgetProblem, budgetRequest, plannableSides} from './budgetDraft'

const YEAR = 2026
const filled = {...budgetDraft(null, null, YEAR), categoryId: 2, spending: '1.200,00', income: '800'}

describe('budgetProblem', () => {
    it('lets a budget with spending, income or both through', () => {
        expect(budgetProblem(filled)).toBeNull()
        expect(budgetProblem({...filled, income: ''})).toBeNull()
        expect(budgetProblem({...filled, spending: ''})).toBeNull()
    })

    it('needs a category, a year from 2000 on, amounts it can read and something planned', () => {
        expect(budgetProblem({...filled, categoryId: null})).toBe('category')
        expect(budgetProblem({...filled, spending: '12,345'})).toBe('spending')
        expect(budgetProblem({...filled, income: '-5'})).toBe('income')
        expect(budgetProblem({...filled, year: 1999})).toBe('year')
        expect(budgetProblem({...filled, year: Number.NaN})).toBe('year')
        expect(budgetProblem({...filled, spending: '', income: '0'})).toBe('empty')
    })

    it('counts a side the category does not take as empty', () => {
        expect(budgetProblem({...filled, spending: ''}, {spending: true, income: false})).toBe('empty')
    })
})

describe('plannableSides', () => {
    it('lets a category plan the sides it takes money on', () => {
        expect(plannableSides(createFinanceCategory({direction: CategoryDirection.EXPENSE}))).toEqual({spending: true, income: false})
        expect(plannableSides(createFinanceCategory({direction: CategoryDirection.INCOME}))).toEqual({spending: false, income: true})
        expect(plannableSides(createFinanceCategory({direction: CategoryDirection.BOTH}))).toEqual({spending: true, income: true})
    })
})

describe('budgetRequest', () => {
    it('sends both sides in cents with the year, and no empty name', () => {
        expect(budgetRequest(filled, 4)).toEqual({
            categoryId: 2, accountId: null, fundId: null, parentId: 4, name: null, year: YEAR, spendingCents: 120000, incomeCents: 80000,
            owners: {userTypes: [], groupIds: [], tagIds: [], memberIds: [], mode: 'AND'},
        })
    })

    it('sends nothing on a side the category does not take', () => {
        expect(budgetRequest(filled, null, {spending: true, income: false})).toMatchObject({spendingCents: 120000, incomeCents: 0})
    })

    it('opens a budget with its amounts and owners and sends the owners along', () => {
        const draft = budgetDraft(createFinanceBudget({spendingCents: 5000, incomeCents: 0}), null, YEAR, createAudience({memberIds: [5]}))

        expect(draft).toMatchObject({spending: '50,00', income: ''})
        expect(budgetRequest(draft, null).owners?.memberIds).toEqual([5])
    })

    it('opens a new part with the category, the account and the year of its budget', () => {
        expect(budgetDraft(null, createFinanceBudget({categoryId: 2, accountId: 7, year: 2027}), YEAR)).toMatchObject({categoryId: 2, accountId: 7, year: 2027})
        expect(budgetDraft(null, null, YEAR).year).toBe(YEAR)
    })
})

describe('budgetCategoryChoices', () => {
    const gear = createFinanceCategory({id: 2, name: 'Ausrüstung'})
    const boots = createFinanceCategory({id: 3, name: 'Stiefel', parentId: 2})
    const dues = createFinanceCategory({id: 1, name: 'Beiträge'})
    const old = createFinanceCategory({id: 5, name: 'Alt', archived: true})

    it('offers a part its budget\'s category and the ones below it', () => {
        const parent = createFinanceBudget({categoryId: 2})

        expect(budgetCategoryChoices([dues, gear, boots], parent, null)).toEqual([{id: 2, label: 'Ausrüstung'}, {id: 3, label: 'Ausrüstung / Stiefel'}])
    })

    it('offers any category in use, and keeps the current one even once archived', () => {
        expect(budgetCategoryChoices([dues, gear, old], null, null).map(choice => choice.id)).toEqual([1, 2])
        expect(budgetCategoryChoices([dues, gear, old], null, 5).map(choice => choice.id)).toEqual([1, 2, 5])
    })
})
