/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {afterEach, beforeEach, describe, expect, it, vi} from 'vitest'
import {flushPromises, type VueWrapper} from '@vue/test-utils'
import {mountSuspended} from '@nuxt/test-utils/runtime'
import {AccountAccess, CategoryDirection, type EventBudget, type FinanceOwnDues} from '@/api/generated/schema'
import {createBudgetView, createFinanceAccount, createFinanceCategory, createFinanceDuesEntry, createFinanceDuesPlan} from '@/test/mocks/factories'
import EventFeePanel from './EventFeePanel.vue'

const api = await vi.hoisted(async () => (await import('@/test/finance')).financeApiMock({
    listFunds: vi.fn(async () => []),
    listEventFees: vi.fn(),
    listOwnDues: vi.fn(async (): Promise<FinanceOwnDues[]> => []),
    createEventFee: vi.fn(),
    createDuesPlan: vi.fn(),
    updateDuesPlan: vi.fn(),
    setOwnDuesAmount: vi.fn(),
    changeDuesAmount: vi.fn(),
    ownDuesPaymentCodePath: (id: number) => `/finance/dues/entries/${id}/payment-code`,
    getPaymentCode: vi.fn(),
    getEventBudget: vi.fn(async (): Promise<EventBudget | null> => null),
}))

vi.mock('@/api/finance', () => api)
vi.mock('@/api/memberGroups', () => ({listGroups: vi.fn(async () => [])}))

let view: VueWrapper | null = null

afterEach(() => {
    view?.unmount()
    view = null
})

function own(eventId: number | null, date: string | null, id: number): FinanceOwnDues {
    return {
        entry: createFinanceDuesEntry({id, planName: `Plan ${id}`, sourceEventId: eventId, sourceEventDate: date}),
        payee: 'Förderverein', iban: 'DE89370400440532013000', bic: null, purpose: 'B7K3F9Q Zeltlager', minimumCents: 4000, mayRaise: false, ward: false, invoice: null,
    }
}

async function panel(canAsk: boolean): Promise<VueWrapper> {
    view = await mountSuspended(EventFeePanel, {
        props: {eventId: 17, date: '2027-07-10', eventName: 'Zeltlager', canAsk},
        global: {stubs: {Modal: {template: '<div><slot/></div>'}}},
    })
    await flushPromises()
    return view
}

beforeEach(() => {
    vi.clearAllMocks()
    api.listEventFees.mockResolvedValue([])
    api.listOwnDues.mockResolvedValue([])
    api.listReadableAccounts.mockResolvedValue([])
    api.getEventBudget.mockResolvedValue(null)
})

/** The fee of an appointment date: the reader's own fee, the requests with how many paid, and asking a fee. */
describe('EventFeePanel', () => {
    it('shows only the own fees of this date, and the requests with how many of those still owing paid', async () => {
        api.listOwnDues.mockResolvedValue([own(17, '2027-07-10', 1), own(17, '2027-07-17', 2), own(null, null, 3)])
        api.listEventFees.mockResolvedValue([createFinanceDuesPlan({id: 8, name: 'Zeltlager', entryCount: 7, openCount: 2, paidCount: 3})])
        const wrapper = await panel(false)

        expect(wrapper.find('[data-testid="finance-own-dues-1"]').exists()).toBe(true)
        expect(wrapper.find('[data-testid="finance-own-dues-2"]').exists()).toBe(false)
        expect(wrapper.find('[data-testid="finance-own-dues-3"]').exists()).toBe(false)
        expect(wrapper.get('[data-testid="event-fee-8"]').text()).toContain('3 von 5 bezahlt')
        expect(wrapper.find('[data-testid="event-fee-ask"]').exists()).toBe(false)
        expect(api.listEventFees).toHaveBeenCalledWith(17, '2027-07-10')
    })

    it('marks a request not asked yet with the day it will be', async () => {
        api.listEventFees.mockResolvedValue([createFinanceDuesPlan({id: 8, name: 'Zeltlager', requestedFrom: '2999-05-01'})])
        const wrapper = await panel(false)

        expect(wrapper.get('[data-testid="event-fee-not-asked-8"]').text()).toBe('Noch nicht verlangt, ab 01.05.2999')
    })

    it('shows nothing to a member without a fee who cannot ask one', async () => {
        const wrapper = await panel(true)

        expect(wrapper.find('[data-testid="finance-own-dues"]').exists()).toBe(false)
        expect(wrapper.find('[data-testid="event-fee-panel"]').exists()).toBe(false)
    })

    it('asks a fee for the date with the account kept, without choosing payers', async () => {
        api.listReadableAccounts.mockResolvedValue([{account: createFinanceAccount({id: 3}), access: AccountAccess.BOOKKEEPER, fundId: null}])
        const wrapper = await panel(true)

        await wrapper.get('[data-testid="event-fee-ask"]').trigger('click')

        expect(wrapper.find('[data-testid="finance-dues-plan-event-payers"]').exists()).toBe(true)
        expect(wrapper.find('[data-testid="finance-dues-plan-payers"]').exists()).toBe(false)
        expect((wrapper.get('[data-testid="finance-dues-plan-name"]').element as HTMLInputElement).value).toBe('Zeltlager')
    })

    it('starts a fee on the account and category of the budget the appointment spends', async () => {
        api.listReadableAccounts.mockResolvedValue([
            {account: createFinanceAccount({id: 3, name: 'Kasse'}), access: AccountAccess.BOOKKEEPER, fundId: null},
            {account: createFinanceAccount({id: 4, name: 'Giro'}), access: AccountAccess.BOOKKEEPER, fundId: null},
        ])
        api.listCategories.mockResolvedValue([createFinanceCategory({id: 5, name: 'Zeltlager', direction: CategoryDirection.BOTH})])
        api.getEventBudget.mockResolvedValue({
            budget: createBudgetView({accountId: 4, fundId: 9, categoryId: 5}), categoryName: 'Zeltlager', linked: true, fromGroup: false,
            sharesCategory: false, mayChoose: true,
        })
        const wrapper = await panel(true)

        await wrapper.get('[data-testid="event-fee-ask"]').trigger('click')
        await flushPromises()

        expect((wrapper.get('[data-testid="finance-dues-plan-account"]').element as HTMLSelectElement).value).toBe('4')
        expect((wrapper.get('[data-testid="finance-dues-plan-category"]').element as HTMLSelectElement).value).toBe('5')
        expect(api.getEventBudget).toHaveBeenCalledWith({kind: 'event', id: 17})
    })
})
