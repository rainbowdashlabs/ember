/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {enableAutoUnmount, flushPromises, mount} from '@vue/test-utils'
import {createI18n} from 'vue-i18n'
import {afterEach, beforeEach, describe, expect, it, vi} from 'vitest'
import RentalManageInvoice from './RentalManageInvoice.vue'

enableAutoUnmount(afterEach)

const api = vi.hoisted(() => ({
    getGuestRentalInvoice: vi.fn(),
    guestRentalInvoiceFileUrl: vi.fn(() => '/public/rental/tok/invoice/file'),
    guestRentalPaymentCodeUrl: vi.fn(() => '/api/v1/public/rental/tok/invoice/payment-code'),
}))
vi.mock('@/api/publicRentalManage', () => api)
const download = vi.hoisted(() => vi.fn())
vi.mock('@/util/downloadAuthed', () => ({downloadAuthed: download}))

const i18n = createI18n({legacy: false, locale: 'de-DE', messages: {'de-DE': {}, en: {}}, missingWarn: false, fallbackWarn: false})

async function section() {
    const wrapper = mount(RentalManageInvoice, {props: {token: 'tok'}, global: {plugins: [i18n], stubs: {'font-awesome-icon': true}}})
    await flushPromises()
    await flushPromises()
    return wrapper
}

/** The invoice of a guest's loan on the page of their link. */
describe('RentalManageInvoice', () => {
    beforeEach(() => {
        api.getGuestRentalInvoice.mockReset()
        download.mockReset()
    })

    it('shows nothing before the station issues an invoice', async () => {
        api.getGuestRentalInvoice.mockResolvedValue(null)
        expect((await section()).find('[data-testid="rental-manage-invoice"]').exists()).toBe(false)
    })

    it('shows what is open with a payment code and downloads the PDF', async () => {
        api.getGuestRentalInvoice.mockResolvedValue({reference: 'RE-2030-0001', amountCents: 5000, openCents: 2000, state: 'OPEN', payable: true})
        const wrapper = await section()

        expect(wrapper.find('[data-testid="rental-manage-invoice-open"]').exists()).toBe(true)
        expect(wrapper.get('[data-testid="rental-manage-invoice-code"]').attributes('src')).toBe('/api/v1/public/rental/tok/invoice/payment-code')
        await wrapper.get('[data-testid="rental-manage-invoice-file"]').trigger('click')
        expect(download).toHaveBeenCalledWith('/public/rental/tok/invoice/file', 'RE-2030-0001.pdf')
    })

    it('shows a paid invoice without a code', async () => {
        api.getGuestRentalInvoice.mockResolvedValue({reference: 'RE-2030-0001', amountCents: 5000, openCents: 0, state: 'SETTLED', payable: false})
        const wrapper = await section()

        expect(wrapper.find('[data-testid="rental-manage-invoice-paid"]').exists()).toBe(true)
        expect(wrapper.find('[data-testid="rental-manage-invoice-code"]').exists()).toBe(false)
    })

    it('hides the code when it cannot be drawn and shows a failed download', async () => {
        api.getGuestRentalInvoice.mockResolvedValue({reference: 'RE-2030-0001', amountCents: 5000, openCents: 2000, state: 'OPEN', payable: true})
        download.mockRejectedValue(new Error('offline'))
        const wrapper = await section()

        await wrapper.get('[data-testid="rental-manage-invoice-code"]').trigger('error')
        expect(wrapper.find('[data-testid="rental-manage-invoice-code"]').exists()).toBe(false)
        await wrapper.get('[data-testid="rental-manage-invoice-file"]').trigger('click')
        await flushPromises()
        expect(wrapper.find('[data-testid="rental-manage-invoice-download-failed"]').exists()).toBe(true)
    })
})
