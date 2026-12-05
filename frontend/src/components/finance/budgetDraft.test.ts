/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it} from 'vitest'
import {BudgetInterval} from '@/api/generated/schema'
import {createAudience, createFinanceBudget, createFinanceCategory} from '@/test/mocks/factories'
import {budgetCategoryChoices, budgetDraft, budgetProblem, budgetRequest} from './budgetDraft'

const TODAY = '2026-06-15'
const filled = {...budgetDraft(null, null, TODAY), categoryId: 2, amount: '2.500,00', endsOn: '2026-12-31'}

describe('budgetProblem', () => {
    it('lets a complete one-time budget through', () => {
        expect(budgetProblem(filled)).toBeNull()
    })

    it('mirrors what the server refuses about the period', () => {
        expect(budgetProblem({...filled, startsOn: ''})).toBe('start')
        expect(budgetProblem({...filled, endsOn: ''})).toBe('useBy')
        expect(budgetProblem({...filled, endsOn: '2026-06-14'})).toBe('endBeforeStart')
        expect(budgetProblem({...filled, endsOn: TODAY})).toBeNull()
    })

    it('needs no end for a recurring budget, but refuses one before its start', () => {
        expect(budgetProblem({...filled, kind: 'REPEAT', endsOn: ''})).toBeNull()
        expect(budgetProblem({...filled, kind: 'REPEAT', endsOn: '2026-01-01'})).toBe('endBeforeStart')
    })

    it('needs a category and an amount it can read', () => {
        expect(budgetProblem({...filled, categoryId: null})).toBe('category')
        expect(budgetProblem({...filled, amount: '12,345'})).toBe('amount')
        expect(budgetProblem({...filled, amount: '-5'})).toBe('amount')
    })
})

describe('budgetRequest', () => {
    it('sends a recurring budget with its interval, in cents, and no empty name', () => {
        expect(budgetRequest({...filled, kind: 'REPEAT', interval: BudgetInterval.MONTHLY, endsOn: ''}, 4)).toEqual({
            categoryId: 2, accountId: null, parentId: 4, name: null, amountCents: 250000,
            startsOn: TODAY, endsOn: null, repeatInterval: BudgetInterval.MONTHLY,
            owners: {userTypes: [], groupIds: [], tagIds: [], memberIds: [], mode: 'AND'},
        })
    })

    it('opens a budget with its owners and sends them along', () => {
        const draft = budgetDraft(createFinanceBudget({endsOn: '2026-12-31'}), null, TODAY, createAudience({memberIds: [5]}))

        expect(budgetRequest(draft, null).owners?.memberIds).toEqual([5])
    })

    it('opens a new part with the category, the account and the end of its budget', () => {
        expect(budgetDraft(null, createFinanceBudget({categoryId: 2, accountId: 7}), TODAY)).toMatchObject({categoryId: 2, accountId: 7, startsOn: TODAY})
        expect(budgetDraft(null, createFinanceBudget({endsOn: '2026-12-31'}), TODAY).endsOn).toBe('2026-12-31')
        expect(budgetDraft(null, createFinanceBudget({endsOn: null}), TODAY).endsOn).toBe('')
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
