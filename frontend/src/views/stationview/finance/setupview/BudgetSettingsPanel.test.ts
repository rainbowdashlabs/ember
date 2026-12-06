/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {beforeEach, describe, expect, it, vi} from 'vitest'
import {flushPromises} from '@vue/test-utils'
import {mountSuspended} from '@nuxt/test-utils/runtime'
import {BudgetVisibility, type FinanceSettingsResponse} from '@/api/generated/schema'
import BudgetSettingsPanel from './BudgetSettingsPanel.vue'

const SETTINGS: FinanceSettingsResponse = {
    yearStartMonth: 1, currentYear: 2026, currentStart: '2026-01-01', currentEnd: '2027-01-01', budgetVisibility: BudgetVisibility.ACCOUNT_READERS, addressFieldIds: [],
}

const api = vi.hoisted(() => ({
    getFinanceSettings: vi.fn(),
    saveFinanceSettings: vi.fn(),
}))

vi.mock('@/api/finance', () => api)

/** How the station keeps its budgets, in the setup; the plan itself is kept on its own page. */
describe('BudgetSettingsPanel', () => {
    beforeEach(() => {
        vi.clearAllMocks()
        api.getFinanceSettings.mockResolvedValue(SETTINGS)
    })

    it('saves who sees the budgets, pointing out that the public block comes later', async () => {
        api.saveFinanceSettings.mockResolvedValue({...SETTINGS, budgetVisibility: BudgetVisibility.PUBLIC})
        const view = await mountSuspended(BudgetSettingsPanel)
        await flushPromises()
        await view.get('[data-testid="finance-budget-visibility"]').setValue(BudgetVisibility.PUBLIC)

        expect(view.find('[data-testid="finance-budget-public-hint"]').exists()).toBe(true)
        await view.get('[data-testid="finance-settings-save"]').trigger('click')
        await flushPromises()

        expect(api.saveFinanceSettings).toHaveBeenCalledWith({yearStartMonth: 1, budgetVisibility: BudgetVisibility.PUBLIC})
    })

    it('leads to the budget plan, where the budgets are kept', async () => {
        const view = await mountSuspended(BudgetSettingsPanel)
        await flushPromises()

        expect(view.get('[data-testid="finance-setup-to-budgets"]').attributes('href')).toBe('/station/finance/budgets')
        expect(view.find('[data-testid="finance-budget-create"]').exists()).toBe(false)
    })
})
