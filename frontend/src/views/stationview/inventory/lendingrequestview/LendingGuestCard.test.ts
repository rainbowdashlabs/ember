/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {mount} from '@vue/test-utils'
import {createI18n} from 'vue-i18n'
import {describe, expect, it} from 'vitest'
import type {GuestDetail, LendingRequestDetail} from '@/api/generated/schema'
import LendingGuestCard from './LendingGuestCard.vue'
import LendingRequestInfo from './LendingRequestInfo.vue'

const i18n = createI18n({legacy: false, locale: 'de-DE', messages: {'de-DE': {}, en: {}}, missingWarn: false, fallbackWarn: false})

const GUEST: GuestDetail = {
    name: 'Mia Muster', mail: 'mia@example.org', phone: '0123 456',
    answers: [{fieldId: 1, question: 'Anschrift', answer: 'Hauptstraße 1'}], consentAt: '2030-06-01T10:00:00Z',
}

/** Who a guest is on the station's request page. */
describe('LendingGuestCard', () => {
    it('shows how to reach the guest, the answers as asked and the consent', () => {
        const card = mount(LendingGuestCard, {props: {guest: GUEST}, global: {plugins: [i18n]}})

        expect(card.find('[data-testid="lending-guest-mail"]').attributes('href')).toBe('mailto:mia%40example.org')
        expect(card.find('[data-testid="lending-guest-phone"]').attributes('href')).toBe('tel:0123456')
        expect(card.find('[data-testid="lending-guest-phone"]').text(), 'the number is shown as typed').toBe('0123 456')
        expect(card.find('[data-testid="lending-guest-answers"]').text()).toContain('Anschrift')
        expect(card.find('[data-testid="lending-guest-answers"]').text()).toContain('Hauptstraße 1')
        expect(card.find('[data-testid="lending-guest-consent"]').exists()).toBe(true)
    })

    it('keeps what the guest typed from reaching into the links', () => {
        const card = mount(LendingGuestCard, {props: {guest: {...GUEST, mail: 'mia@example.org?cc=x@y.de', phone: '+49 (0)123-456'}}, global: {plugins: [i18n]}})

        expect(card.find('[data-testid="lending-guest-mail"]').attributes('href')).toBe('mailto:mia%40example.org%3Fcc%3Dx%40y.de')
        expect(card.find('[data-testid="lending-guest-phone"]').attributes('href')).toBe('tel:+490123456')
    })

    it('leaves out the phone and the consent where there are none', () => {
        const card = mount(LendingGuestCard, {props: {guest: {...GUEST, phone: null, consentAt: null, answers: []}}, global: {plugins: [i18n]}})

        expect(card.find('[data-testid="lending-guest-phone"]').exists()).toBe(false)
        expect(card.find('[data-testid="lending-guest-consent"]').exists()).toBe(false)
        expect(card.find('[data-testid="lending-guest-answers"]').exists()).toBe(false)
    })
})

describe('LendingRequestInfo', () => {
    function info(borrowerKind: 'STATION' | 'GUEST', borrowerName: string | null) {
        const detail = {request: {
            requestingStationName: 'FF Süd', owningStationName: 'FF Nord',
            request: {borrowerKind, borrowerName, requestedDateFrom: '2030-06-12', requestedDateTo: '2030-06-14'},
        }} as unknown as LendingRequestDetail
        return mount(LendingRequestInfo, {props: {detail}, global: {plugins: [i18n]}})
    }

    it('names the borrower of a loan that is no station\'s', () => {
        expect(info('GUEST', 'Mia Muster').find('[data-testid="lending-borrower"]').text()).toContain('Mia Muster')
        expect(info('STATION', null).find('[data-testid="lending-borrower"]').exists()).toBe(false)
        expect(info('STATION', null).text()).toContain('FF Süd')
    })
})
