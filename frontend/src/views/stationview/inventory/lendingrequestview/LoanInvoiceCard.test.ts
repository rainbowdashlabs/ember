/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {enableAutoUnmount, flushPromises, mount} from '@vue/test-utils'
import {createI18n} from 'vue-i18n'
import {afterEach, beforeEach, describe, expect, it, vi} from 'vitest'
import type {LoanInvoiceView} from '@/api/generated/schema'
import LoanInvoiceCard from './LoanInvoiceCard.vue'

enableAutoUnmount(afterEach)

const api = vi.hoisted(() => ({
    getLoanInvoice: vi.fn(),
    issueLoanInvoice: vi.fn(),
    sendLoanInvoice: vi.fn(),
    loanInvoiceFileUrl: (id: number, reference?: string) => reference ? `file/${id}/${reference}` : `file/${id}`,
}))
vi.mock('@/api/loanCharges', () => api)
const downloadAuthed = vi.hoisted(() => vi.fn())
vi.mock('@/util/downloadAuthed', () => ({downloadAuthed}))

const i18n = createI18n({legacy: false, locale: 'de-DE', messages: {'de-DE': {}, en: {}}, missingWarn: false, fallbackWarn: false})

const issued: LoanInvoiceView = {
    invoice: {reference: 'RE-2030-0001', state: {invoiceId: 80, amountCents: 5000, paidCents: 3000, openCents: 2000, state: 'OPEN', cancelled: false}},
    earlier: [], missing: [], canIssue: false, canSend: true,
}

async function card() {
    const wrapper = mount(LoanInvoiceCard, {props: {requestId: 9}, global: {plugins: [i18n], stubs: {'font-awesome-icon': true}}})
    await flushPromises()
    return wrapper
}

/** The invoice of a loan on its page: what keeps it back, issuing it, and where it stands in the finances. */
describe('LoanInvoiceCard', () => {
    beforeEach(() => {
        api.getLoanInvoice.mockReset().mockResolvedValue({invoice: null, earlier: [], missing: ['CHARGES', 'BILLING_ADDRESS'], canIssue: false, canSend: false})
        api.issueLoanInvoice.mockReset().mockResolvedValue(issued)
        api.sendLoanInvoice.mockReset().mockResolvedValue(issued)
    })

    it('lists what keeps the invoice back and offers no issuing then', async () => {
        const wrapper = await card()

        expect(wrapper.findAll('[data-testid="loan-invoice-missing"] li').map(item => item.text()))
            .toEqual(['loanInvoice.missing.CHARGES', 'loanInvoice.missing.BILLING_ADDRESS'])
        expect(wrapper.find('[data-testid="loan-invoice-issue"]').exists()).toBe(false)
    })

    it('issues the invoice, tells the page and shows it partly paid', async () => {
        api.getLoanInvoice.mockResolvedValue({invoice: null, earlier: [{reference: 'RE-2030-0000', deleted: false}], missing: [], canIssue: true, canSend: false})
        const wrapper = await card()
        expect(wrapper.get('[data-testid="loan-invoice-earlier"]').text()).toContain('loanInvoice.earlier')

        await wrapper.get('[data-testid="loan-invoice-issue"]').trigger('click')
        await flushPromises()

        expect(api.issueLoanInvoice).toHaveBeenCalledWith(9)
        expect(wrapper.emitted('issued')).toHaveLength(1)
        expect(wrapper.get('[data-testid="loan-invoice-standing"]').text()).toBe('loanInvoice.partlyPaid')
        await wrapper.get('[data-testid="loan-invoice-send"]').trigger('click')
        await flushPromises()
        expect(api.sendLoanInvoice).toHaveBeenCalledWith(9)
    })

    it('shows an invoice the finances deleted without an amount', async () => {
        api.getLoanInvoice.mockResolvedValue({invoice: {reference: 'RE-2020-0001', state: null}, earlier: [], missing: [], canIssue: false, canSend: false})
        const wrapper = await card()

        expect(wrapper.get('[data-testid="loan-invoice-standing"]').text()).toBe('loanInvoice.deleted')
        expect(wrapper.find('[data-testid="loan-invoice-issue"]').exists()).toBe(false)
    })

    it('opens the current invoice and an earlier one that was not deleted', async () => {
        api.getLoanInvoice.mockResolvedValue({
            ...issued,
            earlier: [{reference: 'RE-2030-0000', deleted: false}, {reference: 'RE-2029-0009', deleted: true}],
        })
        const wrapper = await card()

        await wrapper.get('[data-testid="loan-invoice-open"]').trigger('click')
        const earlier = wrapper.findAll('[data-testid="loan-invoice-earlier-files"] button')
        expect(earlier).toHaveLength(1)
        await earlier[0]!.trigger('click')
        await flushPromises()

        expect(downloadAuthed).toHaveBeenNthCalledWith(1, 'file/9')
        expect(downloadAuthed).toHaveBeenNthCalledWith(2, 'file/9/RE-2030-0000')
    })
})
