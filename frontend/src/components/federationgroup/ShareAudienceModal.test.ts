/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {flushPromises, mount} from '@vue/test-utils'
import {beforeEach, describe, expect, it, vi} from 'vitest'
import ShareAudienceModal from './ShareAudienceModal.vue'
import {CapabilityType, ShareScope, type FederationGroupSummary, type ShareAudience} from '@/api/generated/schema'

const api = vi.hoisted(() => ({
    federation: {listPartners: vi.fn()},
    federationGroups: {overview: vi.fn(), detail: vi.fn()},
}))
vi.mock('@/api', () => api)

const north = {uid: 'g-north', name: 'Kreis Nord', memberCount: 2, intendedCapabilities: [CapabilityType.QUIZ_SHARE]} as FederationGroupSummary

async function modal(audience: ShareAudience | undefined) {
    const wrapper = mount(ShareAudienceModal, {
        props: {name: 'Atemschutz', capability: CapabilityType.QUIZ_SHARE, audience, modelValue: true},
        global: {stubs: {'font-awesome-icon': true, Modal: {template: '<div><slot/></div>'}}},
    })
    await flushPromises()
    return wrapper
}

/** A quiz catalog or a test protocol is shared through one dialog: nobody, every partner, or chosen groups and partners. */
describe('ShareAudienceModal', () => {
    beforeEach(() => {
        api.federation.listPartners.mockResolvedValue([])
        api.federationGroups.overview.mockResolvedValue({groups: [north], waiting: []})
        api.federationGroups.detail.mockResolvedValue({group: north, members: [], hostedHere: false})
    })

    it('starts from the current audience and saves it with its groups', async () => {
        const wrapper = await modal({itemId: 3, scope: ShareScope.SPECIFIC, partnerIds: [], groupUids: ['g-north']})

        await wrapper.get('[data-testid="share-audience-save"]').trigger('click')

        expect(wrapper.emitted('save')).toEqual([[{shared: true, scope: ShareScope.SPECIFIC, partnerIds: [], groupUids: ['g-north']}]])
    })

    it('starts unshared for an entry nobody shares', async () => {
        const wrapper = await modal(undefined)

        await wrapper.get('[data-testid="share-audience-save"]').trigger('click')

        expect(wrapper.emitted('save')?.[0]?.[0]).toMatchObject({shared: false})
    })

    it('drops chosen groups and partners for a share with every partner', async () => {
        const wrapper = await modal({itemId: 3, scope: ShareScope.ALL_PARTNERS, partnerIds: [], groupUids: []})

        await wrapper.get('[data-testid="share-audience-save"]').trigger('click')

        expect(wrapper.emitted('save')).toEqual([[{shared: true, scope: ShareScope.ALL_PARTNERS, partnerIds: [], groupUids: []}]])
    })
})
