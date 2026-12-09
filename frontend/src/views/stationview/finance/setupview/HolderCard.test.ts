/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it} from 'vitest'
import {mount} from '@vue/test-utils'
import {nextTick} from 'vue'
import {createI18n} from 'vue-i18n'
import deDE from '@/i18n/de-DE'
import {ExemptionKind} from '@/api/generated/schema'
import {createFinanceHolder} from '@/test/mocks/factories'
import HolderCard from './HolderCard.vue'

const i18n = () => createI18n({legacy: false, locale: 'de-DE', messages: {'de-DE': deDE, en: {}}})

function card(exemptionNoticeDate: string | null, exemptionKind: ExemptionKind | null = ExemptionKind.EXEMPTION_NOTICE, today = '2026-12-06') {
    return mount(HolderCard, {
        props: {holder: createFinanceHolder({id: 4, exemptionNoticeDate, exemptionKind}), accounts: 1, today},
        global: {plugins: [i18n()]},
    })
}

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

        expect(wrapper.get('[data-testid="finance-holder-expiring-4"]').text()).toBe('Bescheid läuft bald ab')
        expect(wrapper.text()).not.toContain('Spendenquittungen möglich')
    })

    it('shows an error once the notice is more than five years old', () => {
        const wrapper = card('2021-12-05')

        expect(wrapper.get('[data-testid="finance-holder-expired-4"]').text()).toBe('Bescheid zu alt')
    })

    it('shows nothing about receipts without a notice', () => {
        const wrapper = card(null, null)

        expect(wrapper.text()).not.toContain('Bescheid')
        expect(wrapper.text()).not.toContain('Spendenquittungen möglich')
    })

    it('judges the notice on the station\'s day it is given', () => {
        expect(card('2021-12-05', ExemptionKind.EXEMPTION_NOTICE, '2026-12-05').find('[data-testid="finance-holder-expired-4"]').exists()).toBe(false)
        expect(card('2021-12-05', ExemptionKind.EXEMPTION_NOTICE, '2026-12-06').find('[data-testid="finance-holder-expired-4"]').exists()).toBe(true)
    })

    it('counts three years for a finding under § 60a AO', () => {
        expect(card('2023-12-05', ExemptionKind.SEPARATE_FINDING_60A).get('[data-testid="finance-holder-expired-4"]').text()).toBe('Bescheid zu alt')
        expect(card('2023-12-06', ExemptionKind.SEPARATE_FINDING_60A).get('[data-testid="finance-holder-expiring-4"]').text()).toBe('Bescheid läuft bald ab')
    })
})

/** The year reports of a holder, offered where the reader reads everything it holds. */
describe('the year reports of a holder', () => {
    it('offers a report per year given, and nothing without years', async () => {
        const without = card('2024-03-01')
        expect(without.find('[data-testid="finance-holder-reports-4-trigger"]').exists()).toBe(false)

        const wrapper = mount(HolderCard, {
            props: {holder: createFinanceHolder({id: 4}), accounts: 1, today: '2026-12-06', reportYears: [2026, 2025]},
            global: {plugins: [i18n()]},
            attachTo: document.body,
        })
        await wrapper.get('[data-testid="finance-holder-reports-4-trigger"]').trigger('click')
        await nextTick()
        document.querySelector<HTMLElement>('[data-testid="finance-holder-report-4-2025"]')?.click()

        expect(wrapper.emitted('report')).toEqual([[2025]])
        wrapper.unmount()
    })
})
