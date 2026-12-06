/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {afterEach, beforeEach, describe, expect, it, vi} from 'vitest'
import {mount} from '@vue/test-utils'
import {createI18n} from 'vue-i18n'
import deDE from '@/i18n/de-DE'
import {createFinanceHolder} from '@/test/mocks/factories'
import HolderCard from './HolderCard.vue'

const i18n = () => createI18n({legacy: false, locale: 'de-DE', messages: {'de-DE': deDE, en: {}}})

function card(exemptionNoticeDate: string | null) {
    return mount(HolderCard, {
        props: {holder: createFinanceHolder({id: 4, exemptionNoticeDate}), accounts: 1},
        global: {plugins: [i18n()]},
    })
}

beforeEach(() => {
    vi.useFakeTimers()
    vi.setSystemTime(new Date(2026, 11, 6, 12))
})

afterEach(() => vi.useRealTimers())

/** How fresh a holder's exemption notice is, as a badge on its card. */
describe('the exemption notice of a holder', () => {
    it('shows that receipts are possible while the notice is fresh', () => {
        const wrapper = card('2024-03-01')

        expect(wrapper.text()).toContain('Spendenquittungen möglich')
        expect(wrapper.find('[data-testid="finance-holder-expiring-4"]').exists()).toBe(false)
        expect(wrapper.find('[data-testid="finance-holder-expired-4"]').exists()).toBe(false)
    })

    it('warns once the notice is more than four and a half years old', () => {
        const wrapper = card('2022-01-10')

        expect(wrapper.get('[data-testid="finance-holder-expiring-4"]').text()).toBe('Freistellungsbescheid läuft bald ab')
        expect(wrapper.text()).not.toContain('Spendenquittungen möglich')
    })

    it('shows an error once the notice is more than five years old', () => {
        const wrapper = card('2021-12-05')

        expect(wrapper.get('[data-testid="finance-holder-expired-4"]').text()).toBe('Freistellungsbescheid zu alt')
    })

    it('shows nothing about receipts without a notice', () => {
        const wrapper = card(null)

        expect(wrapper.text()).not.toContain('Freistellungsbescheid')
        expect(wrapper.text()).not.toContain('Spendenquittungen möglich')
    })
})
