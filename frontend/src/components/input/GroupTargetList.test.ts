/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {flushPromises, mount} from '@vue/test-utils'
import {beforeEach, describe, expect, it, vi} from 'vitest'
import GroupTargetList from './GroupTargetList.vue'
import {CapabilityType, type FederationGroupMember, type FederationGroupSummary} from '@/api/generated/schema'

const api = vi.hoisted(() => ({
    federationGroups: {overview: vi.fn(), detail: vi.fn()},
}))
vi.mock('@/api', () => api)

function group(uid: string, name: string, intended: CapabilityType[]): FederationGroupSummary {
    return {
        uid, name, description: '', logoUrl: null, role: 'MEMBER', hostStationName: 'Wache', hostInstance: null,
        memberCount: 3, joinPolicy: 'REQUEST', discoveryVisibility: 'NONE', intendedCapabilities: intended, groupCode: 'X',
    } as unknown as FederationGroupSummary
}

function member(stationUid: string, stationName: string, pair: FederationGroupMember['pair'], self = false): FederationGroupMember {
    return {stationUid, stationName, instance: null, role: 'MEMBER', joinedAt: '2026-01-01T00:00:00Z', self, pair, reason: null, notPaired: false, host: false}
}

const north = group('g-north', 'Kreis Nord', [CapabilityType.EVENT_SHARE])
const south = group('g-south', 'Kreis Süd', [CapabilityType.KB_SHARE])

function list(picked: string[]) {
    return mount(GroupTargetList, {
        props: {groups: [north, south], capability: CapabilityType.EVENT_SHARE, modelValue: picked},
        global: {stubs: {'font-awesome-icon': true}},
    })
}

/**
 * A share picks federation groups by checkbox. A picked group shows who it reaches right now, and a group not meant
 * for the kind of share is still offered but marked.
 */
describe('GroupTargetList', () => {
    beforeEach(() => {
        api.federationGroups.detail.mockReset()
        api.federationGroups.detail.mockResolvedValue({
            group: north, hostedHere: false,
            members: [
                member('s-self', 'Eigene Wache', null, true),
                member('s-paired', 'FF Nordstadt', 'PAIRED'),
                member('s-paused', 'FF Pause', 'PAUSED'),
            ],
        })
    })

    it('offers every group of the station and marks one not meant for the share', () => {
        const wrapper = list([])

        expect(wrapper.find('[data-testid="group-target-g-north"]').text()).toContain('Kreis Nord')
        expect(wrapper.find('[data-testid="group-target-g-north"] [data-testid="group-not-intended"]').exists()).toBe(false)
        expect(wrapper.find('[data-testid="group-target-g-south"] [data-testid="group-not-intended"]').exists()).toBe(true)
    })

    it('adds and removes a group through its checkbox', async () => {
        const wrapper = list(['g-north'])

        await wrapper.get('[data-testid="group-target-g-south"] input').setValue(true)
        expect(wrapper.emitted('update:modelValue')?.at(-1)).toEqual([['g-north', 'g-south']])

        await wrapper.get('[data-testid="group-target-g-north"] input').setValue(false)
        expect(wrapper.emitted('update:modelValue')?.at(-1)).toEqual([['g-south']])
    })

    it('shows the members of a picked group, the paired ones as reached and the others crossed out', async () => {
        const wrapper = list(['g-north'])
        await flushPromises()

        expect(api.federationGroups.detail).toHaveBeenCalledWith('g-north')
        const members = wrapper.get('[data-testid="group-target-g-north"] [data-testid="group-target-members"]')
        expect(members.text()).not.toContain('Eigene Wache')
        expect(members.get('[data-testid="group-member-s-paired"]').classes()).not.toContain('line-through')
        expect(members.get('[data-testid="group-member-s-paused"]').classes()).toContain('line-through')
        expect(wrapper.find('[data-testid="group-target-g-south"] [data-testid="group-target-members"]').exists()).toBe(false)
    })
})
