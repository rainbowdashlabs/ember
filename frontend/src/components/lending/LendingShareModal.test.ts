/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {flushPromises, mount} from '@vue/test-utils'
import {createI18n} from 'vue-i18n'
import {beforeEach, describe, expect, it, vi} from 'vitest'
import LendingShareModal from './LendingShareModal.vue'
import {CapabilityType, ShareScope, type FederationGroupSummary} from '@/api/generated/schema'

const getShare = vi.fn()
const setShare = vi.fn()
vi.mock('@/api/lending', () => ({
    getShare: (...args: unknown[]) => getShare(...args),
    setShare: (...args: unknown[]) => setShare(...args),
    removeShare: vi.fn(),
}))
const listPartners = vi.fn()
vi.mock('@/api/federation', () => ({listPartners: () => listPartners()}))
const api = vi.hoisted(() => ({federationGroups: {overview: vi.fn(), detail: vi.fn()}}))
vi.mock('@/api', () => api)

const north = {
    uid: 'g-north', name: 'Kreis Nord', memberCount: 2, intendedCapabilities: [CapabilityType.INVENTORY_LEND],
} as FederationGroupSummary

const i18n = createI18n({legacy: false, locale: 'de-DE', messages: {'de-DE': {}, en: {}}, missingWarn: false, fallbackWarn: false})
const global = {plugins: [i18n], stubs: {'font-awesome-icon': true, Modal: {template: '<div><slot/></div>'}}}

async function dialog(audience?: 'PARTNERS' | 'MEMBERS' | 'PUBLIC') {
    const wrapper = mount(LendingShareModal, {props: {modelValue: false, target: 'inventory', targetId: 7, targetName: 'Zelte', audience}, global})
    await wrapper.setProps({modelValue: true})
    await flushPromises()
    return wrapper
}

/** The share dialog sets the rule of one level; only partner stations can be chosen one by one. */
describe('LendingShareModal', () => {
    beforeEach(() => {
        getShare.mockReset().mockResolvedValue({shared: false, grant: null, scope: null, partnerIds: [], groups: []})
        setShare.mockReset().mockResolvedValue({})
        listPartners.mockReset().mockResolvedValue([])
        api.federationGroups.overview.mockReset().mockResolvedValue({groups: [north], waiting: []})
        api.federationGroups.detail.mockReset().mockResolvedValue({group: north, members: [], hostedHere: false})
    })

    it('sets the members\' rule for everybody at the level, without asking for partners', async () => {
        const wrapper = await dialog('MEMBERS')

        expect(listPartners).not.toHaveBeenCalled()
        expect(wrapper.find('[data-testid="lending-share-scope"]').exists()).toBe(false)
        expect(wrapper.find('[data-testid="lending-share-modal-level-PUBLIC"]').exists()).toBe(false)
        await wrapper.get('[data-testid="lending-share-save"]').trigger('click')
        await flushPromises()
        expect(setShare).toHaveBeenCalledWith('inventory', 7, {grant: 'GRANT', scope: 'ALL_PARTNERS', partnerIds: [], groups: []}, 'MEMBERS')
    })

    it('switches between the three levels where it is given none', async () => {
        const wrapper = await dialog()
        expect(getShare).toHaveBeenLastCalledWith('inventory', 7, 'PARTNERS')
        expect(wrapper.find('[data-testid="lending-share-scope"]').exists()).toBe(true)

        await wrapper.get('[data-testid="lending-share-modal-level-PUBLIC"]').trigger('click')
        await flushPromises()
        expect(getShare).toHaveBeenLastCalledWith('inventory', 7, 'PUBLIC')
        expect(wrapper.find('[data-testid="lending-share-scope"]').exists()).toBe(false)
    })

    it('keeps the level clicked last when an older answer arrives after it', async () => {
        const wrapper = await dialog()
        const pending: Record<string, () => void> = {}
        getShare.mockImplementation((_target: string, _id: number, audience: string) => new Promise(resolve => {
            pending[audience] = () => resolve(audience === 'MEMBERS'
                ? {shared: true, grant: 'WITHHOLD', scope: 'ALL_PARTNERS', partnerIds: [], groups: []}
                : {shared: true, grant: 'GRANT', scope: 'ALL_PARTNERS', partnerIds: [], groups: []})
        }))

        await wrapper.get('[data-testid="lending-share-modal-level-MEMBERS"]').trigger('click')
        await wrapper.get('[data-testid="lending-share-modal-level-PUBLIC"]').trigger('click')
        await flushPromises()
        pending.PUBLIC!()
        await flushPromises()
        pending.MEMBERS!()
        await flushPromises()

        await wrapper.get('[data-testid="lending-share-save"]').trigger('click')
        await flushPromises()
        expect(setShare).toHaveBeenLastCalledWith('inventory', 7, {grant: 'GRANT', scope: 'ALL_PARTNERS', partnerIds: [], groups: []}, 'PUBLIC')
    })

    it('reads the station\'s groups only once it is opened', async () => {
        const wrapper = mount(LendingShareModal, {props: {modelValue: false, target: 'inventory', targetId: 7, targetName: 'Zelte'}, global})
        await flushPromises()
        expect(api.federationGroups.overview).not.toHaveBeenCalled()

        await wrapper.setProps({modelValue: true})
        await flushPromises()
        expect(api.federationGroups.overview).toHaveBeenCalledTimes(1)
    })

    it('keeps a group and its own decision when saving', async () => {
        getShare.mockResolvedValue({
            shared: true, grant: 'GRANT', scope: ShareScope.SPECIFIC, partnerIds: [],
            groups: [{groupUid: 'g-north', grant: 'WITHHOLD'}],
        })
        const wrapper = await dialog('PARTNERS')

        expect(wrapper.find('[data-testid="lending-share-groups"]').text()).toContain('Kreis Nord')
        await wrapper.get('[data-testid="lending-share-save"]').trigger('click')
        await flushPromises()

        expect(setShare).toHaveBeenCalledWith('inventory', 7, {
            grant: 'GRANT', scope: ShareScope.SPECIFIC, partnerIds: [],
            groups: [{groupUid: 'g-north', grant: 'WITHHOLD'}],
        }, 'PARTNERS')
    })

    it('adds a picked group with the entry\'s own decision', async () => {
        getShare.mockResolvedValue({shared: false, grant: null, scope: ShareScope.SPECIFIC, partnerIds: [], groups: []})
        const wrapper = await dialog('PARTNERS')

        await wrapper.get('[data-testid="group-target-g-north"] input').setValue(true)
        await wrapper.get('[data-testid="lending-share-save"]').trigger('click')
        await flushPromises()

        expect(setShare.mock.calls[0]?.[2].groups).toEqual([{groupUid: 'g-north', grant: null}])
    })

    it('sends no groups for a share with every partner or for the members', async () => {
        getShare.mockResolvedValue({
            shared: true, grant: 'GRANT', scope: ShareScope.ALL_PARTNERS, partnerIds: [],
            groups: [{groupUid: 'g-north', grant: null}],
        })
        const wrapper = await dialog('PARTNERS')

        expect(wrapper.find('[data-testid="lending-share-groups"]').exists()).toBe(false)
        await wrapper.get('[data-testid="lending-share-save"]').trigger('click')
        await flushPromises()
        expect(setShare.mock.calls[0]?.[2].groups).toEqual([])
    })
})
