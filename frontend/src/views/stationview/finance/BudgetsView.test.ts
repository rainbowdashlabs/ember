/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {beforeEach, describe, expect, it, vi} from 'vitest'
import {flushPromises} from '@vue/test-utils'
import {mountSuspended} from '@nuxt/test-utils/runtime'
import {createBudgetView, createFinanceCategory} from '@/test/mocks/factories'
import BudgetsView from './BudgetsView.vue'

const api = vi.hoisted(() => ({
    listBudgets: vi.fn(),
    listCategories: vi.fn(),
    listReadableAccounts: vi.fn(async () => []),
}))

vi.mock('@/api/finance', () => api)
vi.mock('@/api/memberGroups', () => ({listGroups: vi.fn(async () => [])}))
vi.mock('@/api/userTags', () => ({listChoosableTags: vi.fn(async () => [])}))
vi.mock('@/api/stationMembers', () => ({listCompletions: vi.fn(async () => [])}))

/** The members' budget plan: what the station shows them, and what each budget lets them do. */
describe('BudgetsView', () => {
    beforeEach(() => {
        vi.clearAllMocks()
        api.listCategories.mockResolvedValue([createFinanceCategory({id: 1, name: 'Ausrüstung'})])
    })

    it('offers on each budget only what it lets the reader do', async () => {
        api.listBudgets.mockResolvedValue([
            createBudgetView({id: 4, categoryId: 1, accountId: 9}, {mayChange: false, maySplit: false}),
            createBudgetView({id: 5, categoryId: 1}, {mayChange: false, maySplit: true}),
            createBudgetView({id: 6, categoryId: 1, parentId: 5}, {mayChange: true, maySplit: true}),
        ])

        const view = await mountSuspended(BudgetsView)
        await flushPromises()

        expect(view.get('[data-testid="finance-budget-4"]').text()).toContain('Ausrüstung')
        expect(view.find('[data-testid="finance-budget-edit-4"]').exists()).toBe(false)
        expect(view.find('[data-testid="finance-budget-part-4"]').exists()).toBe(false)
        expect(view.find('[data-testid="finance-budget-edit-5"]').exists()).toBe(false)
        expect(view.find('[data-testid="finance-budget-part-5"]').exists()).toBe(true)
        expect(view.find('[data-testid="finance-budget-remove-6"]').exists()).toBe(true)
        expect(view.find('[data-testid="finance-budget-create"]').exists()).toBe(false)
    })

    it('puts the budgets the reader owns first, with what lies below them', async () => {
        api.listBudgets.mockResolvedValue([
            createBudgetView({id: 4, categoryId: 1}, {mayChange: false, maySplit: false}),
            createBudgetView({id: 5, categoryId: 1, parentId: 4, name: 'Jugend'}, {mayChange: false, maySplit: true}),
            createBudgetView({id: 6, categoryId: 1, parentId: 5, name: 'Zeltlager'}),
        ])

        const view = await mountSuspended(BudgetsView)
        await flushPromises()

        const owned = view.get('[data-testid="finance-budgets-owned"]')
        expect(owned.text()).toContain('Meine Budgets')
        expect(owned.find('[data-testid="finance-budget-5"]').exists()).toBe(true)
        expect(owned.find('[data-testid="finance-budget-6"]').exists()).toBe(true)
        expect(owned.find('[data-testid="finance-budget-4"]').exists()).toBe(false)
    })

    it('names an account the reader does not read by the name the budget carries', async () => {
        api.listBudgets.mockResolvedValue([createBudgetView({id: 4, categoryId: 1, accountId: 9}, {accountName: 'Konto Jugend', maySplit: false})])

        const view = await mountSuspended(BudgetsView)
        await flushPromises()

        expect(view.get('[data-testid="finance-budget-4"]').text()).toContain('Konto Jugend')
        expect(view.find('[data-testid="finance-budgets-owned"]').exists()).toBe(false)
    })

    it('shows that nothing is visible yet', async () => {
        api.listBudgets.mockResolvedValue([])

        const view = await mountSuspended(BudgetsView)
        await flushPromises()

        expect(view.text()).toContain('Hier ist noch kein Budget zu sehen.')
    })
})
