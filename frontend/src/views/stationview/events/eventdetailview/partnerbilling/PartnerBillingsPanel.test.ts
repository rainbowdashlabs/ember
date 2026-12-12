/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {afterEach, beforeEach, describe, expect, it, vi} from 'vitest'
import {flushPromises, type VueWrapper} from '@vue/test-utils'
import {mountFinancePage} from '@/test/finance'
import {PartnerSignUpState, type PartnerBilling} from '@/api/generated/schema'
import {createFinanceDuesPlan} from '@/test/mocks/factories'
import PartnerBillingsPanel from './PartnerBillingsPanel.vue'

const api = await vi.hoisted(async () => (await import('@/test/finance')).financeApiMock({
    issueCollectiveInvoice: vi.fn(async () => ({})),
}))

vi.mock('@/api/finance', () => api)
vi.mock('@/api/documentTemplates', () => ({financeTemplatesInUse: vi.fn(async () => [{kind: 'INVOICE', id: 1, name: 'Rechnung'}])}))

const PLAN = createFinanceDuesPlan({id: 7, name: 'Zeltlager', amountCents: 4000})

function billing(parts: Partial<PartnerBilling>): PartnerBilling {
    return {
        planId: 7, planName: 'Zeltlager', partnerId: 3, partnerName: 'Feuerwehr Nachbarort', keepsBooks: false, mayBill: false,
        signUps: [
            {registrationId: 11, name: 'Lena Nachbar', state: PartnerSignUpState.UNBILLED, invoiceId: null},
            {registrationId: 12, name: 'Teilnehmer der Feuerwehr Nachbarort', state: PartnerSignUpState.OPEN, invoiceId: 90},
            {registrationId: 13, name: 'Tom Weg', state: PartnerSignUpState.WITHDRAWN, invoiceId: 90},
        ],
        ...parts,
    }
}

let view: VueWrapper | null = null

afterEach(() => {
    view?.unmount()
    view = null
})

beforeEach(() => vi.clearAllMocks())

/** The partner sign-ups of a date: states for organisers, a collective invoice for the bookkeepers of the fee. */
describe('PartnerBillingsPanel', () => {
    it('shows an organiser where each partner sign-up stands, without billing or invoice links', async () => {
        api.listPartnerBillings.mockResolvedValue([billing({})])
        view = await mountFinancePage(PartnerBillingsPanel, {props: {eventId: 4, date: '2047-09-20', plans: []}})

        const group = view.get('[data-testid="partner-billing-7-3"]')
        expect(group.text()).toContain('Zeltlager · Feuerwehr Nachbarort')
        expect(group.text()).toContain('Nicht abgerechnet')
        expect(group.text()).toContain('Sammelrechnung offen')
        expect(group.text()).toContain('Abgerechnet, abgemeldet')
        expect(view.find('[data-testid="partner-billing-bill-7-3"]').exists()).toBe(false)
        expect(group.text()).not.toContain('Rechnung\n')
        expect(view.findAll('a').length).toBe(0)
    })

    it('lets a bookkeeper of the fee bill the unbilled sign-ups at the fee\'s amount', async () => {
        api.listPartnerBillings.mockResolvedValue([billing({keepsBooks: true, mayBill: true})])
        view = await mountFinancePage(PartnerBillingsPanel, {props: {eventId: 4, date: '2047-09-20', plans: [PLAN]}})

        await view.get('[data-testid="partner-billing-bill-7-3"]').trigger('click')
        await flushPromises()
        expect((view.get('[data-testid="collective-invoice-amount-11"]').element as HTMLInputElement).value).toBe('40,00')
        expect(view.find('[data-testid="collective-invoice-amount-12"]').exists()).toBe(false)
        await view.get('[data-testid="collective-invoice-email"]').setValue('kasse@nachbarort.example')
        await view.get('[data-testid="collective-invoice-issue"]').trigger('click')
        await flushPromises()

        expect(api.issueCollectiveInvoice).toHaveBeenCalledWith(4, '2047-09-20', {
            planId: 7, partnerId: 3,
            positions: [{registrationId: 11, text: 'Zeltlager: Lena Nachbar', amountCents: 4000, vatRate: 0}],
            address: null, email: 'kasse@nachbarort.example', dueDate: null,
        })
        expect(api.listPartnerBillings).toHaveBeenCalledTimes(2)
    })

    it('shows nothing where no partner signed up', async () => {
        api.listPartnerBillings.mockResolvedValue([])
        view = await mountFinancePage(PartnerBillingsPanel, {props: {eventId: 4, date: '2047-09-20', plans: []}})

        expect(view.find('[data-testid="partner-billings"]').exists()).toBe(false)
    })
})
