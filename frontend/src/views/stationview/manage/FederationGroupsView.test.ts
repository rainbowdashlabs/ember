/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {flushPromises, mount} from '@vue/test-utils'
import {beforeEach, describe, expect, it, vi} from 'vitest'
import {ref} from 'vue'
import FederationGroupsView from './FederationGroupsView.vue'
import {DiscoveryVisibility, GroupJoinPolicy, GroupRole, type StationFederationGroups} from '@/api/generated/schema'

const overview = vi.fn()
const join = vi.fn()
const push = vi.fn()
const managesFederation = ref(true)

vi.mock('@/api/federationGroups', () => ({
    overview: () => overview(),
    join: (...args: unknown[]) => join(...args),
    create: vi.fn(),
}))

vi.mock('@/composables/useSession', () => ({
    useSession: () => ({loaded: ref(true), canManageFederation: () => managesFederation.value}),
}))

vi.mock('vue-router', async (original) => ({
    ...await original<typeof import('vue-router')>(),
    useRouter: () => ({push}),
}))

function groups(): StationFederationGroups {
    return {
        groups: [{
            uid: '11111111-1111-4111-8111-111111111111',
            name: 'Kreisverbund',
            description: '',
            logoUrl: null,
            role: GroupRole.MANAGER,
            hostStationName: 'Wache Nord',
            hostInstance: 'fern.example',
            memberCount: 4,
            joinPolicy: GroupJoinPolicy.REQUEST,
            discoveryVisibility: DiscoveryVisibility.PUBLIC,
            intendedCapabilities: [],
            groupCode: 'ember-group-a-b',
            hosting: true,
            handover: {stationName: 'Wache Neu', since: '2026-12-05T10:00:00Z'},
        }],
        waiting: [{groupUid: '22222222-2222-4222-8222-222222222222', groupName: null, hostInstance: 'weit.example',
            since: '2026-12-01T10:00:00Z'}],
    }
}

/**
 * The station's federation groups: its groups with role and host, its open requests to join, and creating or
 * joining a group for those with the federation permission.
 */
describe('FederationGroupsView', () => {
    function page() {
        return mount(FederationGroupsView, {
            attachTo: document.body,
            global: {stubs: {ViewContent: {template: '<div><slot/></div>'}}},
        })
    }

    beforeEach(() => {
        document.body.innerHTML = ''
        overview.mockReset().mockResolvedValue(groups())
        join.mockReset()
        managesFederation.value = true
    })

    it('lists the groups with their role and host and the requests that still wait', async () => {
        const view = page()
        await flushPromises()

        expect(view.text()).toContain('Kreisverbund')
        expect(view.text()).toContain('fern.example')
        expect(view.text()).toContain('Verwaltend')
        expect(view.text()).toContain('Gruppe auf weit.example')
        expect(view.text()).toContain('Übergabe läuft')
    })

    it('offers creating and joining only with the federation permission', async () => {
        managesFederation.value = false
        const view = page()
        await flushPromises()

        expect(view.find('[data-testid="group-create"]').exists()).toBe(false)
        expect(view.find('[data-testid="group-join"]').exists()).toBe(false)
    })

    it('enters a code with its message and shows that the request is sent', async () => {
        join.mockResolvedValue({groupUid: 'x', joined: false, requestId: 3})
        const view = page()
        await flushPromises()

        await view.get('[data-testid="group-join"]').trigger('click')
        await flushPromises()
        const code = document.body.querySelector<HTMLInputElement>('[data-testid="group-code"]')!
        code.value = 'ember-group-a-b'
        code.dispatchEvent(new Event('input'))
        const message = document.body.querySelector<HTMLTextAreaElement>('textarea')!
        message.value = 'Hallo'
        message.dispatchEvent(new Event('input'))
        await flushPromises()
        document.body.querySelector<HTMLButtonElement>('[data-testid="group-join-submit"]')!.click()
        await flushPromises()

        expect(join).toHaveBeenCalledWith('ember-group-a-b', 'Hallo')
        expect(view.text()).toContain('Die Beitrittsanfrage ist gesendet')
        view.unmount()
    })
})
