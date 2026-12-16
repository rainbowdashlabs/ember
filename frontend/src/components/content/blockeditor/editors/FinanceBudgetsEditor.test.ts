/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it} from 'vitest'
import {mount} from '@vue/test-utils'
import {createI18n} from 'vue-i18n'
import de from '@/i18n/de-DE'
import FinanceBudgetsEditor from './FinanceBudgetsEditor.vue'

/** The budget block's settings: a heading, and a hint on when the block shows anything. */
describe('FinanceBudgetsEditor', () => {
    const i18n = createI18n({legacy: false, locale: 'de-DE', messages: {'de-DE': de, en: {}}})

    function editor(config: Record<string, unknown>) {
        const updates: Record<string, unknown>[] = []
        const view = mount(FinanceBudgetsEditor, {
            props: {config, 'onUpdate:config': (next: Record<string, unknown>) => updates.push(next)},
            global: {plugins: [i18n]},
        })
        return {view, updates}
    }

    it('points out that the block shows budgets only while they are public', () => {
        expect(editor({}).view.get('[data-testid="finance-budgets-editor-hint"]').text()).toBe(de.stationPages.editor.financeBudgetsHint)
    })

    it('sets the heading, and clears it when emptied', async () => {
        const {view, updates} = editor({title: 'Alt'})
        const input = view.get('[data-testid="finance-budgets-editor-title"] input, input[data-testid="finance-budgets-editor-title"]')

        await input.setValue('Unser Haushalt')
        expect(updates.at(-1)).toEqual({title: 'Unser Haushalt'})

        await input.setValue('')
        expect(updates.at(-1)).toEqual({title: null})
    })
})
