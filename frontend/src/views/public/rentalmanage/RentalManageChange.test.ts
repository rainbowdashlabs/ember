/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {enableAutoUnmount, flushPromises, shallowMount} from '@vue/test-utils'
import {createI18n} from 'vue-i18n'
import {afterEach, beforeEach, describe, expect, it, vi} from 'vitest'
import QuantityStepper from '@/components/input/number/QuantityStepper.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import type {GuestRentalView} from '@/api/publicRentalManage'
import ListAvailabilityCalendar from '@/views/stationview/inventory/lendingproductview/ListAvailabilityCalendar.vue'
import RentalManageChange from './RentalManageChange.vue'

enableAutoUnmount(afterEach)

const manage = vi.hoisted(() => ({changeGuestRental: vi.fn()}))
vi.mock('@/api/publicRentalManage', () => manage)
const rental = vi.hoisted(() => ({getRentalTerms: vi.fn()}))
vi.mock('@/api/publicRental', async original => ({...await original<typeof import('@/api/publicRental')>(), ...rental}))

const i18n = createI18n({legacy: false, locale: 'de-DE', messages: {'de-DE': {}, en: {}}, missingWarn: false, fallbackWarn: false})

const RENTAL: GuestRentalView = {
    state: 'REQUESTED', stationUid: 'uid-1', stationSlug: null, stationName: 'FF Nord', guestName: 'Mia',
    dateFrom: '2030-06-12', dateTo: '2030-06-14', occasion: '', billingAddress: null, estimateCents: null,
    lines: [{target: 'art-4', name: 'Bänke', quantity: 20, price: null, cover: null}],
    canConfirm: false, canChange: true, canWithdraw: true, hasDocuments: false, canDeleteData: false, deposit: null,
}

/** Changing a request the station has not answered. */
describe('RentalManageChange', () => {
    beforeEach(() => {
        rental.getRentalTerms.mockReset().mockResolvedValue({longestDays: 14})
    })

    it('sends new numbers and days once something changed', async () => {
        manage.changeGuestRental.mockResolvedValue(undefined)
        const wrapper = shallowMount(RentalManageChange, {props: {token: 'tok-1', rental: RENTAL}, global: {plugins: [i18n], renderStubDefaultSlot: true}})
        const save = () => wrapper.findAllComponents(PrimaryButton).find(entry => entry.attributes('data-testid') === 'rental-manage-save')!
        expect(save().attributes('disabled')).toBe('true')

        wrapper.findComponent(QuantityStepper).vm.$emit('update:modelValue', 24)
        wrapper.findComponent(ListAvailabilityCalendar).vm.$emit('pick', '2030-06-13', '2030-06-15')
        await flushPromises()
        expect(wrapper.findComponent(ListAvailabilityCalendar).props('lines')).toEqual([{target: 'art-4', quantity: 24, name: 'Bänke'}])
        expect(save().attributes('disabled')).toBe('false')

        await save().vm.$emit('click')
        await flushPromises()
        expect(manage.changeGuestRental).toHaveBeenCalledWith('tok-1', {dateFrom: '2030-06-13', dateTo: '2030-06-15', lines: [{target: 'art-4', quantity: 24}]})
        expect(wrapper.emitted('changed')).toHaveLength(1)
    })

    it('holds the days to the longest a loan of the station lasts', async () => {
        rental.getRentalTerms.mockResolvedValue({longestDays: 3})
        const wrapper = shallowMount(RentalManageChange, {props: {token: 'tok-1', rental: RENTAL}, global: {plugins: [i18n], renderStubDefaultSlot: true}})
        await flushPromises()
        expect(rental.getRentalTerms).toHaveBeenCalledWith('uid-1')

        wrapper.findComponent(ListAvailabilityCalendar).vm.$emit('pick', '2030-06-12', '2030-06-15')
        await flushPromises()
        expect(wrapper.find('[data-testid="rental-manage-too-long"]').exists()).toBe(true)
        wrapper.findComponent(ListAvailabilityCalendar).vm.$emit('pick', '2030-06-12', '2030-06-13')
        await flushPromises()
        expect(wrapper.find('[data-testid="rental-manage-too-long"]').exists()).toBe(false)
    })
})
