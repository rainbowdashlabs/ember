/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it} from 'vitest'
import {mount} from '@vue/test-utils'
import {createI18n} from 'vue-i18n'
import ProcurementInvoiceLine from './ProcurementInvoiceLine.vue'
import {InvoiceStatus, type ProcurementInvoice} from '@/api/generated/schema'

const i18n = createI18n({
    legacy: false,
    locale: 'de-DE',
    missingWarn: false,
    fallbackWarn: false,
    messages: {'de-DE': {}, en: {}},
})

const NuxtLink = {props: ['to'], template: '<a :data-to="JSON.stringify(to)"><slot/></a>'}

function mountLine(invoice: ProcurementInvoice) {
    return mount(ProcurementInvoiceLine, {global: {plugins: [i18n], stubs: {NuxtLink}}, props: {invoice}})
}

const withheld: ProcurementInvoice = {
    status: InvoiceStatus.OPEN, procurements: 1, readable: false, id: null, invoiceNumber: null, counterpartyName: null, amountCents: null,
}

/** The invoice an order names, as each reader may see it. */
describe('ProcurementInvoiceLine', () => {
    it('shows a reader of the invoice who it is from, its number and amount, and leads to it', () => {
        const wrapper = mountLine({
            status: InvoiceStatus.PAID, procurements: 3, readable: true, id: 21, invoiceNumber: 'RE-21', counterpartyName: 'Lieferant', amountCents: 10_000,
        })

        const link = wrapper.find('[data-testid="procurement-invoice-link"]')
        expect(link.text()).toContain('Lieferant')
        expect(link.text()).toContain('RE-21')
        expect(link.attributes('data-to')).toContain('"id":21')
        expect(wrapper.find('[data-testid="procurement-invoice-shared"]').exists()).toBe(true)
    })

    it('shows anybody else where the invoice stands and nothing more', () => {
        const wrapper = mountLine(withheld)

        expect(wrapper.find('[data-testid="procurement-invoice-link"]').exists()).toBe(false)
        expect(wrapper.find('[data-testid="procurement-invoice-handed-in"]').exists()).toBe(false)
        expect(wrapper.find('[data-testid="procurement-invoice-shared"]').exists()).toBe(false)
    })

    it('shows only that the invoice was handed in while it waits in the inbox', () => {
        const wrapper = mountLine({...withheld, status: InvoiceStatus.INBOX})

        expect(wrapper.find('[data-testid="procurement-invoice-handed-in"]').exists()).toBe(true)
        expect(wrapper.find('[data-testid="procurement-invoice-link"]').exists()).toBe(false)
    })
})
