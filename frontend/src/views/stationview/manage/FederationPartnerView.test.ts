/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {flushPromises, mount} from '@vue/test-utils'
import {beforeEach, describe, expect, it, vi} from 'vitest'
import {ref} from 'vue'
import FederationPartnerView from './FederationPartnerView.vue'
import {
    DiscoveryVisibility,
    FederationStatus,
    GroupJoinPolicy,
    GroupRole,
    type FederationGroupRef,
    type PartnerResponse,
} from '@/api/generated/schema'

const push = vi.fn()
const getPartner = vi.fn()
const overview = vi.fn()
const leave = vi.fn()
const endFederation = vi.fn()

vi.mock('@/api/federation', () => ({
    getPartner: (...args: unknown[]) => getPartner(...args),
    getCapabilities: () => Promise.resolve([]),
    getFederationInfo: () => Promise.resolve({contract: null}),
    endFederation: (...args: unknown[]) => endFederation(...args),
}))

vi.mock('@/api/federationGroups', () => ({
    overview: () => overview(),
    leave: (...args: unknown[]) => leave(...args),
}))

vi.mock('@/composables/useSession', () => ({
    useSession: () => ({loaded: ref(true)}),
}))

vi.mock('vue-router', async (original) => ({
    ...await original<typeof import('vue-router')>(),
    useRoute: () => ({params: {id: '7'}}),
    useRouter: () => ({push}),
}))

const HELD: FederationGroupRef = {uid: '11111111-1111-4111-8111-111111111111', name: 'Kreisverbund'}
const HOSTED: FederationGroupRef = {uid: '22222222-2222-4222-8222-222222222222', name: 'Eigene Gruppe'}

function partner(groups: FederationGroupRef[]): PartnerResponse {
    return {
        partnerStationName: 'Wache Nachbar',
        groups,
        partner: {
            id: 7, stationId: 'here', partnerStationId: 'there', inviteCode: null, publicKey: null,
            partnerPublicKey: null, status: FederationStatus.ACTIVE, federationContract: null,
            createdAt: '2026-12-01T10:00:00Z', updatedAt: '2026-12-01T10:00:00Z', remoteHost: null,
            partnerStationName: 'Wache Nachbar', clusterManaged: false, clusterHome: false, direct: false, remote: false,
        },
    }
}

function summary(group: FederationGroupRef, hosting: boolean) {
    return {
        uid: group.uid, name: group.name, description: '', logoUrl: null, role: GroupRole.MANAGER,
        hostStationName: 'Wache Hier', hostInstance: null, memberCount: 2, joinPolicy: GroupJoinPolicy.REQUEST,
        discoveryVisibility: DiscoveryVisibility.NONE, intendedCapabilities: [], groupCode: 'code', hosting,
        handover: null,
    }
}

/**
 * The partner page while a federation group holds the pair: the groups are shown, and leaving a group the station
 * does not host takes the place of ending the pair.
 */
describe('FederationPartnerView with groups', () => {
    function page() {
        return mount(FederationPartnerView, {
            attachTo: document.body,
            global: {stubs: {ViewContent: {template: '<div><slot/></div>'}}},
        })
    }

    beforeEach(() => {
        document.body.innerHTML = ''
        push.mockReset()
        leave.mockReset().mockResolvedValue(undefined)
        overview.mockReset().mockResolvedValue({groups: [summary(HELD, false), summary(HOSTED, true)], waiting: []})
    })

    it('ends a pair no group holds as before', async () => {
        getPartner.mockResolvedValue(partner([]))
        const view = page()
        await flushPromises()

        expect(view.html()).toContain('Beenden')
        expect(view.find('[data-testid="partner-leave-group-trigger"]').exists()).toBe(false)
        view.unmount()
    })

    it('offers leaving the groups the station does not host in place of ending the pair', async () => {
        getPartner.mockResolvedValue(partner([HELD, HOSTED]))
        const view = page()
        await flushPromises()

        expect(view.get('[data-testid="partner-groups"]').text()).toContain('Kreisverbund')
        expect(view.html()).not.toContain('Beenden')
        await view.get('[data-testid="partner-leave-group-trigger"]').trigger('click')
        await flushPromises()
        const entries = [...document.body.querySelectorAll<HTMLButtonElement>('[role="menu"] button')]
        expect(entries.map(entry => entry.textContent?.trim())).toEqual(['Kreisverbund verlassen'])

        entries[0]!.click()
        await flushPromises()
        expect(leave).not.toHaveBeenCalled()
        document.body.querySelector<HTMLButtonElement>('[data-testid="partner-leave-confirm"]')!.click()
        await flushPromises()

        expect(leave).toHaveBeenCalledWith(HELD.uid)
        expect(push).toHaveBeenCalledWith({name: 'station-federation-groups'})
        view.unmount()
    })
})
