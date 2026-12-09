/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {afterEach, beforeEach, describe, expect, it, vi} from 'vitest'
import {flushPromises, type VueWrapper} from '@vue/test-utils'
import {mountSuspended} from '@nuxt/test-utils/runtime'
import type {EventBudget, EventBudgetChoice} from '@/api/generated/schema'
import {createBudgetSide, createBudgetView} from '@/test/mocks/factories'
import EventBudgetPanel from './EventBudgetPanel.vue'

const api = await vi.hoisted(async () => (await import('@/test/finance')).financeApiMock({
    getEventBudget: vi.fn(),
    listEventBudgetChoices: vi.fn(async (): Promise<EventBudgetChoice[]> => []),
    chooseEventBudget: vi.fn(),
}))

vi.mock('@/api/finance', () => api)

let view: VueWrapper | null = null

afterEach(() => {
    view?.unmount()
    view = null
})

beforeEach(() => {
    vi.clearAllMocks()
})

function budget(overrides: Partial<EventBudget> = {}): EventBudget {
    return {
        budget: createBudgetView(
            {id: 7, name: 'Sommer', accountId: 4, spendingCents: 120000, incomeCents: 80000},
            {accountName: 'Giro', spending: createBudgetSide(120000, {usedCents: 30000, leftCents: 90000}), income: createBudgetSide(80000, {usedCents: 0, leftCents: 80000})},
        ),
        categoryName: 'Zeltlager', linked: true, fromGroup: false, sharesCategory: false, mayChoose: false, ...overrides,
    }
}

async function panel(kind: 'event' | 'group' = 'event'): Promise<VueWrapper> {
    view = await mountSuspended(EventBudgetPanel, {
        props: {owner: {kind, id: 17}},
        global: {stubs: {Modal: {template: '<div><slot/></div>'}}},
    })
    await flushPromises()
    return view
}

/** The budget of an appointment: its plan and use as the reader sees them, and choosing it. */
describe('EventBudgetPanel', () => {
    it('shows the category, account, plan and use of the budget', async () => {
        api.getEventBudget.mockResolvedValue(budget())
        const wrapper = await panel()

        expect(wrapper.get('[data-testid="event-budget-category"]').text()).toBe('Zeltlager')
        expect(wrapper.get('[data-testid="event-budget-name"]').text()).toBe('Sommer')
        expect(wrapper.get('[data-testid="event-budget-account"]').text()).toBe('Giro')
        expect(wrapper.get('[data-testid="event-budget-planned-spending"]').text()).toContain('1.200,00')
        expect(wrapper.find('[data-testid="event-budget-usage-spending"]').exists()).toBe(true)
        expect(wrapper.find('[data-testid="event-budget-choose"]').exists()).toBe(false)
        expect(api.getEventBudget).toHaveBeenCalledWith({kind: 'event', id: 17})
    })

    it('withholds the use where the plan does, and marks the group budget and a shared category', async () => {
        const withheld = budget({fromGroup: true, sharesCategory: true})
        withheld.budget!.spending.usedCents = null
        withheld.budget!.income.usedCents = null
        api.getEventBudget.mockResolvedValue(withheld)
        const wrapper = await panel()

        expect(wrapper.find('[data-testid="event-budget-use-withheld"]').exists()).toBe(true)
        expect(wrapper.find('[data-testid="event-budget-usage-spending"]').exists()).toBe(false)
        expect(wrapper.find('[data-testid="event-budget-from-group"]').exists()).toBe(true)
        expect(wrapper.find('[data-testid="event-budget-shares"]').exists()).toBe(true)
    })

    it('shows nothing to a reader without a budget to see who may not choose one', async () => {
        api.getEventBudget.mockResolvedValue({budget: null, categoryName: null, linked: false, fromGroup: false, sharesCategory: false, mayChoose: false})
        const wrapper = await panel()

        expect(wrapper.find('[data-testid="event-budget-panel"]').exists()).toBe(false)
    })

    it('shows an editor that a budget they do not see is chosen, and lets them choose another', async () => {
        api.getEventBudget.mockResolvedValue({budget: null, categoryName: null, linked: true, fromGroup: false, sharesCategory: false, mayChoose: true})
        api.listEventBudgetChoices.mockResolvedValue([{budgetId: 7, name: 'Sommer', categoryName: 'Zeltlager', accountName: 'Giro', sharesCategory: true}])
        api.chooseEventBudget.mockResolvedValue(budget({mayChoose: true}))
        const wrapper = await panel('group')

        expect(wrapper.find('[data-testid="event-budget-hidden"]').exists()).toBe(true)
        await wrapper.get('[data-testid="event-budget-choose"]').trigger('click')
        await flushPromises()
        expect(api.listEventBudgetChoices).toHaveBeenCalledWith({kind: 'group', id: 17})
        await wrapper.get('[data-testid="event-budget-select"]').setValue('7')
        expect(wrapper.find('[data-testid="event-budget-shares-hint"]').exists()).toBe(true)
        await wrapper.get('[data-testid="event-budget-save"]').trigger('click')
        await flushPromises()

        expect(api.chooseEventBudget).toHaveBeenCalledWith({kind: 'group', id: 17}, 7)
        expect(wrapper.get('[data-testid="event-budget-category"]').text()).toBe('Zeltlager')
    })

    it('keeps a budget the editor does not see until they pick another, and saves nothing unchanged', async () => {
        api.getEventBudget.mockResolvedValue({budget: null, categoryName: null, linked: true, fromGroup: false, sharesCategory: false, mayChoose: true})
        api.listEventBudgetChoices.mockResolvedValue([{budgetId: 7, name: 'Sommer', categoryName: 'Zeltlager', accountName: 'Giro', sharesCategory: false}])
        const wrapper = await panel()

        await wrapper.get('[data-testid="event-budget-choose"]').trigger('click')
        await flushPromises()

        const select = wrapper.get('[data-testid="event-budget-select"]').element as HTMLSelectElement
        expect(select.options[select.selectedIndex]?.text).toBe('Gewähltes Budget behalten')
        expect(wrapper.get('[data-testid="event-budget-save"]').attributes('disabled')).toBeDefined()
        await wrapper.get('[data-testid="event-budget-save"]').trigger('click')
        await flushPromises()
        expect(api.chooseEventBudget).not.toHaveBeenCalled()
    })

    it('hands the loaded budget to the page', async () => {
        const loaded = budget()
        api.getEventBudget.mockResolvedValue(loaded)
        const onLoaded = vi.fn()
        view = await mountSuspended(EventBudgetPanel, {props: {owner: {kind: 'event', id: 17}, onLoaded}})
        await flushPromises()

        expect(onLoaded).toHaveBeenCalledWith(loaded)
    })

    it('offers no budget to an editor where none is chosen', async () => {
        api.getEventBudget.mockResolvedValue({budget: null, categoryName: null, linked: false, fromGroup: false, sharesCategory: false, mayChoose: true})
        const wrapper = await panel()

        expect(wrapper.get('[data-testid="event-budget-none"]').text()).toBe('Für diesen Termin ist kein Budget gewählt.')
        expect(wrapper.get('[data-testid="event-budget-choose"]').text()).toContain('Budget wählen')
    })
})
