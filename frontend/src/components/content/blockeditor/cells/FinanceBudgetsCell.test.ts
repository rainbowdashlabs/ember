/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {beforeEach, describe, expect, it, vi} from 'vitest'
import {flushPromises} from '@vue/test-utils'
import {mountSuspended} from '@nuxt/test-utils/runtime'
import {createBudgetSide} from '@/test/mocks/factories'
import FinanceBudgetsCell from './FinanceBudgetsCell.vue'

const api = vi.hoisted(() => ({listPublicFinanceBudgets: vi.fn()}))

vi.mock('@/api/publicPages', () => api)

async function shown(stationUid = 'station-a') {
    const view = await mountSuspended(FinanceBudgetsCell, {props: {config: {title: 'Unser Haushalt'}, stationUid}})
    await flushPromises()
    return view
}

/** The budget block on a public page shows the budgets of the station's current financial year, or a hint where there are none. */
describe('FinanceBudgetsCell', () => {
    beforeEach(() => vi.clearAllMocks())

    it('shows each budget with its use and an overspent one as a warning', async () => {
        api.listPublicFinanceBudgets.mockResolvedValue([
            {categoryName: 'Ausrüstung', name: 'Stiefel', spending: createBudgetSide(60000, {usedCents: 72000, leftCents: -12000}),
                income: createBudgetSide(0), yearStart: '2025-10-01', yearEnd: '2026-10-01'},
        ])

        const view = await shown()

        expect(api.listPublicFinanceBudgets).toHaveBeenCalledWith('station-a')
        expect(view.text()).toContain('Unser Haushalt')
        const budget = view.get('[data-testid="finance-budgets-cell-budget"]')
        expect(budget.text()).toContain('Ausrüstung, Stiefel')
        expect(budget.text()).toContain('30.09.2026')
        expect(budget.find('.text-error').exists()).toBe(true)
        expect(view.find('[data-testid="finance-budgets-cell-empty"]').exists()).toBe(false)
    })

    it('shows what an income budget took in, without a warning beyond its plan', async () => {
        api.listPublicFinanceBudgets.mockResolvedValue([
            {categoryName: 'Beiträge', name: '', spending: createBudgetSide(0), income: createBudgetSide(100000, {usedCents: 130000, leftCents: -30000}),
                yearStart: '2026-01-01', yearEnd: '2027-01-01'},
        ])

        const view = await shown()
        const usage = view.get('[data-testid="finance-budgets-cell-usage"]')

        expect(usage.text()).toContain('Einnahmen')
        expect(usage.find('.bg-success').exists()).toBe(true)
        expect(usage.find('.text-error').exists()).toBe(false)
        expect(view.get('[data-testid="finance-budgets-cell-budget"] .text-success').text()).toContain('+1.000,00')
    })

    it('shows the empty hint when the station shows no budgets', async () => {
        api.listPublicFinanceBudgets.mockResolvedValue([])

        const view = await shown()

        expect(view.get('[data-testid="finance-budgets-cell-empty"]').text()).toBe('Hier sind keine Budgets zu sehen.')
    })

    it('shows the empty hint when the budgets cannot be read', async () => {
        api.listPublicFinanceBudgets.mockRejectedValue(new Error('closed'))

        const view = await shown()

        expect(view.find('[data-testid="finance-budgets-cell-empty"]').exists()).toBe(true)
    })
})
