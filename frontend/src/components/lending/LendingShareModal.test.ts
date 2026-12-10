/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {beforeEach, describe, expect, it, vi} from 'vitest'
import {flushPromises, mount} from '@vue/test-utils'
import LendingShareModal from './LendingShareModal.vue'
import {CapabilityType, ShareScope, type FederationGroupSummary} from '@/api/generated/schema'

const lendingApi = vi.hoisted(() => ({getShare: vi.fn(), setShare: vi.fn(), removeShare: vi.fn()}))
const federationApi = vi.hoisted(() => ({listPartners: vi.fn()}))
const api = vi.hoisted(() => ({federationGroups: {overview: vi.fn(), detail: vi.fn()}}))

vi.mock('@/api/lending', () => lendingApi)
vi.mock('@/api/federation', () => federationApi)
vi.mock('@/api', () => api)

const north = {
    uid: 'g-north', name: 'Kreis Nord', memberCount: 2, intendedCapabilities: [CapabilityType.INVENTORY_LEND],
} as FederationGroupSummary

async function opened() {
    const wrapper = mount(LendingShareModal, {
        props: {target: 'inventory', targetId: 7, targetName: 'Funkgeräte', modelValue: false},
        global: {stubs: {'font-awesome-icon': true, Modal: {template: '<div><slot/></div>'}}},
    })
    await flushPromises()
    await wrapper.setProps({modelValue: true})
    await flushPromises()
    return wrapper
}

/**
 * A lending entry can name federation groups next to single partners, each group with the entry's own decision or
 * one of its own.
 */
describe('LendingShareModal', () => {
    beforeEach(() => {
        vi.clearAllMocks()
        federationApi.listPartners.mockResolvedValue([])
        api.federationGroups.overview.mockResolvedValue({groups: [north], waiting: []})
        api.federationGroups.detail.mockResolvedValue({group: north, members: [], hostedHere: false})
        lendingApi.setShare.mockResolvedValue({})
    })

    it('reads the station\'s groups only once it is opened', async () => {
        lendingApi.getShare.mockResolvedValue({shared: false, grant: null, scope: null, partnerIds: [], groups: []})
        const wrapper = mount(LendingShareModal, {
            props: {target: 'inventory', targetId: 7, targetName: 'Funkgeräte', modelValue: false},
            global: {stubs: {'font-awesome-icon': true, Modal: {template: '<div><slot/></div>'}}},
        })
        await flushPromises()
        expect(api.federationGroups.overview).not.toHaveBeenCalled()

        await wrapper.setProps({modelValue: true})
        await flushPromises()
        expect(api.federationGroups.overview).toHaveBeenCalledTimes(1)
    })

    it('keeps a group and its own decision when saving', async () => {
        lendingApi.getShare.mockResolvedValue({
            shared: true, grant: 'GRANT', scope: ShareScope.SPECIFIC, partnerIds: [],
            groups: [{groupUid: 'g-north', grant: 'WITHHOLD'}],
        })
        const wrapper = await opened()

        expect(wrapper.find('[data-testid="lending-share-groups"]').text()).toContain('Kreis Nord')
        await wrapper.get('[data-testid="lending-share-save"]').trigger('click')

        expect(lendingApi.setShare).toHaveBeenCalledWith('inventory', 7, {
            grant: 'GRANT', scope: ShareScope.SPECIFIC, partnerIds: [],
            groups: [{groupUid: 'g-north', grant: 'WITHHOLD'}],
        })
    })

    it('adds a picked group with the entry\'s own decision', async () => {
        lendingApi.getShare.mockResolvedValue({
            shared: false, grant: null, scope: ShareScope.SPECIFIC, partnerIds: [], groups: [],
        })
        const wrapper = await opened()

        await wrapper.get('[data-testid="group-target-g-north"] input').setValue(true)
        await wrapper.get('[data-testid="lending-share-save"]').trigger('click')

        expect(lendingApi.setShare.mock.calls[0]?.[2].groups).toEqual([{groupUid: 'g-north', grant: null}])
    })

    it('sends no groups for a share with every partner', async () => {
        lendingApi.getShare.mockResolvedValue({
            shared: true, grant: 'GRANT', scope: ShareScope.ALL_PARTNERS, partnerIds: [],
            groups: [{groupUid: 'g-north', grant: null}],
        })
        const wrapper = await opened()

        expect(wrapper.find('[data-testid="lending-share-groups"]').exists()).toBe(false)
        await wrapper.get('[data-testid="lending-share-save"]').trigger('click')

        expect(lendingApi.setShare.mock.calls[0]?.[2].groups).toEqual([])
    })
})
