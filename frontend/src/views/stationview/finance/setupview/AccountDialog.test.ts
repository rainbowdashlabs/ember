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
import {AccountKind, type AccountSetup} from '@/api/generated/schema'
import {createAccountSetup, createAudience, createFinanceAccount, createFinanceHolder} from '@/test/mocks/factories'
import AccountDialog from './AccountDialog.vue'

const api = vi.hoisted(() => ({
    createAccount: vi.fn(async () => ({})),
    updateAccount: vi.fn(async () => ({})),
}))

vi.mock('@/api/finance', () => api)

const i18n = () => createI18n({legacy: false, locale: 'de-DE', messages: {'de-DE': deDE, en: {}}})
const HOLDER = createFinanceHolder({id: 1, name: 'Förderverein'})
const CHOICES = {groups: [], tags: [], members: []}

function dialog(setup: AccountSetup | null = createAccountSetup({account: createFinanceAccount({id: 9, holderId: 1})}), onSaved = vi.fn()) {
    const wrapper = mount(AccountDialog, {
        props: {modelValue: true, setup, holders: [HOLDER], choices: CHOICES, onSaved},
        global: {plugins: [i18n()], stubs: {Modal: {template: '<div><slot/></div>'}, RestrictionPicker: true}},
    })
    return {wrapper, onSaved}
}

beforeEach(() => vi.clearAllMocks())

describe('the account dialog', () => {
    it('asks for the bank details of a bank account only', async () => {
        const {wrapper} = dialog(null)

        expect(wrapper.find('[data-testid="finance-account-iban"]').exists()).toBe(true)
        await wrapper.get('[data-testid="finance-account-kind"]').setValue(AccountKind.CASH)

        expect(wrapper.find('[data-testid="finance-account-iban"]').exists()).toBe(false)
    })

    it('warns while the account names nobody, and not once somebody keeps its books', () => {
        expect(dialog().wrapper.find('[data-testid="finance-account-nobody"]').exists()).toBe(true)

        const named = createAccountSetup({account: createFinanceAccount({holderId: 1}), bookkeepers: createAudience({memberIds: [3]})})
        expect(dialog(named).wrapper.find('[data-testid="finance-account-nobody"]').exists()).toBe(false)
    })

    it('saves a changed cash box without bank details and hands over to reload', async () => {
        const {wrapper, onSaved} = dialog()
        await wrapper.get('[data-testid="finance-account-name"]').setValue('Kasse Getränke')
        await wrapper.get('[data-testid="finance-account-submit"]').trigger('click')
        await flushPromises()

        expect(api.updateAccount).toHaveBeenCalledWith(9, expect.objectContaining({
            holderId: 1, name: 'Kasse Getränke', kind: AccountKind.CASH, iban: null, bic: null, bankName: null,
        }))
        expect(onSaved).toHaveBeenCalled()
    })

    it('opens an account to every member, which drops the warning that nobody sees it', async () => {
        const {wrapper} = dialog()
        expect(wrapper.find('[data-testid="finance-account-nobody"]').exists()).toBe(true)

        await wrapper.get('[data-testid="finance-account-open"] [role="switch"]').trigger('click')
        expect(wrapper.find('[data-testid="finance-account-nobody"]').exists()).toBe(false)

        await wrapper.get('[data-testid="finance-account-name"]').setValue('Kasse')
        await wrapper.get('[data-testid="finance-account-submit"]').trigger('click')
        await flushPromises()

        expect(api.updateAccount).toHaveBeenCalledWith(9, expect.objectContaining({openToMembers: true}))
    })
})
