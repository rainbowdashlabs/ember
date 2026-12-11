/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {afterEach, beforeEach, describe, expect, it, vi} from 'vitest'
import {flushPromises, type VueWrapper} from '@vue/test-utils'
import {mountSuspended} from '@nuxt/test-utils/runtime'
import {AccountAccess, CategoryDirection, type EventBudget, type FinanceDuesPlan} from '@/api/generated/schema'
import type {DuesPlanDraft} from '@/components/finance/dues'
import {emptyRestriction} from '@/components/input/restriction'
import {createFinanceAccount, createFinanceCategory, createFinanceDuesPlan} from '@/test/mocks/factories'
import EventFeeSection from './EventFeeSection.vue'
import {usePendingEventFee} from './usePendingEventFee'

const api = await vi.hoisted(async () => (await import('@/test/finance')).financeApiMock({
    listFunds: vi.fn(async () => []),
    listEventFees: vi.fn(async (_eventId: number, _date: string): Promise<FinanceDuesPlan[]> => []),
    listGroupFees: vi.fn(async (_eventGroupId: number): Promise<FinanceDuesPlan[]> => []),
    createEventFee: vi.fn(async () => ({})),
    createDuesPlan: vi.fn(),
    updateDuesPlan: vi.fn(async () => ({})),
    getEventBudget: vi.fn(async (): Promise<EventBudget | null> => null),
}))

vi.mock('@/api/finance', () => api)
vi.mock('@/api/memberGroups', () => ({listGroups: vi.fn(async () => [])}))

let view: VueWrapper | null = null

afterEach(() => {
    view?.unmount()
    view = null
})

async function section(props: Record<string, unknown>): Promise<VueWrapper> {
    view = await mountSuspended(EventFeeSection, {
        props: {eventId: null, date: '2027-07-10', eventName: 'Zeltlager', owner: null, ...props},
        global: {stubs: {Modal: {template: '<div><slot/></div>'}}},
    })
    await flushPromises()
    return view
}

function keepsBooks() {
    api.listReadableAccounts.mockResolvedValue([{account: createFinanceAccount({id: 3}), access: AccountAccess.BOOKKEEPER, fundId: null}])
    api.listCategories.mockResolvedValue([createFinanceCategory({id: 5, name: 'Zeltlager', direction: CategoryDirection.INCOME})])
}

/** Drafts a fee in the dialog and saves it: name from the appointment, the only account, a category and an amount. */
async function draftFee(wrapper: VueWrapper) {
    await wrapper.get('[data-testid="event-fee-section-ask"]').trigger('click')
    await wrapper.get('[data-testid="finance-dues-plan-category"]').setValue('5')
    await wrapper.get('[data-testid="finance-dues-plan-amount"]').setValue('40')
    await wrapper.get('[data-testid="finance-dues-plan-due"]').setValue('2027-07-01')
    await wrapper.get('[data-testid="finance-dues-plan-save"]').trigger('click')
    await flushPromises()
}

beforeEach(() => {
    vi.clearAllMocks()
    api.listReadableAccounts.mockResolvedValue([])
    api.listEventFees.mockResolvedValue([])
})

/** The fee as an appointment's or event group's editor sets it. */
describe('EventFeeSection', () => {
    it('shows nothing to a reader who keeps no books', async () => {
        const wrapper = await section({})

        expect(wrapper.find('[data-testid="event-fee-section"]').exists()).toBe(false)
    })

    it('starts a fee without a due date, which whoever asks it has to set', async () => {
        keepsBooks()
        const wrapper = await section({})

        await wrapper.get('[data-testid="event-fee-section-ask"]').trigger('click')
        await wrapper.get('[data-testid="finance-dues-plan-category"]').setValue('5')
        await wrapper.get('[data-testid="finance-dues-plan-amount"]').setValue('40')

        expect((wrapper.get('[data-testid="finance-dues-plan-due"]').element as HTMLInputElement).value).toBe('')
        expect(wrapper.get('[data-testid="finance-dues-plan-problem"]').text()).toBe('Wähle ein Fälligkeitsdatum.')
    })

    it('drafts a fee for an appointment not saved yet without asking it, and lets it go again', async () => {
        keepsBooks()
        const wrapper = await section({})

        await draftFee(wrapper)

        expect(api.createEventFee).not.toHaveBeenCalled()
        const pending = wrapper.emitted('update:pending')?.at(-1)?.[0] as DuesPlanDraft
        expect(pending).toMatchObject({name: 'Zeltlager', accountId: 3, categoryId: 5, amountCents: 4000})
        await wrapper.setProps({pending})
        expect(wrapper.get('[data-testid="event-fee-section-pending"]').text()).toContain('Zeltlager')
        expect(wrapper.find('[data-testid="event-fee-section-ask"]').exists()).toBe(false)

        await wrapper.get('[data-testid="event-fee-section-pending-remove"]').trigger('click')
        expect(wrapper.emitted('update:pending')?.at(-1)?.[0]).toBeNull()
    })

    it('lists the fees of a saved appointment with how many paid, changes one and asks another', async () => {
        keepsBooks()
        api.listEventFees.mockResolvedValue([createFinanceDuesPlan({id: 8, name: 'Zeltlager', accountId: 3, categoryId: 5, openCount: 2, paidCount: 3})])
        const wrapper = await section({eventId: 17, owner: {kind: 'event', id: 17}})

        expect(api.listEventFees).toHaveBeenCalledWith(17, '2027-07-10')
        expect(wrapper.get('[data-testid="event-fee-section-8"]').text()).toContain('3 von 5 bezahlt')
        await wrapper.get('[data-testid="event-fee-section-edit-8"]').trigger('click')
        await wrapper.get('[data-testid="finance-dues-plan-amount"]').setValue('45')
        await wrapper.get('[data-testid="finance-dues-plan-save"]').trigger('click')
        await flushPromises()
        expect(api.updateDuesPlan).toHaveBeenCalledWith(8, expect.objectContaining({amountCents: 4500}))

        await draftFee(wrapper)
        expect(api.createEventFee).toHaveBeenCalledWith(expect.objectContaining({eventId: 17, eventDate: '2027-07-10', amountCents: 4000}))
    })

    it('opens a drafted fee to change it and hands the changed draft back', async () => {
        keepsBooks()
        const wrapper = await section({})
        await draftFee(wrapper)
        await wrapper.setProps({pending: wrapper.emitted('update:pending')?.at(-1)?.[0]})

        await wrapper.get('[data-testid="event-fee-section-pending-edit"]').trigger('click')
        expect((wrapper.get('[data-testid="finance-dues-plan-name"]').element as HTMLInputElement).value).toBe('Zeltlager')
        await wrapper.get('[data-testid="finance-dues-plan-amount"]').setValue('55')
        await wrapper.get('[data-testid="finance-dues-plan-save"]').trigger('click')
        await flushPromises()

        expect(wrapper.emitted('update:pending')?.at(-1)?.[0]).toMatchObject({name: 'Zeltlager', categoryId: 5, amountCents: 5500})
        expect(api.createEventFee).not.toHaveBeenCalled()
    })

    it('lists the fees of an event group\'s parts with their part and still asks the group\'s own', async () => {
        keepsBooks()
        api.listEventFees.mockImplementation(async (eventId: number) =>
            (eventId === 18 ? [createFinanceDuesPlan({id: 9, name: 'Verpflegung', openCount: 1, paidCount: 0})] : []))
        const wrapper = await section({eventGroupId: 4, owner: {kind: 'group', id: 4}, group: true, others: [{eventId: 18, date: '2027-07-11', name: 'Tag 2'}]})

        expect(api.listGroupFees).toHaveBeenCalledWith(4)
        expect(api.listEventFees).toHaveBeenCalledWith(18, '2027-07-11')
        expect(wrapper.get('[data-testid="event-fee-section-9"]').text()).toContain('Tag 2')
        expect(wrapper.find('[data-testid="event-fee-section-ask"]').exists()).toBe(true)
    })

    it('asks no second fee of an event group that has one', async () => {
        keepsBooks()
        api.listGroupFees.mockResolvedValue([createFinanceDuesPlan({id: 11, name: 'Zeltlager'})])
        const wrapper = await section({eventGroupId: 4, owner: {kind: 'group', id: 4}, group: true})

        expect(wrapper.find('[data-testid="event-fee-section-11"]').exists()).toBe(true)
        expect(wrapper.find('[data-testid="event-fee-section-ask"]').exists()).toBe(false)
    })

    it('only points a series to the pages of its dates', async () => {
        keepsBooks()
        const wrapper = await section({eventId: 17, series: true})

        expect(wrapper.find('[data-testid="event-fee-section-series"]').exists()).toBe(true)
        expect(wrapper.find('[data-testid="event-fee-section-ask"]').exists()).toBe(false)
        expect(api.listEventFees).not.toHaveBeenCalled()
    })
})

/** A fee drafted before the appointment exists, asked once it does. */
describe('usePendingEventFee', () => {
    it('asks the draft once on the appointment and lets it go', async () => {
        const fee = usePendingEventFee()
        await fee.askOn({eventId: 17, eventDate: '2027-07-10'})
        expect(api.createEventFee).not.toHaveBeenCalled()

        fee.pending.value = {accountId: 3, categoryId: 5, name: 'Zeltlager', year: 2027, amountCents: 4000, dueOn: '2027-07-01', rates: [],
            payers: emptyRestriction(), membersRaise: false, fundId: null, partnerAccountId: null, requestedFrom: ''}
        await fee.askOn({eventId: 17, eventDate: '2027-07-10'})

        expect(api.createEventFee).toHaveBeenCalledWith(expect.objectContaining({eventId: 17, eventDate: '2027-07-10', accountId: 3, amountCents: 4000}))
        expect(fee.pending.value).toBeNull()
    })
})
