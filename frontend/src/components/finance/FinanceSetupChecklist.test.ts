/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {beforeEach, describe, expect, it, vi} from 'vitest'
import {flushPromises, mount, RouterLinkStub} from '@vue/test-utils'
import {createI18n} from 'vue-i18n'
import deDE from '@/i18n/de-DE'
import type {FinanceChecklist} from '@/api/generated/schema'
import FinanceSetupChecklist from './FinanceSetupChecklist.vue'

const reader = vi.hoisted(() => ({manages: true, financeOn: true, managesMembers: true}))

const api = vi.hoisted(() => ({getFinanceChecklist: vi.fn()}))

vi.mock('@/api/finance', () => api)

vi.mock('@/composables/useSession', () => ({
    useSession: () => ({
        hasPermission: (permission: string) => permission === 'FINANCE_MANAGER' && reader.manages,
        isModuleEnabled: (module: string) => module === 'FINANCE' && reader.financeOn,
        canManageMembers: () => reader.managesMembers,
    }),
}))

const OPEN: FinanceChecklist = {holder: true, account: true, bookkeepers: false, reimburse: true}
const DONE: FinanceChecklist = {holder: true, account: true, bookkeepers: true, reimburse: true}

const i18n = () => createI18n({legacy: false, locale: 'de-DE', messages: {'de-DE': deDE, en: {}}})

async function checklist(untilDone = false) {
    const wrapper = mount(FinanceSetupChecklist, {
        props: {untilDone},
        global: {plugins: [i18n()], stubs: {NuxtLink: RouterLinkStub}},
    })
    await flushPromises()
    return wrapper
}

beforeEach(() => {
    vi.clearAllMocks()
    reader.manages = true
    reader.financeOn = true
    reader.managesMembers = true
})

/** The finance setup checklist: a mark and a link per step, for finance managers only. */
describe('the finance setup checklist', () => {
    it('marks each step and links it to where it is done', async () => {
        api.getFinanceChecklist.mockResolvedValue(OPEN)
        const wrapper = await checklist()

        expect(wrapper.get('[data-step="bookkeepers"]').attributes('data-done')).toBe('false')
        expect(wrapper.get('[data-step="holder"]').attributes('data-done')).toBe('true')
        expect(wrapper.get('[data-step="bookkeepers"]').text()).toContain('Jedes Konto hat einen Kassenwart')
        expect(wrapper.findAllComponents(RouterLinkStub).map(link => link.props('to'))).toContainEqual({name: 'members-type-permissions'})
    })

    it('shows the permissions step without a link to a reader who cannot manage members', async () => {
        reader.managesMembers = false
        api.getFinanceChecklist.mockResolvedValue(OPEN)
        const wrapper = await checklist()

        const targets = wrapper.findAllComponents(RouterLinkStub).map(link => link.props('to'))
        expect(targets).not.toContainEqual({name: 'members-type-permissions'})
        expect(targets).toHaveLength(3)
        expect(wrapper.get('[data-step="reimburse"]').text()).toContain('Erstattungen beantragen')
    })

    it('shrinks to a line on the setup page once everything is done, unfolds on a click, and leaves the overview then', async () => {
        api.getFinanceChecklist.mockResolvedValue(DONE)

        const setup = await checklist()
        expect(setup.get('[data-testid="finance-setup-done"]').text()).toContain('Alles eingerichtet.')
        expect(setup.find('[data-testid="finance-setup-checklist"]').exists()).toBe(false)
        await setup.get('[data-testid="finance-setup-done"]').trigger('click')
        expect(setup.find('[data-testid="finance-setup-checklist"]').exists()).toBe(true)
        const overview = await checklist(true)
        expect(overview.find('[data-testid="finance-setup-checklist"]').exists()).toBe(false)
        expect(overview.find('[data-testid="finance-setup-done"]').exists()).toBe(false)
    })

    it('shows nothing and asks nothing of a reader who does not manage finances', async () => {
        reader.manages = false
        const wrapper = await checklist()

        expect(api.getFinanceChecklist).not.toHaveBeenCalled()
        expect(wrapper.find('[data-testid="finance-setup-checklist"]').exists()).toBe(false)
    })

    it('shows nothing while finance is off', async () => {
        reader.financeOn = false
        const wrapper = await checklist()

        expect(api.getFinanceChecklist).not.toHaveBeenCalled()
        expect(wrapper.find('[data-testid="finance-setup-checklist"]').exists()).toBe(false)
    })

    it('reads the steps again when the page raises its count after a change', async () => {
        api.getFinanceChecklist.mockResolvedValueOnce(OPEN).mockResolvedValueOnce(DONE)
        const wrapper = await checklist()

        await wrapper.setProps({refresh: 1})
        await flushPromises()

        expect(api.getFinanceChecklist).toHaveBeenCalledTimes(2)
        expect(wrapper.find('[data-testid="finance-setup-done"]').exists()).toBe(true)
        await wrapper.get('[data-testid="finance-setup-done"]').trigger('click')
        expect(wrapper.get('[data-step="bookkeepers"]').attributes('data-done')).toBe('true')
    })
})
