/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {enableAutoUnmount, flushPromises, shallowMount} from '@vue/test-utils'
import {computed} from 'vue'
import {createI18n} from 'vue-i18n'
import {afterEach, beforeEach, describe, expect, it, vi} from 'vitest'
import {clearNuxtState} from '#app'
import type {NewCartLine} from '@/api/generated/schema'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import type {CatalogSource} from '@/components/lending/catalogSource'
import {useCatalogCart} from '@/composables/useCatalogCart'
import {stubCatalogSource} from '@/test/catalogSource'
import GuestLoanFields from './GuestLoanFields.vue'
import LendToGuestDialog from './LendToGuestDialog.vue'

enableAutoUnmount(afterEach)

const listProducts = vi.fn()
const opened = vi.hoisted(() => ({sources: [] as CatalogSource[]}))
const api = vi.hoisted(() => ({lendToGuest: vi.fn()}))
vi.mock('@/api/lendingGuest', () => api)
vi.mock('@/composables/useSession', () => ({
    useSession: () => ({sessionInfo: computed(() => ({stationId: 'own-uid'}))}),
}))
vi.mock('@/components/lending/guestLoanSource', async original => {
    const real = await original<typeof import('@/components/lending/guestLoanSource')>()
    const {draftCatalogCart} = await import('@/components/lending/draftCart')
    return {
        ...real,
        guestLoanSource: (stationUid: string) => {
            const source = stubCatalogSource({key: real.GUEST_LOAN_KEY, stationUid, listProducts, cart: draftCatalogCart(stationUid)})
            opened.sources.push(source)
            return source
        },
    }
})

const i18n = createI18n({legacy: false, locale: 'de-DE', messages: {'de-DE': {}, en: {}}, missingWarn: false, fallbackWarn: false})

async function pick(line: NewCartLine) {
    await useCatalogCart(opened.sources.at(-1)!).add(line)
    await flushPromises()
}

/** A manager lends the station's gear to a guest. */
describe('LendToGuestDialog', () => {
    beforeEach(() => {
        clearNuxtState('useCatalogCart')
        vi.clearAllMocks()
        opened.sources = []
        listProducts.mockResolvedValue({products: [], emptyReason: null})
    })

    it('lends what its list holds once the guest, a mail, a day and gear are given', async () => {
        api.lendToGuest.mockResolvedValue({id: 4})
        const wrapper = shallowMount(LendToGuestDialog, {props: {modelValue: true}, global: {plugins: [i18n], renderStubDefaultSlot: true}})
        await flushPromises()
        const submit = () => wrapper.findAllComponents(PrimaryButton).find(button => button.attributes('data-testid') === 'lend-to-guest-submit')!
        expect(submit().attributes('disabled')).toBe('true')

        const fields = wrapper.findComponent(GuestLoanFields)
        fields.vm.$emit('update:name', 'Mia Muster')
        fields.vm.$emit('update:mail', 'mia@example.org')
        fields.vm.$emit('update:dateFrom', '2030-06-12')
        await flushPromises()
        await pick({lendingStationUid: 'own-uid', inventoryId: 3, artId: 4, quantity: 20})
        expect(submit().attributes('disabled')).toBe('false')

        await submit().vm.$emit('click')
        await flushPromises()
        expect(api.lendToGuest).toHaveBeenCalledWith({
            name: 'Mia Muster', mail: 'mia@example.org', phone: null, dateFrom: '2030-06-12', dateTo: '2030-06-12', occasion: '',
            lines: [{inventoryId: 3, artId: 4, itemId: null, quantity: 20}],
        })
        expect(wrapper.emitted('lent')).toEqual([[{id: 4}]])
        expect(wrapper.emitted('update:modelValue')).toEqual([[false]])
    })

    it('keeps the dialog open with the refusal where the loan cannot be made', async () => {
        api.lendToGuest.mockRejectedValue(new Error('X-182'))
        const wrapper = shallowMount(LendToGuestDialog, {props: {modelValue: true}, global: {plugins: [i18n], renderStubDefaultSlot: true}})
        await flushPromises()
        const fields = wrapper.findComponent(GuestLoanFields)
        fields.vm.$emit('update:name', 'Mia')
        fields.vm.$emit('update:mail', 'mia@example.org')
        fields.vm.$emit('update:dateFrom', '2030-06-12')
        await pick({lendingStationUid: 'own-uid', inventoryId: 3, quantity: 1})
        await wrapper.findAllComponents(PrimaryButton).find(button => button.attributes('data-testid') === 'lend-to-guest-submit')!.vm.$emit('click')
        await flushPromises()

        expect(wrapper.emitted('update:modelValue')).toBeUndefined()
    })
})
