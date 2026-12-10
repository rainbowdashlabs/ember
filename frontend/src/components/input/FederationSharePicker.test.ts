/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {flushPromises, mount} from '@vue/test-utils'
import {beforeEach, describe, expect, it, vi} from 'vitest'
import FederationSharePicker from './FederationSharePicker.vue'
import {CapabilityType, ShareScope, type FederationGroupSummary, type PartnerResponse} from '@/api/generated/schema'

const api = vi.hoisted(() => ({federationGroups: {overview: vi.fn(), detail: vi.fn()}}))
vi.mock('@/api', () => api)

const north = {uid: 'g-north', name: 'Kreis Nord', memberCount: 2, intendedCapabilities: [CapabilityType.NEWS_SHARE]} as FederationGroupSummary
const partner = {partner: {id: 4, status: 'ACTIVE'}, partnerStationName: 'FF Weststadt', groups: []} as unknown as PartnerResponse

async function picker(scope: string, extra: Record<string, unknown> = {}) {
    const wrapper = mount(FederationSharePicker, {
        props: {shared: true, scope, partnerIds: [], groupUids: [], partners: [partner], ...extra},
        global: {stubs: {'font-awesome-icon': true}},
    })
    await flushPromises()
    return wrapper
}

/** A share goes to every partner, or to chosen federation groups and partners, the groups listed first. */
describe('FederationSharePicker', () => {
    beforeEach(() => {
        api.federationGroups.overview.mockResolvedValue({groups: [north], waiting: []})
        api.federationGroups.detail.mockResolvedValue({group: north, members: [], hostedHere: false})
    })

    it('lists the groups before the single partners for a chosen share', async () => {
        const wrapper = await picker(ShareScope.SPECIFIC)

        const html = wrapper.html()
        expect(html.indexOf('Kreis Nord')).toBeGreaterThan(-1)
        expect(html.indexOf('Kreis Nord')).toBeLessThan(html.indexOf('FF Weststadt'))
    })

    it('offers no groups for a share with every partner', async () => {
        const wrapper = await picker(ShareScope.ALL_PARTNERS)

        expect(wrapper.find('[data-testid="group-target-list"]').exists()).toBe(false)
    })

    it('hands a picked group to the share', async () => {
        const wrapper = await picker(ShareScope.SPECIFIC)

        await wrapper.get('[data-testid="group-target-g-north"] input').setValue(true)

        expect(wrapper.emitted('update:groupUids')?.at(-1)).toEqual([['g-north']])
    })

    it('lists the picked groups and partners where the reader may not change the share', async () => {
        const wrapper = await picker(ShareScope.SPECIFIC, {disabled: true, groupUids: ['g-north'], partnerIds: [4]})

        expect(wrapper.text()).toContain('Kreis Nord, FF Weststadt')
    })

    it('offers partners alone where the station is in no group', async () => {
        api.federationGroups.overview.mockResolvedValue({groups: [], waiting: []})
        const wrapper = await picker(ShareScope.SPECIFIC)

        expect(wrapper.find('[data-testid="group-target-list"]').exists()).toBe(false)
        expect(wrapper.text()).toContain('FF Weststadt')
    })
})
