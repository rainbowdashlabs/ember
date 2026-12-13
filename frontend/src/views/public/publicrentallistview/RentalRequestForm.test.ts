/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {mount} from '@vue/test-utils'
import {createI18n} from 'vue-i18n'
import {describe, expect, it} from 'vitest'
import {FieldType, type PublicTerms} from '@/api/generated/schema'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import RentalRequestForm from './RentalRequestForm.vue'
import {rentalAskOf} from './rentalRequest'

const i18n = createI18n({
    legacy: false,
    locale: 'de-DE',
    messages: {'de-DE': {publicRentalRequest: {
        consent: 'Ich stimme den Mietbedingungen zu, {privacy}.', consentPrivacyOnly: 'Gelesen: {privacy}.', privacy: 'Datenschutz',
        missing: 'Es fehlt: {items}', missingName: 'Name', missingMail: 'Mail', missingAnswers: 'Antworten', missingConsent: 'Zustimmung',
    }}, en: {}},
    missingWarn: false,
    fallbackWarn: false,
})

const TERMS: PublicTerms = {
    termsText: 'Bänke sauber zurückgeben.', privacyLink: 'https://ff.example/datenschutz', noticeDays: 2, longestDays: 14, horizonMonths: 12,
    defaultMaxPerRequest: 10, firstDay: '2030-06-03', lastDay: '2031-06-01', asksBillingAddress: false,
    questions: [{id: 7, name: 'Anschrift', fieldType: FieldType.LONG_TEXT, required: true, config: {}}],
}

function form(listReady = true, terms: PublicTerms = TERMS) {
    return mount(RentalRequestForm, {props: {terms, listReady, sending: false}, global: {plugins: [i18n]}})
}

function sendable(wrapper: ReturnType<typeof form>): boolean {
    return wrapper.findAllComponents(PrimaryButton).find(button => button.attributes('data-testid') === 'rental-request-send')!.attributes('disabled') === undefined
}

/** The guest's part of a request. */
describe('RentalRequestForm', () => {
    it('sends only with a name, a mail, the required answers and the consent, and with the list ready', async () => {
        const wrapper = form()
        expect(wrapper.find('[data-testid="rental-request-terms"]').text()).toBe('Bänke sauber zurückgeben.')
        expect(wrapper.find('a[href="https://ff.example/datenschutz"]').exists()).toBe(true)

        await wrapper.find('[data-testid="rental-request-name"] input, input[data-testid="rental-request-name"]').setValue('Mia')
        await wrapper.find('[data-testid="rental-request-mail"] input, input[data-testid="rental-request-mail"]').setValue('mia@example.org')
        await wrapper.find('[data-testid="rental-request-consent"] input, input[data-testid="rental-request-consent"]').setValue(true)
        expect(sendable(wrapper)).toBe(false)

        expect(wrapper.find('[data-testid="rental-request-missing"]').text()).toBe('Es fehlt: Antworten')

        await wrapper.find('textarea').setValue('Hauptstraße 1')
        expect(sendable(wrapper)).toBe(true)
        expect(wrapper.find('[data-testid="rental-request-missing"]').exists()).toBe(false)

        await wrapper.findAllComponents(PrimaryButton).find(button => button.attributes('data-testid') === 'rental-request-send')!.trigger('click')
        expect(wrapper.emitted('send')).toEqual([[{
            name: 'Mia', mail: 'mia@example.org', phone: '', occasion: '', answers: {7: 'Hauptstraße 1'}, billingAddress: null, consent: true, website: '',
        }]])
    })

    it('asks for the billing address where the station invoices its rentals and sends it', async () => {
        const wrapper = form(true, {...TERMS, questions: [], asksBillingAddress: true})
        await wrapper.find('input[data-testid="rental-request-name"]').setValue('Mia')
        await wrapper.find('input[data-testid="rental-request-mail"]').setValue('mia@example.org')
        await wrapper.find('input[data-testid="rental-request-consent"]').setValue(true)
        expect(sendable(wrapper)).toBe(false)

        await wrapper.find('textarea[data-testid="rental-request-billing-address"]').setValue(' Mia Muster\nWeg 1 ')
        expect(sendable(wrapper)).toBe(true)
        await wrapper.findAllComponents(PrimaryButton).find(button => button.attributes('data-testid') === 'rental-request-send')!.trigger('click')
        expect(wrapper.emitted('send')?.[0]?.[0]).toMatchObject({billingAddress: 'Mia Muster\nWeg 1'})
    })

    it('holds sending back while the list is not ready and says why', () => {
        const wrapper = form(false)

        expect(sendable(wrapper)).toBe(false)
        expect(wrapper.find('[data-testid="rental-request-list-hint"]').exists()).toBe(true)
    })

    it('links the instance\'s privacy notice where the station names none, and asks no consent to terms it has not written', () => {
        const wrapper = mount(RentalRequestForm, {props: {terms: {...TERMS, privacyLink: null, termsText: ''}, listReady: true, sending: false}, global: {plugins: [i18n]}})

        expect(wrapper.find('a[href="/privacy"]').exists()).toBe(true)
        expect(wrapper.text()).not.toContain('Mietbedingungen')
        expect(wrapper.find('[data-testid="rental-request-missing"]').text()).toBe('Es fehlt: Name, Mail, Antworten, Zustimmung')
    })

    it('marks name and mail as required', () => {
        const wrapper = form()

        for (const id of ['rental-request-name', 'rental-request-mail']) {
            const input = wrapper.find(`[data-testid="${id}"]`)
            expect(input.attributes('aria-required')).toBe('true')
            expect(input.attributes('required')).toBeDefined()
        }
    })
})

describe('rentalAskOf', () => {
    it('names the list\'s gear by target and takes one day where only the first was chosen', () => {
        const ask = rentalAskOf({name: 'Mia', mail: 'm@x.de', consent: true}, {
            dateFrom: '2030-06-12', dateTo: null, occasion: '', note: '', estimateCents: null, longestDays: null, depositCents: null,
            lines: [{id: 1, stationId: 'uid-1', stationName: '', inventoryId: 3, inventoryName: '', artId: 4, itemId: null, setId: null,
                lineName: '', pictureKey: null, quantity: 20, price: null, cover: null}],
        })

        expect(ask).toEqual({name: 'Mia', mail: 'm@x.de', consent: true, dateFrom: '2030-06-12', dateTo: '2030-06-12', lines: [{target: 'art-4', quantity: 20}]})
    })
})
