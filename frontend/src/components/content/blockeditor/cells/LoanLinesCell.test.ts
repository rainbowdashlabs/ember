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
import LoanLinesEditor from '../editors/LoanLinesEditor.vue'
import LoanLinesCell from './LoanLinesCell.vue'

const i18n = () => createI18n({legacy: false, locale: 'de-DE', messages: {'de-DE': deDE, en: {}}})

/** The items block of a rental agreement template in the letter editor. */
describe('the items block', () => {
    it('shows the table over two sample items with their total and no VAT', () => {
        const wrapper = mount(LoanLinesCell, {props: {config: {}}, global: {plugins: [i18n()]}})

        expect(wrapper.findAll('[data-testid^="invoice-position-"]')).toHaveLength(2)
        expect(wrapper.find('[data-testid="invoice-positions-rate-column"]').exists()).toBe(false)
        expect(wrapper.get('[data-testid="invoice-totals-gross"]').text()).toContain('82,00')
    })

    it('has nothing to set, which its editor shows', () => {
        const wrapper = mount(LoanLinesEditor, {props: {config: {}}, global: {plugins: [i18n()]}})

        expect(wrapper.get('[data-testid="loan-lines-editor-hint"]').text()).toContain('Gegenstände der Ausleihe')
    })

    it('is a block of letters only, chosen where the letter editor names it', () => {
        expect(LAYOUT_CELLS.LOAN_LINES.render.component).toBe(LoanLinesCell)
        const offered = (allowed?: string[]) => chooserCategories(allowed).flatMap(category => category.items.map(item => item.type))
        expect(offered()).not.toContain(CellContentType.LOAN_LINES)
        expect(offered([CellContentType.LOAN_LINES])).toContain(CellContentType.LOAN_LINES)
    })
})
