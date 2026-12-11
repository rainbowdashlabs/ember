/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {beforeEach, describe, expect, it, vi} from 'vitest'
import {flushPromises, mount} from '@vue/test-utils'
import {createI18n} from 'vue-i18n'
import deDE from '@/i18n/de-DE'
import ConfirmDeleteModal from '@/components/feedback/ConfirmDeleteModal.vue'
import type {MemberBankDetails} from '@/api/generated/schema'
import OwnBankCard from './OwnBankCard.vue'

const STORED: MemberBankDetails = {memberId: 1, accountHolder: 'Sabine Hoffmann', iban: 'DE89370400440532013000', bic: null, updatedAt: '2026-10-07T17:42:00Z'}

const api = vi.hoisted(() => ({
    getOwnBank: vi.fn(),
    saveOwnBank: vi.fn(),
    removeOwnBank: vi.fn(async () => {}),
}))

vi.mock('@/api/finance', () => api)

const i18n = () => createI18n({legacy: false, locale: 'de-DE', messages: {'de-DE': deDE, en: {}}})

async function card() {
    const wrapper = mount(OwnBankCard, {props: {name: 'Sabine Hoffmann'}, global: {plugins: [i18n()], stubs: {Modal: {template: '<div><slot/></div>'}}}})
    await flushPromises()
    return wrapper
}

beforeEach(() => vi.clearAllMocks())

describe('the own bank details', () => {
    it('offers a form with the reader as the account holder while none are stored, and saves the IBAN compact', async () => {
        api.getOwnBank.mockResolvedValue(null)
        api.saveOwnBank.mockResolvedValue(STORED)
        const wrapper = await card()

        expect((wrapper.get('[data-testid="finance-own-bank-holder-input"]').element as HTMLInputElement).value).toBe('Sabine Hoffmann')
        await wrapper.get('[data-testid="finance-own-bank-iban-input"]').setValue('de89 3704 0044 0532 0130 00')
        await wrapper.get('[data-testid="finance-own-bank-save"]').trigger('click')
        await flushPromises()

        expect(api.saveOwnBank).toHaveBeenCalledWith({accountHolder: 'Sabine Hoffmann', iban: 'DE89370400440532013000', bic: null})
        expect(wrapper.get('[data-testid="finance-own-bank-iban"]').text()).toBe('DE89 3704 0044 0532 0130 00')
    })

    it('removes stored details only after asking', async () => {
        api.getOwnBank.mockResolvedValueOnce(STORED).mockResolvedValueOnce(null)
        const wrapper = await card()

        await wrapper.get('[data-testid="finance-own-bank-remove"]').trigger('click')
        expect(api.removeOwnBank).not.toHaveBeenCalled()
        await wrapper.findComponent(ConfirmDeleteModal).vm.$emit('confirm')
        await flushPromises()

        expect(api.removeOwnBank).toHaveBeenCalled()
        expect(wrapper.find('[data-testid="finance-own-bank-save"]').exists()).toBe(true)
    })

    it('points out a typo in the IBAN without refusing it', async () => {
        api.getOwnBank.mockResolvedValue(null)
        const wrapper = await card()
        await wrapper.get('[data-testid="finance-own-bank-iban-input"]').setValue('DE89370400440532013001')

        expect(wrapper.find('[data-testid="finance-own-bank-iban-input-doubt"]').exists()).toBe(true)
        expect(wrapper.get('[data-testid="finance-own-bank-save"]').attributes('disabled')).toBeUndefined()
    })
})
