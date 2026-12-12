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
import {SignUpPaymentState} from '@/api/generated/schema'
import SignUpPaymentBadge from './SignUpPaymentBadge.vue'

function badge(state: SignUpPaymentState) {
    return mount(SignUpPaymentBadge, {
        props: {state},
        global: {plugins: [createI18n({legacy: false, locale: 'de-DE', messages: {'de-DE': deDE, en: {}}})]},
    })
}

/** How far a sign-up paid its fee, as a mark; a fee not asked yet shows none, since nothing is due before it is asked. */
describe('SignUpPaymentBadge', () => {
    it('marks paid, partly paid, open and waived, and nothing for a fee not asked yet', () => {
        expect(badge(SignUpPaymentState.PAID).text()).toBe('Bezahlt')
        expect(badge(SignUpPaymentState.OPEN).text()).toBe('Offen')
        expect(badge(SignUpPaymentState.WAIVED).text()).toBe('Erlassen')
        expect(badge(SignUpPaymentState.NOT_ASKED).text()).toBe('')
    })
})
