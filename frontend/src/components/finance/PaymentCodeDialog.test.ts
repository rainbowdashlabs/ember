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
import PaymentCodeDialog from './PaymentCodeDialog.vue'

const api = vi.hoisted(() => ({getPaymentCode: vi.fn(async () => new Blob(['png'], {type: 'image/png'}))}))

vi.mock('@/api/finance', () => api)

const i18n = () => createI18n({legacy: false, locale: 'de-DE', messages: {'de-DE': deDE, en: {}}})

let made = 0
const create = vi.fn(() => `blob:code-${++made}`)
const revoke = vi.fn()

beforeEach(() => {
    vi.clearAllMocks()
    made = 0
    URL.createObjectURL = create
    URL.revokeObjectURL = revoke
})

function dialog() {
    return mount(PaymentCodeDialog, {
        props: {modelValue: true, path: '/finance/counterparties/3/payment-code', payee: 'Gemeinde Musterstadt'},
        global: {plugins: [i18n()], stubs: {Modal: {template: '<div><slot/></div>'}}},
    })
}

describe('the payment code dialog', () => {
    it('draws the code for the amount and purpose typed, in cents', async () => {
        const wrapper = dialog()
        await wrapper.get('[data-testid="finance-payment-code-amount"]').setValue('12,50')
        await wrapper.get('[data-testid="finance-payment-code-purpose"]').setValue('Spende Sommerfest')
        await wrapper.get('[data-testid="finance-payment-code-draw"]').trigger('click')
        await flushPromises()

        expect(api.getPaymentCode).toHaveBeenCalledWith('/finance/counterparties/3/payment-code', {amountCents: 1250, text: 'Spende Sommerfest'})
        expect(wrapper.get('[data-testid="finance-payment-code-picture"]').attributes('src')).toBe('blob:code-1')
        expect(wrapper.text()).toContain('Durch das Scannen wird noch nichts bezahlt.')
    })

    it('opens with what is owed filled in and its code drawn at once', async () => {
        const wrapper = mount(PaymentCodeDialog, {
            props: {
                modelValue: true, path: '/finance/dues/7/payment-code', payee: 'Förderverein',
                initialAmountCents: 4800, initialPurpose: 'Beitrag 2026 DUES-7',
            },
            global: {plugins: [i18n()], stubs: {Modal: {template: '<div><slot/></div>'}}},
        })
        await flushPromises()

        expect((wrapper.get('[data-testid="finance-payment-code-purpose"]').element as HTMLInputElement).value).toBe('Beitrag 2026 DUES-7')
        expect(api.getPaymentCode).toHaveBeenCalledWith('/finance/dues/7/payment-code', {amountCents: 4800, text: 'Beitrag 2026 DUES-7'})
        expect(wrapper.get('[data-testid="finance-payment-code-picture"]').attributes('src')).toBe('blob:code-1')
    })

    it('gives the picture back when a new one replaces it and when the dialog closes', async () => {
        const wrapper = dialog()
        await wrapper.get('[data-testid="finance-payment-code-draw"]').trigger('click')
        await flushPromises()
        await wrapper.get('[data-testid="finance-payment-code-draw"]').trigger('click')
        await flushPromises()

        expect(revoke).toHaveBeenCalledWith('blob:code-1')
        await wrapper.setProps({modelValue: false})
        expect(revoke).toHaveBeenCalledWith('blob:code-2')
    })

    it('draws nothing for an amount of zero', async () => {
        const wrapper = dialog()
        await wrapper.get('[data-testid="finance-payment-code-amount"]').setValue('0')

        expect(wrapper.get('[data-testid="finance-payment-code-draw"]').attributes('disabled')).toBeDefined()
        expect(wrapper.text()).toContain('Der Betrag muss über null liegen.')
    })

    it('lets a picture go at once that arrives after the dialog closed', async () => {
        let deliver: (code: Blob) => void = () => {}
        api.getPaymentCode.mockReturnValueOnce(new Promise(resolve => { deliver = resolve }))
        const wrapper = dialog()
        await wrapper.get('[data-testid="finance-payment-code-draw"]').trigger('click')
        await wrapper.setProps({modelValue: false})
        deliver(new Blob(['png'], {type: 'image/png'}))
        await flushPromises()

        expect(revoke).toHaveBeenCalledWith('blob:code-1')
        expect(wrapper.find('[data-testid="finance-payment-code-picture"]').exists()).toBe(false)
    })
})
