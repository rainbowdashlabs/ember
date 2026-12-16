/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {flushPromises, mount} from '@vue/test-utils'
import {beforeEach, describe, expect, it, vi} from 'vitest'
import BoardFederationGroupTargets from './BoardFederationGroupTargets.vue'
import {CapabilityType, StationUserType, type FederationGroupSummary, type FederationGroupTargetResponse} from '@/api/generated/schema'

const api = vi.hoisted(() => ({federationGroups: {overview: vi.fn(), detail: vi.fn()}}))
vi.mock('@/api', () => api)

const north = {uid: 'g-north', name: 'Kreis Nord', memberCount: 2, intendedCapabilities: [CapabilityType.BOARD_SHARE]} as FederationGroupSummary

async function targets(value: FederationGroupTargetResponse[]) {
    const wrapper = mount(BoardFederationGroupTargets, {
        props: {modelValue: value},
        global: {stubs: {'font-awesome-icon': true}},
    })
    await flushPromises()
    return wrapper
}

/** A board goes to federation groups, each with its own mode and user type. */
describe('BoardFederationGroupTargets', () => {
    beforeEach(() => {
        api.federationGroups.overview.mockResolvedValue({groups: [north], waiting: []})
        api.federationGroups.detail.mockResolvedValue({group: north, members: [], hostedHere: false})
    })

    it('adds a picked group as read only for members', async () => {
        const wrapper = await targets([])

        await wrapper.get('[data-testid="group-target-g-north"] input').setValue(true)

        expect(wrapper.emitted('update:modelValue')?.at(-1)).toEqual([[
            {groupUid: 'g-north', shareMode: 'READ_ONLY', requiredUserType: StationUserType.MEMBER},
        ]])
    })

    it('sets the mode of a picked group on its target', async () => {
        const target: FederationGroupTargetResponse = {groupUid: 'g-north', shareMode: 'READ_ONLY', requiredUserType: StationUserType.MEMBER}
        const wrapper = await targets([target])

        await wrapper.get('[data-testid="federation-target-mode"]').setValue('FULL')

        expect(target.shareMode).toBe('FULL')
    })

    it('takes a group off when it is unpicked', async () => {
        const wrapper = await targets([{groupUid: 'g-north', shareMode: 'FULL', requiredUserType: StationUserType.TEAM}])

        await wrapper.get('[data-testid="group-target-g-north"] input').setValue(false)

        expect(wrapper.emitted('update:modelValue')?.at(-1)).toEqual([[]])
    })
})
