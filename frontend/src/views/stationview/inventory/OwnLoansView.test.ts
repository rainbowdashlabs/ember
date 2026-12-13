/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {enableAutoUnmount, flushPromises, mount, shallowMount} from '@vue/test-utils'
import {computed} from 'vue'
import {createI18n} from 'vue-i18n'
import {afterEach, describe, expect, it, vi} from 'vitest'
import type {OwnLoanView} from '@/api/generated/schema'
import LendingStatusBadge from './lendingrequestview/LendingStatusBadge.vue'
import OwnLoanRow from './ownloansview/OwnLoanRow.vue'
import OwnLoansView from './OwnLoansView.vue'

enableAutoUnmount(afterEach)

const api = vi.hoisted(() => ({listOwnLoans: vi.fn()}))
vi.mock('@/api/lendingOwn', () => api)

vi.mock('@/composables/useSession', () => ({
    useSession: () => ({sessionInfo: computed(() => ({member: {id: 11}}))}),
}))

const i18n = createI18n({
    legacy: false,
    locale: 'de-DE',
    messages: {'de-DE': {lendingOwn: {borrowedBy: 'Für {name}', estimate: 'Voraussichtlich {price}'}}, en: {}},
    missingWarn: false,
    fallbackWarn: false,
})

function loan(id: number, borrowerMemberId: number, borrowerName: string): OwnLoanView {
    return {
        id, status: 'APPROVED', dateFrom: '2030-06-12', dateTo: '2030-06-12', occasion: '', borrowerMemberId,
        borrowerName, estimateCents: null, createdAt: '2030-06-01T00:00:00Z', canWithdraw: false, overdue: false, deposit: null,
    }
}

/** The member's own loans and those of the people in their care. */
describe('OwnLoansView', () => {
    it('lists every loan as a link to it', async () => {
        api.listOwnLoans.mockResolvedValue([loan(1, 11, 'Mia'), loan(2, 12, 'Ben')])
        const wrapper = shallowMount(OwnLoansView, {global: {plugins: [i18n], renderStubDefaultSlot: true}})
        await flushPromises()

        expect(wrapper.findAllComponents(OwnLoanRow).map(row => row.props('loan').id)).toEqual([1, 2])
    })

    it('names whose loan it is where it is not the member\'s own', () => {
        const row = (value: OwnLoanView) => mount(OwnLoanRow, {
            props: {loan: value},
            global: {plugins: [i18n], stubs: {RouterLink: {props: ['to'], template: '<a :data-to="JSON.stringify(to)"><slot/></a>'}}},
        })

        expect(row(loan(1, 11, 'Mia')).find('[data-testid="own-loan-for"]').exists()).toBe(false)
        const ward = row(loan(2, 12, 'Ben'))
        expect(ward.find('[data-testid="own-loan-for"]').text()).toBe('Für Ben')
        expect(ward.find('a').attributes('data-to')).toContain('"name":"inventory-lending-own-loan"')
    })

    it('marks a loan whose gear is out past its last day', () => {
        const row = (value: OwnLoanView) => mount(OwnLoanRow, {
            props: {loan: value},
            global: {plugins: [i18n], stubs: {RouterLink: {template: '<a><slot/></a>'}}},
        })

        expect(row(loan(1, 11, 'Mia')).findComponent(LendingStatusBadge).props('overdue')).toBe(false)
        expect(row({...loan(1, 11, 'Mia'), status: 'LENT', overdue: true, deposit: null}).findComponent(LendingStatusBadge).props('overdue')).toBe(true)
    })
})
