/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {mount} from '@vue/test-utils'
import {describe, expect, it} from 'vitest'
import {createI18n} from 'vue-i18n'
import ProcurementTotals from './ProcurementTotals.vue'

const i18n = createI18n({legacy: false, locale: 'de-DE', missingWarn: false, fallbackWarn: false, messages: {'de-DE': {}, en: {}}})

const TOTALS = [
    {key: '2:7', inventoryName: 'Jacken', sizeLabel: '52', planned: 1, ordered: 2},
    {key: '3:', inventoryName: 'Helme', sizeLabel: null, planned: 1, ordered: 0},
]

/** Choosing a line of the totals narrows the list to it, and choosing it again shows all. */
describe('ProcurementTotals', () => {
    it('chooses a line, and drops the choice on a second click', async () => {
        const totals = mount(ProcurementTotals, {
            props: {totals: TOTALS, modelValue: null, 'onUpdate:modelValue': (key: string | null) => totals.setProps({modelValue: key})},
            global: {plugins: [i18n]},
        })
        const lines = totals.findAll('[data-testid="procurement-total"]')
        expect(lines[0]!.text()).toContain('Jacken · 52')
        expect(lines[1]!.text()).toContain('Helme')

        await lines[0]!.trigger('click')
        expect(totals.props('modelValue')).toBe('2:7')
        expect(lines[0]!.attributes('aria-pressed')).toBe('true')

        await lines[0]!.trigger('click')
        expect(totals.props('modelValue')).toBeNull()
    })

    it('shows nothing while nothing is to be procured', () => {
        const totals = mount(ProcurementTotals, {props: {totals: [], modelValue: null}, global: {plugins: [i18n]}})
        expect(totals.find('[data-testid="procurement-totals"]').exists()).toBe(false)
    })
})
