/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {afterEach, beforeEach, describe, expect, it, vi} from 'vitest'
import {flushPromises, type VueWrapper} from '@vue/test-utils'
import {mountSuspended} from '@nuxt/test-utils/runtime'
import type {FinanceChange} from '@/api/generated/schema'
import AccountActivity from './AccountActivity.vue'

const api = vi.hoisted(() => ({
    listAccountActivity: vi.fn(),
}))

vi.mock('@/api/financeChanges', () => api)

function change(overrides: Partial<FinanceChange> = {}): FinanceChange {
    return {
        id: 1, accountId: 4, fundId: null, budgetId: null, subject: 'BOOKING', subjectId: 31, subjectMemberId: null, bookingYear: 2026,
        bookingNumber: 45, bookingReference: '2026-0045', action: 'CREATED', actorKind: 'MEMBER', actorName: 'Kurt Keeper', partnerName: '',
        label: '2026-0045, 120,00 €, Zeltlager', before: null, after: null, happenedAt: '2026-03-10T09:30:00Z',
        ...overrides,
    }
}

let view: VueWrapper | null = null

afterEach(() => {
    view?.unmount()
    view = null
})

/** The changes on an account, as the account page lists them. */
describe('AccountActivity', () => {
    beforeEach(() => {
        vi.clearAllMocks()
        api.listAccountActivity.mockResolvedValue([
            change(),
            change({id: 2, actorKind: 'PARTNER', actorName: 'Paula Partner', partnerName: 'Jugendfeuerwehr'}),
            change({id: 3, actorKind: 'SYSTEM', actorName: 'Jahresabschluss', subject: 'ACCOUNT', label: 'Giro'}),
        ])
    })

    it('names who made each change: a member, a partner station\'s person and the system', async () => {
        view = await mountSuspended(AccountActivity, {props: {accountId: 4}})
        await flushPromises()

        expect(api.listAccountActivity).toHaveBeenCalledWith(4, null)
        const member = view.get('[data-testid="finance-account-activity-BOOKING-CREATED-1"]').text()
        const partner = view.get('[data-testid="finance-account-activity-BOOKING-CREATED-2"]').text()
        const system = view.get('[data-testid="finance-account-activity-ACCOUNT-CREATED-3"]').text()
        expect(member).toContain('2026-0045, 120,00 €, Zeltlager')
        expect(member).toContain('Kurt Keeper')
        expect(partner).toContain('Paula Partner')
        expect(partner).toContain('Jugendfeuerwehr')
        expect(system).toContain('Giro')
        expect(system).not.toContain('Kurt Keeper')
        expect(system).not.toContain('Jugendfeuerwehr')
    })

    it('reads the changes again when another fund is chosen', async () => {
        view = await mountSuspended(AccountActivity, {props: {accountId: 4, fundId: null}})
        await flushPromises()

        await view.setProps({fundId: 7})
        await flushPromises()

        expect(api.listAccountActivity).toHaveBeenLastCalledWith(4, 7)
    })

    it('narrows the list to what partner stations did and shows the changed fields of an entry', async () => {
        api.listAccountActivity.mockResolvedValue([
            change({before: {purpose: 'Zeltlager'}, after: {purpose: 'Zeltlager Sommer'}, action: 'CHANGED'}),
            change({id: 2, actorKind: 'PARTNER', actorName: 'Paula Partner', partnerName: 'Jugendfeuerwehr'}),
            change({id: 3, subject: 'YEAR', subjectId: 2025, action: 'CLOSED', actorName: '', label: '2025', bookingYear: null, bookingNumber: null, bookingReference: null}),
        ])
        view = await mountSuspended(AccountActivity, {props: {accountId: 4}})
        await flushPromises()

        expect(view.get('[data-testid="finance-account-activity-YEAR-CLOSED-3"]').text()).toContain('2025')
        await view.get('[data-testid="finance-account-activity-details-BOOKING-1-trigger"]').trigger('click')
        await flushPromises()
        expect(document.querySelector('[data-testid="finance-change-fields-BOOKING-CHANGED-1"]')?.textContent).toContain('Zeltlager Sommer')
        await view.get('[data-testid="finance-account-activity-filter"]').setValue('PARTNERS')

        expect(view.find('[data-testid="finance-account-activity-BOOKING-CHANGED-1"]').exists()).toBe(false)
        expect(view.find('[data-testid="finance-account-activity-BOOKING-CREATED-2"]').exists()).toBe(true)
    })

    it('shows nothing while there is no change', async () => {
        api.listAccountActivity.mockResolvedValue([])
        view = await mountSuspended(AccountActivity, {props: {accountId: 4}})
        await flushPromises()

        expect(view.find('[data-testid="finance-account-activity"]').exists()).toBe(false)
    })
})
