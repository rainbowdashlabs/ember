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
import {CategoryDirection, type BudgetView} from '@/api/generated/schema'
import {createBudgetSide, createBudgetView, createFinanceCategory} from '@/test/mocks/factories'
import BudgetTable from './BudgetTable.vue'

const NBSP = ' '
const GEAR = createFinanceCategory({id: 1, name: 'Ausrüstung'})
const DUES = createFinanceCategory({id: 2, name: 'Beiträge', direction: CategoryDirection.INCOME})
const CAMP = createFinanceCategory({id: 3, name: 'Zeltlager', direction: CategoryDirection.BOTH})

function table(view: BudgetView, totals?: {spending: number, income: number}) {
    return mount(BudgetTable, {
        props: {nodes: [{view, parts: []}], categories: [GEAR, DUES, CAMP], choices: {groups: [], tags: [], members: []}, totals},
        global: {plugins: [createI18n({legacy: false, locale: 'de-DE', messages: {'de-DE': deDE, en: {}}})]},
    })
}

function cell(view: BudgetView, testId: string) {
    return table(view).find(`[data-testid="${testId}"]`)
}

/** A budget shows per side a bar of what was spent and what came in, red where its spending is overspent. */
describe('the use of a budget', () => {
    it('shows what was spent of the spending planned as a bar', () => {
        const view = createBudgetView({id: 3, categoryId: 1, spendingCents: 100000}, {spending: createBudgetSide(100000, {usedCents: 40000, leftCents: 60000})})
        const shown = cell(view, 'finance-budget-usage-spending-3')

        expect(shown.get('[data-testid="finance-budget-usage-spending-3-amounts"]').text()).toBe(`400,00${NBSP}€ / 1.000,00${NBSP}€`)
        expect(shown.get('[role="progressbar"]').attributes('aria-valuenow')).toBe('40')
        expect(shown.find('.bg-error').exists()).toBe(false)
    })

    it('marks overspending red', () => {
        const view = createBudgetView({id: 4, categoryId: 1, spendingCents: 100000}, {spending: createBudgetSide(100000, {usedCents: 125000, leftCents: -25000})})
        const shown = cell(view, 'finance-budget-usage-spending-4')

        expect(shown.find('.bg-error').exists()).toBe(true)
        expect(shown.get('[data-testid="finance-budget-usage-spending-4-amounts"]').classes()).toContain('text-error')
    })

    it('shows what came in of the income expected, without a warning once it is exceeded', () => {
        const view = createBudgetView(
            {id: 5, categoryId: 2, spendingCents: 0, incomeCents: 100000},
            {income: createBudgetSide(100000, {usedCents: 130000, leftCents: -30000})},
        )
        const shown = cell(view, 'finance-budget-usage-income-5')

        expect(shown.text()).toContain('Einnahmen')
        expect(shown.find('.bg-success').exists()).toBe(true)
        expect(shown.find('.text-error').exists()).toBe(false)
        expect(cell(view, 'finance-budget-usage-spending-5').exists()).toBe(false)
    })

    it('shows the plan of parts the reader may not see as further parts', () => {
        const view = createBudgetView({id: 6, categoryId: 1, spendingCents: 100000}, {spending: createBudgetSide(100000, {otherPartsCents: 30000})})

        expect(cell(view, 'finance-budget-other-parts-spending-6').text()).toContain(`300,00${NBSP}€`)
        expect(cell(view, 'finance-budget-other-parts-income-6').exists()).toBe(false)
    })

    it('leaves the use out where the reader may not see it', () => {
        const view = createBudgetView({id: 7, categoryId: 1, accountId: 9}, {spending: createBudgetSide(10000, {usedCents: null, leftCents: null})})

        expect(cell(view, 'finance-budget-usage-spending-7').exists()).toBe(false)
    })
})

/** Spending shows red with a minus, income green with a plus, and their balance beside them. */
describe('the amounts of a budget', () => {
    it('shows a camp of 1.200 euros covered by 800 euros of contributions, leaving 400 euros to the station', () => {
        const view = createBudgetView({id: 6, categoryId: 3, spendingCents: 120000, incomeCents: 80000})

        expect(cell(view, 'finance-budget-amount-6-spending').text()).toBe(`-1.200,00${NBSP}€`)
        expect(cell(view, 'finance-budget-amount-6-spending').classes()).toContain('text-error')
        expect(cell(view, 'finance-budget-amount-6-income').text()).toBe(`+800,00${NBSP}€`)
        expect(cell(view, 'finance-budget-amount-6-income').classes()).toContain('text-success')
        expect(cell(view, 'finance-budget-amount-6-balance').text()).toBe(`-400,00${NBSP}€`)
        expect(cell(view, 'finance-budget-amount-6-balance').classes()).toContain('text-error')
    })

    it('leaves a side without an amount and the balance of a one-sided budget empty', () => {
        const view = createBudgetView({id: 8, categoryId: 2, spendingCents: 0, incomeCents: 50000})

        expect(cell(view, 'finance-budget-amount-8-spending').text()).toBe('')
        expect(cell(view, 'finance-budget-amount-8-balance').text()).toBe('')
    })

    it('sums the plan at the bottom', () => {
        const wrapper = table(createBudgetView({id: 9, categoryId: 1}), {spending: 300000, income: 450000})

        expect(wrapper.get('[data-testid="finance-budget-total-spending"]').text()).toBe(`-3.000,00${NBSP}€`)
        expect(wrapper.get('[data-testid="finance-budget-total-balance"]').text()).toBe(`+1.500,00${NBSP}€`)
    })

    it('leaves out a name that only repeats the category, and shows one that adds something', () => {
        expect(table(createBudgetView({id: 10, categoryId: 3, name: 'Zeltlager'})).find('[data-testid="finance-budget-name-10"]').exists()).toBe(false)
        expect(table(createBudgetView({id: 11, categoryId: 3, name: 'Pfingsten'})).get('[data-testid="finance-budget-name-11"]').text()).toBe('Pfingsten')
    })
})
