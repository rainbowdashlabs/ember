/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {beforeEach, describe, expect, it, vi} from 'vitest'
import {flushPromises, mount} from '@vue/test-utils'
import {createI18n} from 'vue-i18n'
import deDE from '@/i18n/de-DE'
import {ChangeAction, ChangeActorKind, ChangeSubject, type FinanceChange} from '@/api/generated/schema'
import DeletedBookings from './DeletedBookings.vue'

const api = vi.hoisted(() => ({
    listDeletedBookings: vi.fn(),
}))

vi.mock('@/api/financeChanges', () => api)

const i18n = () => createI18n({legacy: false, locale: 'de-DE', messages: {'de-DE': deDE, en: {}}})

function removal(parts: Partial<FinanceChange> = {}): FinanceChange {
    return {
        id: 7, accountId: 4, fundId: null, budgetId: null, subject: ChangeSubject.BOOKING, subjectId: 31, subjectMemberId: null,
        bookingYear: 2026, bookingNumber: 45, bookingReference: '2026-0045', action: ChangeAction.DELETED, actorKind: ChangeActorKind.MEMBER, actorName: 'Kurt Keeper',
        partnerName: '', label: '2026-0045, 120,00 €, Zeltlager', before: {number: 45, purpose: 'Zeltlager', amountCents: -12000},
        after: null, happenedAt: '2026-03-10T09:30:00Z', ...parts,
    }
}

function gaps(props: Partial<{fundId: number | null, version: unknown}> = {}) {
    return mount(DeletedBookings, {props: {accountId: 4, fundId: null, year: 2026, ...props}, global: {plugins: [i18n()]}})
}

/** The bookings removed in a year, as gaps under the booking table. */
describe('DeletedBookings', () => {
    beforeEach(() => {
        vi.clearAllMocks()
    })

    it('shows each removed booking with its number, who removed it and its old content', async () => {
        api.listDeletedBookings.mockResolvedValue([
            removal(),
            removal({id: 8, bookingNumber: 46, bookingReference: '2026-0046', actorKind: ChangeActorKind.PARTNER, actorName: 'Paula Partner', partnerName: 'Jugendfeuerwehr'}),
        ])
        const wrapper = gaps()
        await flushPromises()

        expect(api.listDeletedBookings).toHaveBeenCalledWith(4, 2026, null)
        const own = wrapper.get('[data-testid="finance-booking-gap-45"]').text()
        expect(own).toContain('2026-0045')
        expect(own).toContain('Kurt Keeper')
        expect(wrapper.get('[data-testid="finance-booking-gap-46"]').text()).toContain('gemeldet von Jugendfeuerwehr')
        await wrapper.get('[data-testid="finance-booking-gap-content-45-trigger"]').trigger('click')
        await flushPromises()
        expect(document.querySelector('[data-testid="finance-change-fields-BOOKING-DELETED-7"]')?.textContent).toContain('-120,00')
        wrapper.unmount()
    })

    it('reads the gaps again when the bookings were read again, and shows nothing without any', async () => {
        api.listDeletedBookings.mockResolvedValue([])
        const wrapper = gaps({version: 1})
        await flushPromises()

        await wrapper.setProps({version: 2})
        await flushPromises()

        expect(api.listDeletedBookings).toHaveBeenCalledTimes(2)
        expect(wrapper.find('[data-testid="finance-deleted-bookings"]').exists()).toBe(false)
    })
})
