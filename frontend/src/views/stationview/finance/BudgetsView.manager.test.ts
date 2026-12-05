/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {afterEach, beforeEach, describe, expect, it, vi} from 'vitest'
import {flushPromises, type VueWrapper} from '@vue/test-utils'
import {mountSuspended} from '@nuxt/test-utils/runtime'
import ConfirmDeleteModal from '@/components/feedback/ConfirmDeleteModal.vue'
import {BudgetVisibility, StationPermission, CategoryDirection, type BudgetView, type FinanceSettingsResponse} from '@/api/generated/schema'
import {createFinanceBudget, createSessionInfo, createBudgetSide, createAccountSetup, createAudience, createBudgetView, createFinanceAccount, createFinanceCategory, createGroup} from '@/test/mocks/factories'
import {sessionWriter} from '@/util/sessionState'
import BudgetsView from './BudgetsView.vue'

const SETTINGS: FinanceSettingsResponse = {
    yearStartMonth: 1, currentYear: 2026, currentStart: '2026-01-01', currentEnd: '2027-01-01', budgetVisibility: BudgetVisibility.ACCOUNT_READERS,
}

const api = vi.hoisted(() => ({
    getFinanceSettings: vi.fn(),
    listBudgets: vi.fn(),
    listCategories: vi.fn(),
    listAccountSetups: vi.fn(),
    listReadableAccounts: vi.fn(async () => []),
    copyPreviousBudgetYear: vi.fn(async () => []),
    createBudget: vi.fn(async () => ({})),
    updateBudget: vi.fn(async () => ({})),
    removeBudget: vi.fn(async () => {}),
}))

vi.mock('@/api/finance', () => api)
const federation = vi.hoisted(() => ({
    listFederatedBudgets: vi.fn(async () => []),
    listSharePartners: vi.fn(async (): Promise<unknown[]> => []),
    listBudgetPartners: vi.fn(async () => []),
    giveBudget: vi.fn(async () => {}),
}))
vi.mock('@/api/financeFederation', () => federation)
const groups = vi.hoisted(() => ({listGroups: vi.fn(async (): Promise<unknown[]> => [])}))
vi.mock('@/api/memberGroups', () => groups)
vi.mock('@/api/userTags', () => ({listChoosableTags: vi.fn(async () => [])}))
vi.mock('@/api/stationMembers', () => ({listCompletions: vi.fn(async () => [])}))

const NBSP = ' '
const GEAR = createFinanceCategory({id: 2, name: 'Ausrüstung', direction: CategoryDirection.EXPENSE})
const BOOTS = createFinanceCategory({id: 3, name: 'Stiefel', parentId: 2})
const DUES = createFinanceCategory({id: 1, name: 'Beiträge', direction: CategoryDirection.INCOME})
const CASH = createAccountSetup({account: createFinanceAccount({id: 7, name: 'Kasse Jugend'})})

/** Stands in for the audience picker: pressing it names member 42 as the only owner. */
const OWNERS_STUB = {
    props: ['modelValue'],
    emits: ['update:modelValue'],
    template: `<button @click="$emit('update:modelValue', {...modelValue, memberIds: [42]})"/>`,
}

let wrapper: VueWrapper | null = null

afterEach(() => {
    wrapper?.unmount()
    wrapper = null
    sessionWriter().setInfo(null)
})

async function panel(budgets: BudgetView[], categories = [DUES, GEAR, BOOTS]): Promise<VueWrapper> {
    api.listBudgets.mockResolvedValue(budgets)
    api.listCategories.mockResolvedValue(categories)
    wrapper = await mountSuspended(BudgetsView, {global: {stubs: {Modal: {template: '<div><slot/></div>'}}}})
    await flushPromises()
    return wrapper
}

const FRAME = createBudgetView(
    {id: 1, categoryId: 2, spendingCents: 250000, accountId: 7},
    {spending: createBudgetSide(250000, {reservedCents: 60000, freeCents: 190000, leftCents: 190000}), accountName: 'Kasse Jugend'},
)
const PART = createBudgetView({id: 2, categoryId: 3, spendingCents: 60000, parentId: 1, accountId: 7}, {accountName: 'Kasse Jugend'})

beforeEach(() => {
    vi.clearAllMocks()
    api.getFinanceSettings.mockResolvedValue(SETTINGS)
    api.listAccountSetups.mockResolvedValue([CASH])
    sessionWriter().setInfo(createSessionInfo({permissions: [StationPermission.FINANCE_MANAGER]}))
})

/** The budget plan as a finance manager keeps it: every budget of a year, its parts, its owners and new budgets. */
describe('the budget plan kept by a finance manager', () => {
    it('shows a budget with its part indented below it and what the part takes', async () => {
        const view = await panel([FRAME, PART])

        expect(view.get('[data-testid="finance-budget-split-spending-1"]').text()).toBe(`Ausgaben verteilt 600,00${NBSP}€, frei 1.900,00${NBSP}€`)
        expect(view.get('[data-testid="finance-budget-split-spending-1"]').classes()).not.toContain('text-error')
        expect(view.find('[data-testid="finance-budget-split-income-1"]').exists()).toBe(false)
        expect(view.find('[data-testid="finance-budget-1"] + [data-testid="finance-budget-2"]').exists()).toBe(true)
        expect(view.find('[data-testid="finance-budget-2"] .border-l-2').exists()).toBe(true)
        expect(view.find('[data-testid="finance-budget-1"] .border-l-2').exists()).toBe(false)
        expect(view.get('[data-testid="finance-budget-total-spending"]').text()).toBe(`-2.500,00${NBSP}€`)
        expect(api.listBudgets).toHaveBeenCalledWith(2026)
    })

    it('warns where the parts take more than the budget holds', async () => {
        const view = await panel([{...FRAME, spending: createBudgetSide(250000, {reservedCents: 310000, freeCents: -60000})}, PART])

        expect(view.get('[data-testid="finance-budget-split-spending-1"]').classes()).toContain('text-error')
    })

    it('splits a part off a budget, keeping its account and offering its category and the ones below', async () => {
        const view = await panel([FRAME])
        await view.get('[data-testid="finance-budget-part-1"]').trigger('click')

        const categories = view.get('[data-testid="finance-budget-category"]').findAll('option').map(option => option.text())
        expect(categories).toEqual(['Kategorie wählen', 'Ausrüstung', 'Ausrüstung / Stiefel'])
        expect(view.get('[data-testid="finance-budget-account"]').attributes('disabled')).toBeDefined()

        expect(view.get('[data-testid="finance-budget-year"]').attributes('disabled')).toBeDefined()
        await view.get('[data-testid="finance-budget-category"]').setValue('3')
        await view.get('[data-testid="finance-budget-spending"]').setValue('600')
        await view.get('[data-testid="finance-budget-submit"]').trigger('click')
        await flushPromises()

        expect(api.createBudget).toHaveBeenCalledWith(expect.objectContaining({
            categoryId: 3, accountId: 7, parentId: 1, year: 2026, spendingCents: 60000, incomeCents: 0,
            owners: expect.objectContaining({memberIds: []}),
        }))
        expect(api.listBudgets).toHaveBeenCalledTimes(2)
        expect(api.listAccountSetups).toHaveBeenCalled()
    })

    it('warns before a part would set aside more than its budget holds, and still saves it', async () => {
        const view = await panel([FRAME, PART])
        await view.get('[data-testid="finance-budget-part-1"]').trigger('click')
        await view.get('[data-testid="finance-budget-category"]').setValue('2')
        await view.get('[data-testid="finance-budget-spending"]').setValue('1.900')

        expect(view.find('[data-testid="finance-budget-overdrawn"]').exists()).toBe(false)
        await view.get('[data-testid="finance-budget-spending"]').setValue('2.000')
        expect(view.get('[data-testid="finance-budget-overdrawn"]').text()).toBe('Die Teile legen mehr beiseite, als das Budget hält.')

        await view.get('[data-testid="finance-budget-submit"]').trigger('click')
        await flushPromises()
        expect(api.createBudget).toHaveBeenCalled()
    })

    it('asks before deleting a budget with its parts', async () => {
        const view = await panel([FRAME, PART])
        await view.get('[data-testid="finance-budget-remove-1"]').trigger('click')

        expect(api.removeBudget).not.toHaveBeenCalled()
        expect(view.findComponent(ConfirmDeleteModal).props('message')).toContain('Alle Teile, die davon abgespalten sind, werden mitgelöscht')
        await view.findComponent(ConfirmDeleteModal).vm.$emit('confirm')
        await flushPromises()

        expect(api.removeBudget).toHaveBeenCalledWith(1)
    })

    it('plans a budget on any account of the station and gives it to a partner station', async () => {
        federation.listSharePartners.mockResolvedValue([{partnerId: 5, name: 'Förderverein', stationUid: 'partner'}])
        api.createBudget.mockResolvedValue(createFinanceBudget({id: 30}) as never)
        const view = await panel([])
        await view.get('[data-testid="finance-budget-create"]').trigger('click')
        await flushPromises()

        const accounts = view.get('[data-testid="finance-budget-account"]').findAll('option').map(option => option.text())
        expect(accounts).toContain('Kasse Jugend')
        await view.get('[data-testid="finance-budget-category"]').setValue('2')
        await view.get('[data-testid="finance-budget-spending"]').setValue('500')
        await view.get('[data-testid="finance-budget-partner-5"]').setValue(true)
        await view.get('[data-testid="finance-budget-submit"]').trigger('click')
        await flushPromises()

        expect(federation.giveBudget).toHaveBeenCalledWith(30, [5])
    })

    it('steps to another financial year and reads its budgets', async () => {
        const view = await panel([FRAME])
        await view.get('[data-testid="finance-budget-year-next"]').trigger('click')
        await flushPromises()

        expect(api.listBudgets).toHaveBeenLastCalledWith(2027)
        expect(view.get('[data-testid="finance-budget-year-shown"]').text()).toBe('Geschäftsjahr 2027')
    })

    it('shows the station what it carries itself as the amounts are typed, and offers only the sides a category takes', async () => {
        const camp = createFinanceCategory({id: 4, name: 'Zeltlager', direction: CategoryDirection.BOTH})
        const view = await panel([], [DUES, GEAR, camp])
        await view.get('[data-testid="finance-budget-create"]').trigger('click')

        await view.get('[data-testid="finance-budget-category"]').setValue('2')
        expect(view.get('[data-testid="finance-budget-income"]').attributes('disabled')).toBeDefined()
        await view.get('[data-testid="finance-budget-category"]').setValue('4')
        await view.get('[data-testid="finance-budget-spending"]').setValue('1.200')
        await view.get('[data-testid="finance-budget-income"]').setValue('800')

        expect(view.get('[data-testid="finance-budget-balance"]').text()).toBe(`Eigenanteil der Wache: 400,00${NBSP}€`)
    })

    it('sends the owners picked for a budget and shows them on its row', async () => {
        const owned = createBudgetView({id: 1, categoryId: 2, spendingCents: 250000}, {owners: createAudience({groupIds: [3]})})
        groups.listGroups.mockResolvedValue([createGroup({id: 3, name: 'Vorstand'})])
        api.listBudgets.mockResolvedValue([owned])
        api.listCategories.mockResolvedValue([DUES, GEAR, BOOTS])
        wrapper = await mountSuspended(BudgetsView, {
            global: {stubs: {Modal: {template: '<div><slot/></div>'}, RestrictionPicker: OWNERS_STUB}},
        })
        await flushPromises()

        expect(wrapper.get('[data-testid="finance-budget-owners-1"]').text()).toBe('Verantwortlich: Vorstand')
        await wrapper.get('[data-testid="finance-budget-edit-1"]').trigger('click')
        await wrapper.get('button[data-testid="finance-budget-owners"]').trigger('click')
        await wrapper.get('[data-testid="finance-budget-submit"]').trigger('click')
        await flushPromises()

        expect(api.updateBudget).toHaveBeenCalledWith(1, expect.objectContaining({owners: expect.objectContaining({memberIds: [42]})}))
    })
})
