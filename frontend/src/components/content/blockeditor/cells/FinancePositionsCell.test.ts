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
import {CellContentType} from '@/api/generated/schema'
import {chooserCategories} from '../cellChoosers'
import {LAYOUT_CELLS} from '../cellRegistry'
import FinancePositionsEditor from '../editors/FinancePositionsEditor.vue'
import FinancePositionsCell from './FinancePositionsCell.vue'

const i18n = () => createI18n({legacy: false, locale: 'de-DE', messages: {'de-DE': deDE, en: {}}})

/** The positions block of an invoice template in the letter editor. */
describe('the positions block', () => {
    it('shows the table over sample positions, with the rate column and every total row', () => {
        const wrapper = mount(FinancePositionsCell, {props: {config: {}}, global: {plugins: [i18n()]}})

        expect(wrapper.findAll('[data-testid^="invoice-position-"]')).toHaveLength(2)
        expect(wrapper.find('[data-testid="invoice-positions-rate-column"]').exists()).toBe(true)
        expect(wrapper.get('[data-testid="invoice-totals-net"]').text()).toContain('26,00')
        expect(wrapper.get('[data-testid="invoice-totals-vat-7"]').text()).toContain('0,42')
        expect(wrapper.get('[data-testid="invoice-totals-gross"]').text()).toContain('30,22')
    })

    it('has nothing to set, which its editor shows', () => {
        const wrapper = mount(FinancePositionsEditor, {props: {config: {}}, global: {plugins: [i18n()]}})

        expect(wrapper.get('[data-testid="finance-positions-editor-hint"]').text()).toContain('Positionen der Rechnung')
    })

    it('is a block of letters only, chosen where the letter editor names it', () => {
        expect(LAYOUT_CELLS.FINANCE_POSITIONS.render.component).toBe(FinancePositionsCell)
        const offered = (allowed?: string[]) => chooserCategories(allowed).flatMap(category => category.items.map(item => item.type))
        expect(offered()).not.toContain(CellContentType.FINANCE_POSITIONS)
        expect(offered([CellContentType.FINANCE_POSITIONS])).toContain(CellContentType.FINANCE_POSITIONS)
    })
})
