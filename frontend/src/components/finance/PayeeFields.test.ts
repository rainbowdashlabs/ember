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
import type {Counterparty, MemberCompletion} from '@/api/generated/schema'
import PayeeFields from './PayeeFields.vue'
import type {PayeeDraft} from './payee'

const i18n = () => createI18n({legacy: false, locale: 'de-DE', messages: {'de-DE': deDE, en: {}}})
const MEMBER: MemberCompletion = {id: 7, name: 'Paul Becker', memberUid: 'u7', stationUid: 's', stationName: null, nameColor: null, displayTag: null}
const ENTRY: Counterparty = {id: 3, stationId: 's', name: 'Zeltverleih', iban: null, bic: null, address: '', email: null, note: '', archived: false, createdAt: '2026-01-01T00:00:00Z'}

function fields(draft: PayeeDraft, members: MemberCompletion[], counterparties: Counterparty[], onlyListed = true) {
    return mount(PayeeFields, {props: {modelValue: draft, members, counterparties, onlyListed}, global: {plugins: [i18n()]}})
}

/** Who a booking or invoice names, as far as the lists reach. */
describe('PayeeFields', () => {
    it('offers every kind where the address book and the members are there', () => {
        const wrapper = fields({payeeKind: 'TEXT', memberId: null, counterpartyId: null, payeeName: ''}, [MEMBER], [ENTRY])

        expect(wrapper.findAll('[data-testid="finance-booking-payee-kind"] option')).toHaveLength(3)
    })

    it('offers a typed payee only where neither list reaches, as for a partner sharing one fund', () => {
        const wrapper = fields({payeeKind: 'TEXT', memberId: null, counterpartyId: null, payeeName: ''}, [], [])

        expect(wrapper.find('[data-testid="finance-booking-payee-kind"]').exists()).toBe(false)
        expect(wrapper.find('[data-testid="finance-booking-payee-name"]').exists()).toBe(true)
    })

    it('offers every kind on the station\'s own books, empty lists or not', () => {
        const wrapper = fields({payeeKind: 'TEXT', memberId: null, counterpartyId: null, payeeName: ''}, [], [], false)

        expect(wrapper.findAll('[data-testid="finance-booking-payee-kind"] option')).toHaveLength(3)
    })

    it('keeps a payee named before by name where its list is out of reach', () => {
        const wrapper = fields({payeeKind: 'COUNTERPARTY', memberId: null, counterpartyId: 3, payeeName: 'Zeltverleih'}, [], [])

        expect(wrapper.get('[data-testid="finance-booking-payee-kept"]').text()).toBe('Zeltverleih')
        expect(wrapper.find('[data-testid="finance-booking-counterparty"]').exists()).toBe(false)
        expect(wrapper.find('[data-testid="finance-booking-payee-name"]').exists()).toBe(false)
    })
})
