/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {mount} from '@vue/test-utils'
import {createI18n} from 'vue-i18n'
import {describe, expect, it} from 'vitest'
import SharedValues from './SharedValues.vue'

const i18n = createI18n({
    legacy: false,
    locale: 'de-DE',
    messages: {'de-DE': {lendingProduct: {moreValues: 'und weitere'}}, en: {}},
    missingWarn: false,
    fallbackWarn: false,
})

function shown(fields: {label: string, values: string[], more: boolean}[] | null) {
    return mount(SharedValues, {props: {fields}, global: {plugins: [i18n]}})
}

/** The field values a lending station shows of a kind or a piece. */
describe('SharedValues', () => {
    it('shows each field once with its values, and that there are more', () => {
        const wrapper = shown([
            {label: 'Länge', values: ['2 m', '2,2 m'], more: false},
            {label: 'Farbe', values: ['Rot', 'Blau', 'Gelb', 'Grün', 'Weiß'], more: true},
        ])

        expect(wrapper.text()).toContain('Länge:2 m, 2,2 m')
        expect(wrapper.text()).toContain('Rot, Blau, Gelb, Grün, Weiß und weitere')
    })

    it('shows nothing for a station that sends no values', () => {
        expect(shown(null).find('[data-testid="lending-shared-values"]').exists()).toBe(false)
    })
})
