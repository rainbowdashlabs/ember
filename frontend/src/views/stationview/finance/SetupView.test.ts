/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {afterEach, beforeEach, describe, expect, it, vi} from 'vitest'
import {flushPromises, type VueWrapper} from '@vue/test-utils'
import {mountSuspended} from '@nuxt/test-utils/runtime'
import ConfirmDeleteModal from '@/components/feedback/ConfirmDeleteModal.vue'
import type {AccountSetup, FinanceHolder} from '@/api/generated/schema'
import {menuEntry} from '@/test/actionsMenu'
import {createAccountSetup, createAudience, createFinanceAccount, createFinanceHolder} from '@/test/mocks/factories'
import SetupView from './SetupView.vue'
import HolderPanel from './setupview/HolderPanel.vue'

const api = vi.hoisted(() => ({
    getFinanceSettings: vi.fn(async () => ({currentYear: 2026})),
    listReportableHolders: vi.fn(async () => []),
    listHolders: vi.fn(async (): Promise<FinanceHolder[]> => []),
    listAccountSetups: vi.fn(async (): Promise<AccountSetup[]> => []),
    listCategories: vi.fn(async () => []),
    removeHolder: vi.fn(async () => {}),
    removeAccount: vi.fn(async () => {}),
    setAccountArchived: vi.fn(async () => ({})),
    createHolder: vi.fn(),
    updateHolder: vi.fn(),
    createAccount: vi.fn(),
    updateAccount: vi.fn(),
}))

vi.mock('@/api/finance', () => api)
vi.mock('@/api/memberGroups', () => ({listGroups: vi.fn(async () => [])}))
vi.mock('@/api/userTags', () => ({listChoosableTags: vi.fn(async () => [])}))
vi.mock('@/api/stationMembers', () => ({listCompletions: vi.fn(async () => [])}))

let view: VueWrapper | null = null

afterEach(() => {
    view?.unmount()
    view = null
})

async function mountSetup(): Promise<VueWrapper> {
    view = await mountSuspended(SetupView)
    await flushPromises()
    return view
}

/**
 * Setting up holders and accounts: an account needs a holder first, an account naming nobody is
 * marked, archiving flips an account, and a refused removal shows why.
 */
describe('SetupView', () => {
    beforeEach(() => vi.clearAllMocks())

    it('asks for a holder before an account can be added', async () => {
        const wrapper = await mountSetup()

        expect(wrapper.find('[data-testid="finance-account-needs-holder"]').exists()).toBe(true)
        expect(wrapper.get('[data-testid="finance-account-create"]').attributes('disabled')).toBeDefined()
    })

    it('marks an account that names nobody, and only that one', async () => {
        api.listHolders.mockResolvedValueOnce([createFinanceHolder({id: 1})])
        api.listAccountSetups.mockResolvedValueOnce([
            createAccountSetup({account: createFinanceAccount({id: 10, holderId: 1})}),
            createAccountSetup({account: createFinanceAccount({id: 11, holderId: 1}), viewers: createAudience({memberIds: [4]})}),
        ])

        const wrapper = await mountSetup()

        expect(wrapper.find('[data-testid="finance-account-nobody-10"]').exists()).toBe(true)
        expect(wrapper.find('[data-testid="finance-account-nobody-11"]').exists()).toBe(false)
    })

    it('archives an account in use and loads the list again', async () => {
        api.listHolders.mockResolvedValue([createFinanceHolder({id: 1})])
        api.listAccountSetups.mockResolvedValue([createAccountSetup({account: createFinanceAccount({id: 10, holderId: 1})})])

        const wrapper = await mountSetup()
        await (await menuEntry(wrapper, 'finance-account-menu-10', 'finance-account-archive-10')).trigger('click')
        await flushPromises()

        expect(api.setAccountArchived).toHaveBeenCalledWith(10, true)
        expect(api.listAccountSetups).toHaveBeenCalledTimes(2)
    })

    it('shows why a holder that still holds accounts was not removed', async () => {
        api.listHolders.mockResolvedValue([createFinanceHolder({id: 1, name: 'Förderverein'})])
        api.removeHolder.mockRejectedValueOnce({response: {status: 409, data: {code: 'FI-003'}}})

        const wrapper = await mountSetup()
        await wrapper.findAll('[role="tab"]')[1]!.trigger('click')
        await wrapper.get('[data-testid="finance-holder-remove-1"]').trigger('click')
        await wrapper.findComponent(HolderPanel).findComponent(ConfirmDeleteModal).vm.$emit('confirm')
        await flushPromises()

        expect(api.removeHolder).toHaveBeenCalledWith(1)
        expect(wrapper.text()).toContain('Diesem Kontoinhaber gehören noch Konten, er wurde nicht entfernt')
    })

    it('shows why an account with bookings was not removed, and offers to archive it instead', async () => {
        api.listHolders.mockResolvedValue([createFinanceHolder({id: 1})])
        api.listAccountSetups.mockResolvedValue([createAccountSetup({account: createFinanceAccount({id: 10, holderId: 1})})])
        api.removeAccount.mockRejectedValueOnce({response: {status: 409, data: {code: 'FI-060'}}})

        const wrapper = await mountSetup()
        await (await menuEntry(wrapper, 'finance-account-menu-10', 'finance-account-remove-10')).trigger('click')
        expect(wrapper.findComponent(ConfirmDeleteModal).props('message')).toContain('Archiviere es dann stattdessen')
        await wrapper.findComponent(ConfirmDeleteModal).vm.$emit('confirm')
        await flushPromises()

        expect(wrapper.text()).toContain('Auf diesem Konto ist gebucht, es wurde nicht entfernt; archiviere es stattdessen')
        expect((await menuEntry(wrapper, 'finance-account-menu-10', 'finance-account-archive-10')).exists()).toBe(true)
    })
})
