/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {flushPromises, mount} from '@vue/test-utils'
import {beforeEach, describe, expect, it, vi} from 'vitest'
import {createI18n} from 'vue-i18n'
import type {EventBudgetChoice} from '@/api/generated/schema'
import ProcurementBudgetField from './ProcurementBudgetField.vue'
import {testOrder} from './testOrders'

const chooseBudget = vi.fn(async (_id: number, _budgetId: number | null) => testOrder())
const choices: EventBudgetChoice[] = [
    {budgetId: 7, name: 'Westen', categoryName: 'Ausrüstung', accountName: 'Girokonto', sharesCategory: false},
]
vi.mock('@/api', () => ({
    procurement: {
        listBudgetChoices: vi.fn(async () => choices),
        chooseBudget: (id: number, budgetId: number | null) => chooseBudget(id, budgetId),
    },
}))

const i18n = createI18n({legacy: false, locale: 'de-DE', missingWarn: false, fallbackWarn: false, messages: {'de-DE': {}, en: {}}})

async function field(entry = testOrder()) {
    const wrapper = mount(ProcurementBudgetField, {props: {entry, running: false}, global: {plugins: [i18n]}})
    await flushPromises()
    return wrapper
}

/** How an order is ordered against a budget. */
describe('ProcurementBudgetField', () => {
    beforeEach(() => chooseBudget.mockClear())

    it('offers the budgets the reader may choose and saves only a change', async () => {
        const wrapper = await field()
        const save = wrapper.find('[data-testid="procurement-budget-save"]')

        expect(wrapper.findAll('option').map(option => option.text())).toContain('Westen (Ausrüstung) · Girokonto')
        expect(save.attributes('disabled')).toBeDefined()
        await wrapper.find('select').setValue('7')
        await save.trigger('click')
        const [change] = wrapper.emitted('act')![0] as [() => Promise<unknown>]
        await change()
        expect(chooseBudget).toHaveBeenCalledWith(1, 7)
    })

    it('offers the budget chosen now by its name where it is no choice any more, such as one of a past year', async () => {
        const wrapper = await field(testOrder({budget: {readable: true, budgetId: 3, name: 'Altbestand', categoryName: 'Ausrüstung', year: 2025}}))

        expect((wrapper.find('select').element as HTMLSelectElement).value).toBe('3')
        expect(wrapper.findAll('option').map(option => option.text())).toContain('Altbestand (Ausrüstung)')
        expect(wrapper.find('[data-testid="procurement-budget-save"]').attributes('disabled')).toBeDefined()
    })

    it('keeps a budget the reader does not see until something else is picked, and none removes it', async () => {
        const wrapper = await field(testOrder({budget: {readable: false, budgetId: null, name: null, categoryName: null, year: null}}))

        expect((wrapper.find('select').element as HTMLSelectElement).value).toBe('keep')
        expect(wrapper.find('[data-testid="procurement-budget-save"]').attributes('disabled')).toBeDefined()
        await wrapper.find('select').setValue('')
        await wrapper.find('[data-testid="procurement-budget-save"]').trigger('click')
        const [change] = wrapper.emitted('act')![0] as [() => Promise<unknown>]
        await change()
        expect(chooseBudget).toHaveBeenCalledWith(1, null)
    })
})
