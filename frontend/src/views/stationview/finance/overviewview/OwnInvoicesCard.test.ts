/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {enableAutoUnmount, flushPromises, mount} from '@vue/test-utils'
import {createI18n} from 'vue-i18n'
import {afterEach, beforeEach, describe, expect, it, vi} from 'vitest'
import {ClaimState, type FinanceOwnIssuedInvoice} from '@/api/generated/schema'
import OwnInvoicesCard from './OwnInvoicesCard.vue'

enableAutoUnmount(afterEach)

const api = vi.hoisted(() => ({
    listOwnInvoices: vi.fn(),
    ownDocumentFilePath: (id: number) => `/finance/documents/mine/${id}/file`,
    ownInvoicePaymentCodePath: (id: number) => `/finance/me/invoices/${id}/payment-code`,
}))
vi.mock('@/api/finance', () => api)
const download = vi.hoisted(() => vi.fn())
vi.mock('@/util/downloadAuthed', () => ({downloadAuthed: download}))
const client = vi.hoisted(() => ({get: vi.fn()}))
vi.mock('@/api/client', () => ({default: client}))

const i18n = createI18n({legacy: false, locale: 'de-DE', messages: {'de-DE': {}, en: {}}, missingWarn: false, fallbackWarn: false})

function invoice(overrides: Partial<FinanceOwnIssuedInvoice> = {}): FinanceOwnIssuedInvoice {
    return {
        documentId: 4, reference: 'RE-2026-0004', issuedOn: '2026-06-01', dueOn: '2026-06-15', purpose: 'Ausleihe Biertische',
        recipient: 'Mia Muster', ward: false, amountCents: 2500, openCents: 2500, state: ClaimState.OPEN, payable: true, ...overrides,
    }
}

async function card(invoices: FinanceOwnIssuedInvoice[]) {
    api.listOwnInvoices.mockResolvedValue(invoices)
    const wrapper = mount(OwnInvoicesCard, {global: {plugins: [i18n]}})
    await flushPromises()
    return wrapper
}

/** The invoices issued to the reader and the members in their care, beside their dues. */
describe('OwnInvoicesCard', () => {
    beforeEach(() => {
        vi.clearAllMocks()
        client.get.mockResolvedValue({status: 200, data: new Blob(['png'], {type: 'image/png'})})
        URL.createObjectURL = vi.fn(() => 'blob:payment-code')
        URL.revokeObjectURL = vi.fn()
    })

    it('is left out while nobody was issued an invoice', async () => {
        expect((await card([])).find('[data-testid="finance-own-invoices"]').exists()).toBe(false)
    })

    it('shows an open invoice and its payment code on request, read with the session', async () => {
        const wrapper = await card([invoice()])
        const row = wrapper.get('[data-testid="finance-own-invoice-4"]')

        expect(row.text()).toContain('RE-2026-0004')
        expect(row.text()).toContain('Ausleihe Biertische')
        expect(row.get('[data-testid="finance-own-invoice-state-4"]').attributes('data-state')).toBe(ClaimState.OPEN)
        expect(wrapper.find('[data-testid="finance-own-invoice-code-4"]').exists()).toBe(false)

        await row.get('[data-testid="finance-own-invoice-pay-4"]').trigger('click')
        await flushPromises()

        expect(client.get).toHaveBeenCalledWith('/finance/me/invoices/4/payment-code', expect.objectContaining({responseType: 'blob'}))
        expect(wrapper.get('[data-testid="finance-own-invoice-code-4"] img').attributes('src')).toBe('blob:payment-code')
    })

    it('marks a partly paid invoice', async () => {
        const wrapper = await card([invoice({openCents: 1000})])

        expect(wrapper.get('[data-testid="finance-own-invoice-state-4"]').attributes('data-state')).toBe('PARTLY_PAID')
    })

    it('shows a paid invoice without a payment code', async () => {
        const wrapper = await card([invoice({state: ClaimState.SETTLED, openCents: 0, payable: false})])

        expect(wrapper.get('[data-testid="finance-own-invoice-state-4"]').attributes('data-state')).toBe(ClaimState.SETTLED)
        expect(wrapper.find('[data-testid="finance-own-invoice-pay-4"]').exists()).toBe(false)
        expect(client.get).not.toHaveBeenCalled()
    })

    it('names the member an invoice is for when they are in the reader\'s care', async () => {
        const wrapper = await card([invoice({ward: true, recipient: 'Ben Muster'}), invoice({documentId: 5, reference: 'RE-2026-0005'})])

        expect(wrapper.get('[data-testid="finance-own-invoice-ward-4"]').text()).toBe('Ben Muster')
        expect(wrapper.find('[data-testid="finance-own-invoice-ward-5"]').exists()).toBe(false)
    })

    it('downloads the PDF under its number', async () => {
        const wrapper = await card([invoice()])

        await wrapper.get('[data-testid="finance-own-invoice-download-4"]').trigger('click')
        await flushPromises()

        expect(download).toHaveBeenCalledWith('/finance/documents/mine/4/file', 'RE-2026-0004.pdf')
    })
})
