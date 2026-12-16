/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {flushPromises, mount} from '@vue/test-utils'
import {beforeEach, describe, expect, it, vi} from 'vitest'
import DiscoveryGroups from './DiscoveryGroups.vue'
import {GroupJoinPolicy, type DiscoveredGroup} from '@/api/generated/schema'

const askFromDiscovery = vi.fn()

vi.mock('@/api/federationGroups', () => ({
    askFromDiscovery: (...args: unknown[]) => askFromDiscovery(...args),
}))

function group(uid: string, policy: GroupJoinPolicy, member = false): DiscoveredGroup {
    return {
        groupUid: uid,
        name: `Gruppe ${uid}`,
        description: '',
        logoUrl: null,
        memberCount: 2,
        intendedCapabilities: [],
        joinPolicy: policy,
        hostStationName: 'Wache Nord',
        instance: 'abc',
        instanceHost: 'fern.example',
        member,
    }
}

/**
 * The groups the directory lists: asking to join one that takes requests, an invite needed for one that does not,
 * and nothing to ask for a group the station is already in.
 */
describe('DiscoveryGroups', () => {
    beforeEach(() => {
        document.body.innerHTML = ''
        askFromDiscovery.mockReset()
    })

    it('asks to join with a message and shows an invite is needed where one is', async () => {
        askFromDiscovery.mockResolvedValue({groupUid: 'a', joined: false, requestId: 1})
        const open = group('a', GroupJoinPolicy.REQUEST)
        const view = mount(DiscoveryGroups, {
            attachTo: document.body,
            props: {groups: [open, group('b', GroupJoinPolicy.INVITE), group('c', GroupJoinPolicy.REQUEST, true)]},
        })

        expect(view.get('[data-testid="discovery-group-b"]').text()).toContain('Nur mit Einladung')
        expect(view.find('[data-testid="discovery-group-ask-b"]').exists()).toBe(false)
        expect(view.find('[data-testid="discovery-group-ask-c"]').exists()).toBe(false)

        await view.get('[data-testid="discovery-group-ask-a"]').trigger('click')
        await flushPromises()
        const message = document.body.querySelector<HTMLTextAreaElement>('textarea')!
        message.value = 'Hallo'
        message.dispatchEvent(new Event('input'))
        await flushPromises()
        document.body.querySelector<HTMLButtonElement>('[data-testid="discovery-group-send"]')!.click()
        await flushPromises()

        expect(askFromDiscovery).toHaveBeenCalledWith(open, 'Hallo')
        expect(view.emitted('asked')).toHaveLength(1)
        expect(view.find('[data-testid="discovery-group-asked-a"]').exists()).toBe(true)
        expect(view.find('[data-testid="discovery-group-ask-a"]').exists()).toBe(false)
        expect(view.find('[data-testid="discovery-group-member-c"]').exists()).toBe(true)
        view.unmount()
    })
})
