/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it} from 'vitest'
import {mount} from '@vue/test-utils'
import {createI18n} from 'vue-i18n'
import deDE from '@/i18n/de-DE'
import type {BudgetView} from '@/api/generated/schema'
import {createBudgetSide, createBudgetView, createFinanceCategory} from '@/test/mocks/factories'
import BudgetDeviationTable from './BudgetDeviationTable.vue'

function table(budgets: BudgetView[]) {
    return mount(BudgetDeviationTable, {
        props: {budgets, categories: [createFinanceCategory({id: 1, name: 'Ausrüstung'})], yearLabel: '2026'},
        global: {plugins: [createI18n({legacy: false, locale: 'de-DE', messages: {'de-DE': deDE, en: {}}})]},
    })
}

/** Planned and actual side by side: a withheld use shows the planned amount only, an untouched side and a deviation of zero stay empty. */
describe('BudgetDeviationTable', () => {
    it('shows Soll only where the use is withheld', () => {
        const view = table([createBudgetView({id: 1, categoryId: 1, spendingCents: 10000}, {spending: createBudgetSide(10000, {usedCents: null})})])

        expect(view.get('[data-testid="finance-budget-deviation-1-spending-planned"]').text()).toContain('100,00')
        expect(view.get('[data-testid="finance-budget-deviation-1-spending-actual"]').text()).toBe('')
        expect(view.get('[data-testid="finance-budget-deviation-1-spending-deviation"]').text()).toBe('')
    })

    it('leaves a side with nothing planned and nothing taken empty, and a deviation of zero blank', () => {
        const view = table([createBudgetView({id: 2, categoryId: 1, spendingCents: 10000}, {spending: createBudgetSide(10000, {usedCents: 10000})})])

        expect(view.find('[data-testid="finance-budget-deviation-2-income-planned"]').exists()).toBe(false)
        expect(view.get('[data-testid="finance-budget-deviation-2-spending-deviation"]').text()).toBe('')
    })

    it('marks parts with the blocks of the plan', () => {
        const frame = createBudgetView({id: 3, categoryId: 1})
        const part = createBudgetView({id: 4, categoryId: 1, parentId: 3})

        expect(table([frame, part]).findAll('[data-testid="finance-budget-deviation-4"] [data-testid="finance-budget-indent"]')).toHaveLength(1)
    })
})
