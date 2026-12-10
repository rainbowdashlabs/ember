/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {enableAutoUnmount, flushPromises, mount} from '@vue/test-utils'
import {createI18n} from 'vue-i18n'
import {afterEach, beforeEach, describe, expect, it, vi} from 'vitest'
import type {BorrowerInvoice} from '@/api/generated/schema'
import BorrowerInvoiceCard from './BorrowerInvoiceCard.vue'

enableAutoUnmount(afterEach)

const download = vi.hoisted(() => vi.fn())
vi.mock('@/util/downloadAuthed', () => ({downloadAuthed: download}))
const client = vi.hoisted(() => ({get: vi.fn()}))
vi.mock('@/api/client', () => ({default: client}))

const i18n = createI18n({legacy: false, locale: 'de-DE', messages: {'de-DE': {}, en: {}}, missingWarn: false, fallbackWarn: false})

const OPEN: BorrowerInvoice = {reference: 'RE-2030-0001', amountCents: 5000, openCents: 2000, state: 'OPEN', payable: true}
const PAID: BorrowerInvoice = {reference: 'RE-2030-0001', amountCents: 5000, openCents: 0, state: 'SETTLED', payable: false}

async function card(invoice: BorrowerInvoice | null, codeAuthed = false) {
    const wrapper = mount(BorrowerInvoiceCard, {
        props: {
            load: vi.fn(async () => invoice),
            fileUrl: '/lending/own/loans/9/invoice/file',
            codeUrl: codeAuthed ? '/lending/own/loans/9/invoice/payment-code' : '/api/v1/public/rental/tok/invoice/payment-code',
            codeAuthed,
        },
        global: {plugins: [i18n], stubs: {'font-awesome-icon': true}},
    })
    await flushPromises()
    await flushPromises()
    return wrapper
}

/** The invoice of a loan as its borrower sees it, a guest by their link or a member on their own loan. */
describe('BorrowerInvoiceCard', () => {
    beforeEach(() => {
        download.mockReset()
        client.get.mockReset()
        URL.createObjectURL = vi.fn(() => 'blob:payment-code')
        URL.revokeObjectURL = vi.fn()
    })

    it('shows nothing before the station issues an invoice', async () => {
        expect((await card(null)).find('[data-testid="borrower-invoice"]').exists()).toBe(false)
    })

    it('shows what is open with the public payment code as it is', async () => {
        const wrapper = await card(OPEN)

        expect(wrapper.find('[data-testid="borrower-invoice-open"]').exists()).toBe(true)
        expect(wrapper.get('[data-testid="borrower-invoice-code"]').attributes('src')).toBe('/api/v1/public/rental/tok/invoice/payment-code')
        expect(client.get).not.toHaveBeenCalled()
    })

    it('reads a payment code behind the session before it shows it', async () => {
        client.get.mockResolvedValue({status: 200, data: new Blob(['png'], {type: 'image/png'})})
        const wrapper = await card(OPEN, true)

        expect(client.get).toHaveBeenCalledWith('/lending/own/loans/9/invoice/payment-code', expect.objectContaining({responseType: 'blob'}))
        expect(wrapper.get('[data-testid="borrower-invoice-code"]').attributes('src')).toBe('blob:payment-code')
    })

    it('shows a paid invoice without a code and reads none', async () => {
        const wrapper = await card(PAID, true)

        expect(wrapper.find('[data-testid="borrower-invoice-paid"]').exists()).toBe(true)
        expect(wrapper.find('[data-testid="borrower-invoice-code"]').exists()).toBe(false)
        expect(client.get).not.toHaveBeenCalled()
    })

    it('downloads the PDF under its number and shows a failed download', async () => {
        const wrapper = await card(OPEN)

        await wrapper.get('[data-testid="borrower-invoice-file"]').trigger('click')
        expect(download).toHaveBeenCalledWith('/lending/own/loans/9/invoice/file', 'RE-2030-0001.pdf')

        download.mockRejectedValue(new Error('offline'))
        await wrapper.get('[data-testid="borrower-invoice-file"]').trigger('click')
        await flushPromises()
        expect(wrapper.find('[data-testid="borrower-invoice-download-failed"]').exists()).toBe(true)
    })

    it('hides a code that cannot be drawn', async () => {
        const wrapper = await card(OPEN)

        await wrapper.get('[data-testid="borrower-invoice-code"]').trigger('error')
        expect(wrapper.find('[data-testid="borrower-invoice-code"]').exists()).toBe(false)
    })
})
