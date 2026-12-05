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
import {createBudgetView, createFinanceCategory} from '@/test/mocks/factories'
import BudgetTable from './BudgetTable.vue'

const GEAR = createFinanceCategory({id: 1, name: 'Ausrüstung'})
const DUES = createFinanceCategory({id: 2, name: 'Beiträge', direction: CategoryDirection.INCOME})

function table(view: BudgetView) {
    return mount(BudgetTable, {
        props: {nodes: [{view, parts: []}], categories: [GEAR, DUES], choices: {groups: [], tags: [], members: []}, today: '2026-06-15'},
        global: {plugins: [createI18n({legacy: false, locale: 'de-DE', messages: {'de-DE': deDE, en: {}}})]},
    })
}

function usage(view: BudgetView) {
    return table(view).find(`[data-testid="finance-budget-usage-${view.budget.id}"]`)
}

/** A running budget shows what its bookings used and what is left, and warns when it is overspent. */
describe('the use of a budget', () => {
    it('shows what is used and left of a running budget', () => {
        const shown = usage(createBudgetView({id: 3, categoryId: 1, amountCents: 100000}, {usedCents: 40000, leftCents: 60000}))

        expect(shown.text().replace(/\s/g, ' ')).toContain('verbraucht 400,00 €, übrig 600,00 €')
        expect(shown.classes()).not.toContain('text-error')
    })

    it('marks an overspent budget as a warning', () => {
        const shown = usage(createBudgetView({id: 4, categoryId: 1, amountCents: 100000}, {usedCents: 125000, leftCents: -25000}))

        expect(shown.text()).toContain('-250,00')
        expect(shown.classes()).toContain('text-error')
    })

    it('shows what came in for an income budget, without a warning once it is exceeded', () => {
        const shown = usage(createBudgetView({id: 5, categoryId: 2, amountCents: 100000}, {usedCents: 130000, leftCents: -30000}))

        expect(shown.text()).toContain('eingegangen')
        expect(shown.classes()).not.toContain('text-error')
    })

    it('leaves the use out where the reader may not see it', () => {
        expect(usage(createBudgetView({id: 7, categoryId: 1, accountId: 9}, {usedCents: null, leftCents: null})).exists()).toBe(false)
    })

    it('shows no use for a budget that does not run', () => {
        expect(usage(createBudgetView({id: 6, categoryId: 1}, {period: null, usedCents: 0, leftCents: 0})).exists()).toBe(false)
    })

    it('shows an income amount green with a plus and a spending amount red with a minus', () => {
        const income = table(createBudgetView({id: 6, categoryId: 2, amountCents: 50000})).get('[data-testid="finance-budget-amount-6"]')
        const spending = table(createBudgetView({id: 7, categoryId: 1, amountCents: 50000})).get('[data-testid="finance-budget-amount-7"]')

        expect(income.text()).toBe(`+500,00${'\u00a0'}€`)
        expect(income.classes()).toContain('text-success')
        expect(spending.text()).toBe(`-500,00${'\u00a0'}€`)
        expect(spending.classes()).toContain('text-error')
    })
})
