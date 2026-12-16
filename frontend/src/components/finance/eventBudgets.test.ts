/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it} from 'vitest'
import {CategoryDirection, type EventBudget} from '@/api/generated/schema'
import {createBudgetView, createFinanceAccount, createFinanceCategory, createFinanceFund, createFinanceReimbursement} from '@/test/mocks/factories'
import {eventBudgetLabel, feeDefaultsOf} from './eventBudgets'
import {approvalCategoryOf, budgetCounts} from './reimbursementBudget'

const t = (key: string) => key

function spent(budget: Parameters<typeof createBudgetView>[0]): EventBudget {
    return {budget: createBudgetView(budget), categoryName: 'Zeltlager', linked: true, fromGroup: false, sharesCategory: false, mayChoose: false}
}

/** The defaults an appointment's budget gives its fees and the reimbursements spent for it. */
describe('event budgets', () => {
    it('names a choice by its own name and category, and the whole organisation where it has no account', () => {
        expect(eventBudgetLabel({budgetId: 1, name: '', categoryName: 'Zeltlager', accountName: 'Giro', sharesCategory: false}, t)).toBe('Zeltlager · Giro')
        expect(eventBudgetLabel({budgetId: 1, name: 'Sommer', categoryName: 'Zeltlager', accountName: null, sharesCategory: false}, t))
            .toBe('Sommer (Zeltlager) · finance.budgets.event.stationWide')
    })

    it('starts a fee on the budget account and fund the reader keeps, with its category only where it takes income', () => {
        const both = createFinanceCategory({id: 5, direction: CategoryDirection.BOTH})
        const expense = createFinanceCategory({id: 6, direction: CategoryDirection.EXPENSE})
        const giro = createFinanceAccount({id: 4})
        const fund = createFinanceFund({id: 9, accountId: 4})

        expect(feeDefaultsOf(spent({accountId: 4, fundId: 9, categoryId: 5}), [giro], [fund], [both]))
            .toEqual({accountId: 4, fundId: 9, partnerAccountId: null, categoryId: 5})
        expect(feeDefaultsOf(spent({accountId: 4, fundId: 9, categoryId: 6}), [giro], [fund], [expense]))
            .toEqual({accountId: 4, fundId: 9, partnerAccountId: null})
        expect(feeDefaultsOf(spent({accountId: 4, categoryId: 5}), [createFinanceAccount({id: 3})], [], [both])).toEqual({})
        expect(feeDefaultsOf(spent({accountId: null, categoryId: 5}), [giro], [], [both])).toEqual({})
        expect(feeDefaultsOf(null, [giro], [], [both])).toEqual({})
    })

    it('leaves out an archived account, and a fund the reader does not keep or that is archived', () => {
        const both = createFinanceCategory({id: 5, direction: CategoryDirection.BOTH})
        const budget = spent({accountId: 4, fundId: 9, categoryId: 5})

        expect(feeDefaultsOf(budget, [createFinanceAccount({id: 4, archived: true})], [createFinanceFund({id: 9, accountId: 4})], [both])).toEqual({})
        expect(feeDefaultsOf(budget, [createFinanceAccount({id: 4})], [], [both]))
            .toEqual({accountId: 4, partnerAccountId: null, categoryId: 5})
        expect(feeDefaultsOf(budget, [createFinanceAccount({id: 4})], [createFinanceFund({id: 9, accountId: 4, archived: true})], [both]))
            .toEqual({accountId: 4, partnerAccountId: null, categoryId: 5})
        expect(feeDefaultsOf(budget, [createFinanceAccount({id: 4})], [createFinanceFund({id: 9, accountId: 4})], [createFinanceCategory({id: 5, direction: CategoryDirection.BOTH, archived: true})]))
            .toEqual({accountId: 4, fundId: 9, partnerAccountId: null})
    })

    it('counts money on the budget account and fund, and on any for a budget of the whole organisation', () => {
        const kept = {budgetId: 1, name: 'Lager', accountId: 4, fundId: 9, categoryId: 5}

        expect(budgetCounts(kept, 4, 9)).toBe(true)
        expect(budgetCounts(kept, 4, 10)).toBe(false)
        expect(budgetCounts(kept, 3, 9)).toBe(false)
        expect(budgetCounts({...kept, fundId: null}, 4, 10)).toBe(true)
        expect(budgetCounts({...kept, accountId: null, fundId: null}, 3, null)).toBe(true)
    })

    it('presets the budget category on approval only on an own account and fund the budget counts', () => {
        const hint = {budgetId: 1, name: 'Lager', accountId: 4, fundId: 9, categoryId: 5}
        const assigned = createFinanceReimbursement({accountId: 4, fundId: 9, budgetHint: hint})

        expect(approvalCategoryOf(assigned, 9, [5, 6])).toBe(5)
        expect(approvalCategoryOf(assigned, 10, [5, 6])).toBeNull()
        expect(approvalCategoryOf(assigned, 9, [6])).toBeNull()
        expect(approvalCategoryOf(createFinanceReimbursement({accountId: 4, fundId: 9}), 9, [5])).toBeNull()
        expect(approvalCategoryOf(createFinanceReimbursement({accountId: null, partnerAccountId: 2, budgetHint: hint}), 9, [5])).toBeNull()
        expect(approvalCategoryOf(createFinanceReimbursement({accountId: 4, fundId: 9, budgetHint: {...hint, budgetId: null, name: null, categoryId: null}}), 9, [5]))
            .toBeNull()
    })
})
