/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it} from 'vitest'
import {mount} from '@vue/test-utils'
import {createI18n} from 'vue-i18n'
import deDE from '@/i18n/de-DE'
import InvoicePositionsTable, {type ShownPosition} from './InvoicePositionsTable.vue'

const i18n = () => createI18n({legacy: false, locale: 'de-DE', messages: {'de-DE': deDE, en: {}}})

function table(positions: ShownPosition[]) {
    return mount(InvoicePositionsTable, {props: {positions}, global: {plugins: [i18n()]}})
}

/** The positions of an invoice as the printed invoice lists them, with what they add up to. */
describe('InvoicePositionsTable', () => {
    it('shows the rate of every position, the net amount, the VAT per rate and the total where VAT is charged', () => {
        const wrapper = table([
            {text: 'Saalmiete', quantity: '2.5', unit: 'Tag', unitPriceCents: 4000, vatRate: 19},
            {text: 'Spende', quantity: 1, unit: null, unitPriceCents: 500, vatRate: 0},
        ])

        expect(wrapper.find('[data-testid="invoice-positions-rate-column"]').exists()).toBe(true)
        expect(wrapper.get('[data-testid="invoice-position-0"]').text()).toContain('2,5')
        expect(wrapper.get('[data-testid="invoice-totals-net"]').text()).toContain('105,00')
        expect(wrapper.get('[data-testid="invoice-totals-vat-19"]').text()).toContain('19,00')
        expect(wrapper.find('[data-testid="invoice-totals-vat-0"]').exists()).toBe(false)
        expect(wrapper.get('[data-testid="invoice-totals-gross"]').text()).toContain('124,00')
    })

    it('leaves out the rate column and the VAT rows where no position carries VAT', () => {
        const wrapper = table([{text: 'Beitrag', quantity: 1, unitPriceCents: 6000, vatRate: 0}])

        expect(wrapper.find('[data-testid="invoice-positions-rate-column"]').exists()).toBe(false)
        expect(wrapper.find('[data-testid="invoice-totals-net"]').exists()).toBe(false)
        expect(wrapper.get('[data-testid="invoice-totals-gross"]').text()).toContain('60,00')
    })
})
