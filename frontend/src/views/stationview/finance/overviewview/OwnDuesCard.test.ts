/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {mountFinancePage} from '@/test/finance'
import {afterEach, beforeEach, describe, expect, it, vi} from 'vitest'
import {flushPromises, type VueWrapper} from '@vue/test-utils'
import PaymentCodeDialog from '@/components/finance/PaymentCodeDialog.vue'
import {DuesStatus, type FinanceOwnDues} from '@/api/generated/schema'
import {createFinanceDuesEntry} from '@/test/mocks/factories'
import OwnDuesCard from './OwnDuesCard.vue'

const api = vi.hoisted(() => ({
    listOwnDues: vi.fn(async (): Promise<FinanceOwnDues[]> => []),
    setOwnDuesAmount: vi.fn(async () => ({})),
    reportDuesPaid: vi.fn(async () => ({})),
    changeDuesAmount: vi.fn(async () => ({})),
    ownDuesPaymentCodePath: (id: number) => `/finance/dues/entries/${id}/payment-code`,
    getPaymentCode: vi.fn(),
    getOwnDocumentFile: vi.fn(async () => new Blob(['%PDF'])),
}))

const blobs = vi.hoisted(() => ({saveBlob: vi.fn(async () => undefined)}))
vi.mock('@/util/saveBlob', () => blobs)

vi.mock('@/api/finance', () => api)

let view: VueWrapper | null = null

afterEach(() => {
    view?.unmount()
    view = null
})

function own(entry: Parameters<typeof createFinanceDuesEntry>[0], iban: string | null = 'DE89370400440532013000', mayRaise = false, ward = false,
             invoice: FinanceOwnDues['invoice'] = null): FinanceOwnDues {
    return {entry: createFinanceDuesEntry(entry), payee: 'Förderverein', iban, bic: null, purpose: 'Beitrag 2026, Paul Becker', minimumCents: 6000, mayRaise, ward, invoice}
}

async function card(): Promise<VueWrapper> {
    view = await mountFinancePage(OwnDuesCard)
    return view
}

beforeEach(() => vi.clearAllMocks())

/** A member's dues on their own finances: where each stands, where to pay open ones, and why one was let go. */
describe('the dues of a member', () => {
    it('marks dues reported as paid and takes the report back, reading the dues again', async () => {
        api.listOwnDues.mockResolvedValue([own({id: 5, reportedPaidAt: '2026-12-01T10:00:00Z'}), own({id: 6})])
        const wrapper = await card()

        expect(wrapper.find('[data-testid="finance-own-dues-reported-5"]').exists()).toBe(true)
        expect(wrapper.find('[data-testid="finance-own-dues-take-back-6"]').exists()).toBe(false)
        const reads = api.listOwnDues.mock.calls.length
        await wrapper.get('[data-testid="finance-own-dues-take-back-5"]').trigger('click')
        await flushPromises()

        expect(api.reportDuesPaid).toHaveBeenCalledWith(5, false)
        expect(api.listOwnDues.mock.calls.length).toBeGreaterThan(reads)
    })

    it('opens the payment code with what is left and the purpose', async () => {
        api.listOwnDues.mockResolvedValue([own({id: 1, paidCents: 2000})])
        const wrapper = await card()

        expect(wrapper.get('[data-testid="finance-own-dues-1"]').text().replace(/\s+/g, ' ')).toContain('20,00 € von 60,00 € bezahlt')
        expect(wrapper.get('[data-testid="finance-own-dues-1"]').text()).toContain('DE89 3704 0044 0532 0130 00')
        await wrapper.get('[data-testid="finance-own-dues-pay-1"]').trigger('click')

        const dialog = wrapper.getComponent(PaymentCodeDialog)
        expect(dialog.props('path')).toBe('/finance/dues/entries/1/payment-code')
        expect(dialog.props('initialAmountCents')).toBe(4000)
        expect(dialog.props('initialPurpose')).toBe('Beitrag 2026, Paul Becker')
    })

    it('shows a fee not asked yet with the day it will be, and neither the way to pay it nor the missing IBAN', async () => {
        api.listOwnDues.mockResolvedValue([own({id: 9, requestedFrom: '2999-05-01', sourceEventId: 17, sourceEventDate: '2999-07-10'}, null)])
        const wrapper = await card()

        expect(wrapper.get('[data-testid="finance-own-dues-not-asked-9"]').text()).toBe('Noch nicht verlangt, ab 01.05.2999')
        expect(wrapper.find('[data-testid="finance-own-dues-pay-9"]').exists()).toBe(false)
        expect(wrapper.find('[data-testid="finance-own-dues-no-iban-9"]').exists()).toBe(false)
        expect(wrapper.get('[data-testid="finance-own-dues-9"]').text()).not.toContain('Offen')
    })

    it('offers no code without an IBAN, none for paid dues, and shows why dues were let go', async () => {
        api.listOwnDues.mockResolvedValue([
            own({id: 1}, null),
            own({id: 2, status: DuesStatus.PAID, paidCents: 6000}),
            own({id: 3, status: DuesStatus.WAIVED, waiveReason: 'Ehrenmitglied'}),
        ])
        const wrapper = await card()

        expect(wrapper.find('[data-testid="finance-own-dues-pay-1"]').exists()).toBe(false)
        expect(wrapper.find('[data-testid="finance-own-dues-no-iban-1"]').exists()).toBe(true)
        expect(wrapper.find('[data-testid="finance-own-dues-pay-2"]').exists()).toBe(false)
        expect(wrapper.get('[data-testid="finance-own-dues-3"]').text()).toContain('Erlassen: Ehrenmitglied')
    })

    it('lets a member set their own dues where the plan lets them, never below what it asks', async () => {
        api.listOwnDues.mockResolvedValue([own({id: 3}, 'DE89370400440532013000', true), own({id: 4})])
        const wrapper = await card()

        expect(wrapper.find('[data-testid="finance-own-dues-amount-4"]').exists()).toBe(false)
        await wrapper.get('[data-testid="finance-own-dues-amount-3"]').trigger('click')
        await wrapper.get('[data-testid="finance-dues-amount"]').setValue('50')
        expect(wrapper.get('[data-testid="finance-dues-amount-save"]').attributes('disabled')).toBeDefined()
        await wrapper.get('[data-testid="finance-dues-amount"]').setValue('75')
        await wrapper.get('[data-testid="finance-dues-amount-save"]').trigger('click')
        await flushPromises()

        expect(api.setOwnDuesAmount).toHaveBeenCalledWith(3, 7500)
        expect(api.changeDuesAmount).not.toHaveBeenCalled()
    })

    it('offers the invoice of invoiced dues as a PDF and none for dues without one', async () => {
        api.listOwnDues.mockResolvedValue([
            own({id: 5}, 'DE89370400440532013000', false, false, {documentId: 41, reference: 'RE-2026-0041'}),
            own({id: 6}),
        ])
        const wrapper = await card()

        expect(wrapper.find('[data-testid="finance-own-dues-invoice-6"]').exists()).toBe(false)
        await wrapper.get('[data-testid="finance-own-dues-invoice-5"]').trigger('click')
        await flushPromises()

        expect(api.getOwnDocumentFile).toHaveBeenCalledWith(41)
        expect(blobs.saveBlob).toHaveBeenCalledWith(expect.any(Blob), 'RE-2026-0041.pdf')
    })

    it('marks the dues of a member in the reader\'s care with that member\'s name', async () => {
        api.listOwnDues.mockResolvedValue([own({id: 7, memberName: 'Mia Becker'}, 'DE89370400440532013000', false, true), own({id: 8})])
        const wrapper = await card()

        expect(wrapper.get('[data-testid="finance-own-dues-ward-7"]').text()).toBe('Mia Becker')
        expect(wrapper.find('[data-testid="finance-own-dues-ward-8"]').exists()).toBe(false)
    })
})
