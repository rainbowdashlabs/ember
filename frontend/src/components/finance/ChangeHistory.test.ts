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
import ChangeHistory from './ChangeHistory.vue'

const api = vi.hoisted(() => ({
    listChangeHistory: vi.fn(),
}))

vi.mock('@/api/financeChanges', () => api)

const i18n = () => createI18n({legacy: false, locale: 'de-DE', messages: {'de-DE': deDE, en: {}}})

function change(parts: Partial<FinanceChange> = {}): FinanceChange {
    return {
        id: 1, accountId: 4, fundId: null, budgetId: null, subject: ChangeSubject.BOOKING, subjectId: 31, subjectMemberId: null,
        bookingYear: 2026, bookingNumber: 45, bookingReference: '2026-0045', action: ChangeAction.CHANGED, actorKind: ChangeActorKind.MEMBER, actorName: 'Kurt Keeper',
        partnerName: '', label: '2026-0045, 120,00 €, Zeltlager', before: {purpose: 'Zeltlager', amountCents: 12000},
        after: {purpose: 'Zeltlager Sommer', amountCents: 15000}, happenedAt: '2026-03-10T09:30:00Z', ...parts,
    }
}

function history() {
    return mount(ChangeHistory, {props: {subject: ChangeSubject.BOOKING, subjectId: 31}, global: {plugins: [i18n()]}})
}

/** The history of one thing behind its button. */
describe('ChangeHistory', () => {
    beforeEach(() => {
        vi.clearAllMocks()
    })

    it('reads the history only once it is opened and shows who changed which field', async () => {
        api.listChangeHistory.mockResolvedValue([change(), change({id: 2, action: ChangeAction.CREATED, before: null, after: null})])
        const wrapper = history()
        expect(api.listChangeHistory).not.toHaveBeenCalled()

        await wrapper.get('[data-testid="finance-history-BOOKING-31-trigger"]').trigger('click')
        await flushPromises()

        expect(api.listChangeHistory).toHaveBeenCalledWith(ChangeSubject.BOOKING, 31)
        const entry = document.querySelector('[data-testid="finance-history-entry-BOOKING-1"]')?.textContent ?? ''
        expect(entry).toContain('Kurt Keeper')
        expect(entry).toContain('Zeltlager Sommer')
        expect(entry).toContain('150,00')
        expect(document.querySelector('[data-testid="finance-change-fields-BOOKING-CREATED-2"]')).toBeNull()
        wrapper.unmount()
    })

    it('reads the history again when it is opened after a failed read', async () => {
        api.listChangeHistory.mockRejectedValueOnce(new Error('offline')).mockResolvedValueOnce([change()])
        const wrapper = history()
        const trigger = wrapper.get('[data-testid="finance-history-BOOKING-31-trigger"]')

        await trigger.trigger('click')
        await flushPromises()
        expect(document.body.textContent).toContain('Der Verlauf konnte nicht geladen werden.')
        await trigger.trigger('click')
        await trigger.trigger('click')
        await flushPromises()

        expect(api.listChangeHistory).toHaveBeenCalledTimes(2)
        expect(document.querySelector('[data-testid="finance-history-entry-BOOKING-1"]')).not.toBeNull()
        wrapper.unmount()
    })

    it('shows that there is no history yet', async () => {
        api.listChangeHistory.mockResolvedValue([])
        const wrapper = history()

        await wrapper.get('[data-testid="finance-history-BOOKING-31-trigger"]').trigger('click')
        await flushPromises()

        expect(document.body.textContent).toContain('Noch keine Änderungen.')
        wrapper.unmount()
    })
})
