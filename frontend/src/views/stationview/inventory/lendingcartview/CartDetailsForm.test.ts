/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {mount} from '@vue/test-utils'
import {createI18n} from 'vue-i18n'
import {describe, expect, it} from 'vitest'
import CartDetailsForm from './CartDetailsForm.vue'

const i18n = createI18n({legacy: false, locale: 'de-DE', messages: {'de-DE': {}, en: {}}, missingWarn: false, fallbackWarn: false})

function form(longestDays?: number | null) {
    return mount(CartDetailsForm, {
        props: {details: {dateFrom: '2030-06-12', dateTo: '', occasion: '', note: ''}, longestDays},
        global: {plugins: [i18n]},
    })
}

/** The list's days are picked no longer than the list may last. */
describe('CartDetailsForm', () => {
    it('caps the last day at the longest the list may last and shows the bound', () => {
        const bounded = form(3)
        expect(bounded.get('[data-testid="lending-cart-to"]').attributes('max')).toBe('2030-06-14')
        expect(bounded.find('[data-testid="lending-cart-longest"]').exists()).toBe(true)

        const free = form(null)
        expect(free.get('[data-testid="lending-cart-to"]').attributes('max')).toBeUndefined()
        expect(free.find('[data-testid="lending-cart-longest"]').exists()).toBe(false)
    })
})
