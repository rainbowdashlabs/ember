/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {beforeEach, describe, expect, it, vi} from 'vitest'
import {flushPromises} from '@vue/test-utils'
import {mountSuspended} from '@nuxt/test-utils/runtime'
import {BudgetVisibility, StationPermission} from '@/api/generated/schema'
import {createBudgetSide, createBudgetView, createFinanceCategory, createSessionInfo, createFinanceFund} from '@/test/mocks/factories'
import {sessionWriter} from '@/util/sessionState'
import BudgetsView from './BudgetsView.vue'

const api = await vi.hoisted(async () => (await import('@/test/finance')).financeApiMock({
    listFunds: vi.fn(async (accountId: number) => [createFinanceFund({accountId, name: 'Erster Topf'})]),
    listBudgets: vi.fn(),
    copyPreviousBudgetYear: vi.fn(async () => []),
    listAccountSetups: vi.fn(async () => []),
}))

vi.mock('@/api/finance', () => api)
const federation = vi.hoisted(() => ({listFederatedBudgets: vi.fn(async (): Promise<unknown[]> => [])}))

vi.mock('@/api/financeFederation', () => federation)
vi.mock('@/api/memberGroups', () => ({listGroups: vi.fn(async () => [])}))
vi.mock('@/api/userTags', () => ({listChoosableTags: vi.fn(async () => [])}))
vi.mock('@/api/stationMembers', () => ({listCompletions: vi.fn(async () => [])}))

/** The members' budget plan: what the station shows them, and what each budget lets them do. */
describe('BudgetsView', () => {
    beforeEach(() => {
        vi.clearAllMocks()
        sessionWriter().setInfo(null)
        api.listCategories.mockResolvedValue([createFinanceCategory({id: 1, name: 'Ausrüstung'})])
        api.getFinanceSettings.mockResolvedValue({
            yearStartMonth: 9, currentYear: 2026, currentStart: '2026-09-01', currentEnd: '2027-09-01', budgetVisibility: BudgetVisibility.MEMBERS, addressFieldIds: [],
        })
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
        expect(api.listAccountSetups).not.toHaveBeenCalled()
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

    it('opens on the financial year running today and shows that nothing is planned for it', async () => {
        api.listBudgets.mockResolvedValue([])

        const view = await mountSuspended(BudgetsView)
        await flushPromises()

        expect(api.listBudgets).toHaveBeenCalledWith(2026)
        expect(view.get('[data-testid="finance-budget-year-shown"]').text()).toBe('Geschäftsjahr 2026/27')
        expect(view.get('[data-testid="finance-budget-none"]').text()).toContain('Für 2026/27 ist kein Budget geplant.')
        expect(view.find('[data-testid="finance-budget-copy-year"]').exists()).toBe(false)
    })

    it('lets whoever sets up the finances start an empty year as a copy of the one before', async () => {
        sessionWriter().setInfo(createSessionInfo({permissions: [StationPermission.FINANCE_MANAGER]}))
        api.listBudgets.mockResolvedValue([])
        const view = await mountSuspended(BudgetsView)
        await flushPromises()

        await view.get('[data-testid="finance-budget-year-next"]').trigger('click')
        await flushPromises()
        expect(api.listBudgets).toHaveBeenLastCalledWith(2027)
        expect(view.get('[data-testid="finance-budget-copy-year-button"]').text()).toBe('Plan aus 2026/27 übernehmen')
        await view.get('[data-testid="finance-budget-copy-year-button"]').trigger('click')
        await flushPromises()

        expect(api.copyPreviousBudgetYear).toHaveBeenCalledWith(2027)
        expect(view.get('[data-testid="finance-budget-copy-year-empty"]').text()).toBe('2026/27 hat keine Budgets, der Plan beginnt leer.')
        sessionWriter().setInfo(null)
    })

    it('sets the plan against what happened at the switch to Soll-Ist', async () => {
        api.listBudgets.mockResolvedValue([createBudgetView({id: 7, categoryId: 1, spendingCents: 100000}, {
            spending: createBudgetSide(100000, {usedCents: 125000, leftCents: -25000}),
        })])
        const view = await mountSuspended(BudgetsView)
        await flushPromises()

        expect(view.find('[data-testid="finance-budget-deviation"]').exists()).toBe(false)
        await view.get('[data-testid="finance-budget-view"] button[role="switch"]').trigger('click')

        const deviation = view.get('[data-testid="finance-budget-deviation-7-spending-deviation"]')
        expect(deviation.text()).toBe('-250,00\u00a0€')
        expect(deviation.classes()).toContain('text-error')
        expect(view.find('[data-testid="finance-budget-7"]').exists()).toBe(false)
    })

    it('shows of a partner station only the budgets of the year shown', async () => {
        api.listBudgets.mockResolvedValue([])
        federation.listFederatedBudgets.mockResolvedValue([{
            stationUid: 'partner', stationName: 'Förderverein', categories: [createFinanceCategory({id: 1, name: 'Ausrüstung'})],
            budgets: [createBudgetView({id: 40, categoryId: 1, year: 2026}), createBudgetView({id: 41, categoryId: 1, year: 2025})],
        }])

        const view = await mountSuspended(BudgetsView)
        await flushPromises()

        const partner = view.get('[data-testid="finance-partner-budgets-partner"]')
        expect(partner.find('[data-testid="finance-budget-40"]').exists()).toBe(true)
        expect(partner.find('[data-testid="finance-budget-41"]').exists()).toBe(false)
        await view.get('[data-testid="finance-budget-view"] button[role="switch"]').trigger('click')
        expect(view.find('[data-testid="finance-partner-budgets-partner"]').exists()).toBe(false)
    })
})
