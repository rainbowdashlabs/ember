/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {flushPromises, mount} from '@vue/test-utils'
import {beforeEach, describe, expect, it, vi} from 'vitest'
import {ref} from 'vue'
import FederationGroupView from './FederationGroupView.vue'
import {
    DiscoveryVisibility,
    FederationGroupNotPairedReason,
    FederationGroupPairState,
    GroupJoinPolicy,
    GroupRole,
    type FederationGroupDetail,
} from '@/api/generated/schema'

const UID = '11111111-1111-4111-8111-111111111111'
const OTHER = '33333333-3333-4333-8333-333333333333'

const push = vi.fn()
const api = {
    detail: vi.fn(),
    issueInvite: vi.fn(),
    remove: vi.fn(),
    leave: vi.fn(),
    dissolve: vi.fn(),
    requests: vi.fn(),
    invites: vi.fn(),
    bans: vi.fn(),
    setNotPaired: vi.fn(),
    handOver: vi.fn(),
    accept: vi.fn(),
}
const managesFederation = ref(true)

vi.mock('@/api/federationGroups', () => ({
    detail: (...args: unknown[]) => api.detail(...args),
    requests: (...args: unknown[]) => api.requests(...args),
    invites: (...args: unknown[]) => api.invites(...args),
    bans: (...args: unknown[]) => api.bans(...args),
    setNotPaired: (...args: unknown[]) => api.setNotPaired(...args),
    handOver: (...args: unknown[]) => api.handOver(...args),
    accept: (...args: unknown[]) => api.accept(...args),
    issueInvite: (...args: unknown[]) => api.issueInvite(...args),
    remove: (...args: unknown[]) => api.remove(...args),
    leave: (...args: unknown[]) => api.leave(...args),
    dissolve: (...args: unknown[]) => api.dissolve(...args),
}))

vi.mock('@/composables/useSession', () => ({
    useSession: () => ({loaded: ref(true), canManageFederation: () => managesFederation.value}),
}))

vi.mock('vue-router', async (original) => ({
    ...await original<typeof import('vue-router')>(),
    useRoute: () => ({params: {uid: UID}}),
    useRouter: () => ({push}),
}))

function detail(role: GroupRole, hostedHere = true): FederationGroupDetail {
    return {
        hostedHere,
        group: {
            uid: UID,
            name: 'Kreisverbund',
            description: 'Alle Wehren',
            logoUrl: null,
            role,
            hostStationName: 'Wache Nord',
            hostInstance: null,
            memberCount: 3,
            joinPolicy: GroupJoinPolicy.INVITE,
            discoveryVisibility: DiscoveryVisibility.NONE,
            intendedCapabilities: [],
            groupCode: 'ember-group-a-b',
            hosting: false,
            handover: null,
        },
        members: [
            {stationUid: 'self', stationName: 'Wache Hier', instance: null, role, joinedAt: '2026-12-01T10:00:00Z',
                self: true, pair: null, reason: null, notPaired: false, host: false},
            {stationUid: OTHER, stationName: 'Wache Fern', instance: 'fern.example', role: GroupRole.MANAGER,
                joinedAt: '2026-12-01T10:00:00Z', self: false, pair: FederationGroupPairState.NOT_PAIRED,
                reason: FederationGroupNotPairedReason.EXCLUDED, notPaired: true, host: true},
            {stationUid: 'paired', stationName: 'Wache Nah', instance: null, role: GroupRole.MEMBER,
                joinedAt: '2026-12-01T10:00:00Z', self: false, pair: FederationGroupPairState.PAIRED, reason: null,
                notPaired: false, host: false},
        ],
    }
}

/**
 * A group's page: the members with how the station is paired with each, the group code, and the management only a
 * managing station with the federation permission gets.
 */
describe('FederationGroupView', () => {
    function page() {
        return mount(FederationGroupView, {
            attachTo: document.body,
            global: {stubs: {ViewContent: {template: '<div><slot/></div>'}}},
        })
    }

    beforeEach(() => {
        document.body.innerHTML = ''
        Object.values(api).forEach(mock => mock.mockReset())
        push.mockReset()
        api.detail.mockResolvedValue(detail(GroupRole.MEMBER))
        api.requests.mockResolvedValue([])
        api.invites.mockResolvedValue([])
        api.bans.mockResolvedValue([])
        managesFederation.value = true
    })

    it('shows every member with the state of the pair and the group code', async () => {
        const view = page()
        await flushPromises()

        expect(view.find('[data-testid="pair-paired"]').exists()).toBe(true)
        expect(view.find('[data-testid="pair-not-paired"]').text()).toContain('ausgeschlossen')
        expect(view.get('[data-testid="group-code-value"]').text()).toBe('ember-group-a-b')
        expect(view.text()).toContain('Nur mit Einladung')
        view.unmount()
    })

    it('keeps the management from a plain member and every menu from a reader without the permission', async () => {
        const member = page()
        await flushPromises()
        expect(member.text()).not.toContain('Beitrittsanfragen')
        expect(api.requests).not.toHaveBeenCalled()
        member.unmount()

        managesFederation.value = false
        const reader = page()
        await flushPromises()
        expect(reader.find('[data-testid="group-menu-trigger"]').exists()).toBe(false)
        expect(reader.find(`[data-testid="member-menu-${OTHER}-trigger"]`).exists()).toBe(false)
        reader.unmount()
    })

    it('takes back a mark from the member menu', async () => {
        api.setNotPaired.mockResolvedValue(detail(GroupRole.MEMBER))
        const view = page()
        await flushPromises()

        await view.get(`[data-testid="member-menu-${OTHER}-trigger"]`).trigger('click')
        await flushPromises()
        const entry = [...document.body.querySelectorAll<HTMLButtonElement>('[role="menu"] button')]
            .find(button => button.textContent?.includes('Wieder verbinden'))
        entry!.click()
        await flushPromises()

        expect(api.setNotPaired).toHaveBeenCalledWith(UID, OTHER, false)
        view.unmount()
    })

    it('shows a managing station the requests and lets one in', async () => {
        api.detail.mockResolvedValue(detail(GroupRole.MANAGER))
        api.requests.mockResolvedValue([
            {id: 5, stationUid: 'asking', stationName: 'Wache Frage', instance: 'frage.example', message: 'Hallo',
                createdAt: '2026-12-02T10:00:00Z'},
        ])
        api.accept.mockResolvedValue(undefined)
        const view = page()
        await flushPromises()

        expect(view.text()).toContain('Beitrittsanfragen')
        expect(view.text()).toContain('Wache Frage')
        await view.get('[data-testid="request-accept-5"]').trigger('click')
        await flushPromises()

        expect(api.accept).toHaveBeenCalledWith(UID, 5)
        view.unmount()
    })

    it('shows a handover the new host has not answered yet as pending', async () => {
        api.detail.mockResolvedValue(detail(GroupRole.MANAGER))
        api.handOver.mockResolvedValue('pending')
        const view = page()
        await flushPromises()

        await view.get('[data-testid="group-menu-trigger"]').trigger('click')
        await flushPromises()
        const entry = [...document.body.querySelectorAll<HTMLButtonElement>('[role="menu"] button')]
            .find(button => button.textContent?.includes('Betrieb übergeben'))
        entry!.click()
        await flushPromises()
        document.body.querySelector<HTMLButtonElement>('[data-testid="handover-submit"]')!.click()
        await flushPromises()

        expect(api.handOver).toHaveBeenCalledWith(UID, OTHER)
        expect(view.text()).toContain('noch nicht geantwortet')
        view.unmount()
    })

    async function openMenu(view: ReturnType<typeof page>, trigger: string, entry: string) {
        await view.get(`[data-testid="${trigger}-trigger"]`).trigger('click')
        await flushPromises()
        const item = [...document.body.querySelectorAll<HTMLButtonElement>('[role="menu"] button')]
            .find(button => button.textContent?.includes(entry))
        item!.click()
        await flushPromises()
    }

    function press(testId: string) {
        document.body.querySelector<HTMLButtonElement>(`[data-testid="${testId}"]`)!.click()
    }

    it('keeps a freshly issued invite code on screen', async () => {
        api.detail.mockResolvedValue(detail(GroupRole.MANAGER))
        api.issueInvite.mockResolvedValue('ember-group-a-b-token')
        const view = page()
        await flushPromises()

        await view.get('[data-testid="invite-issue"]').trigger('click')
        await flushPromises()

        expect(view.get('[data-testid="invite-code"]').text()).toBe('ember-group-a-b-token')
        view.unmount()
    })

    it('removes a member only once the question is answered', async () => {
        api.detail.mockResolvedValue(detail(GroupRole.MANAGER))
        api.remove.mockResolvedValue(undefined)
        const view = page()
        await flushPromises()
        api.bans.mockClear()
        api.bans.mockResolvedValue([])
        await flushPromises()

        await openMenu(view, 'member-menu-paired', 'Aus der Gruppe entfernen')
        expect(api.remove).not.toHaveBeenCalled()
        press('member-remove-confirm')
        await flushPromises()

        expect(api.remove).toHaveBeenCalledWith(UID, 'paired')
        expect(api.bans).toHaveBeenCalledTimes(1)
        view.unmount()
    })

    it('offers the host neither removal nor a demotion', async () => {
        api.detail.mockResolvedValue(detail(GroupRole.MANAGER))
        const view = page()
        await flushPromises()

        await view.get(`[data-testid="member-menu-${OTHER}-trigger"]`).trigger('click')
        await flushPromises()
        const entries = [...document.body.querySelectorAll('[role="menu"] button')].map(button => button.textContent ?? '')

        expect(entries.some(text => text.includes('Aus der Gruppe entfernen'))).toBe(false)
        expect(entries.some(text => text.includes('Zum einfachen Mitglied machen'))).toBe(false)
        view.unmount()
    })

    it('leaves and dissolves only once asked, then returns to the groups', async () => {
        api.detail.mockResolvedValue(detail(GroupRole.MANAGER))
        api.leave.mockResolvedValue(undefined)
        api.dissolve.mockResolvedValue(undefined)
        const view = page()
        await flushPromises()

        await openMenu(view, 'group-menu', 'Gruppe verlassen')
        expect(api.leave).not.toHaveBeenCalled()
        press('group-leave-confirm')
        await flushPromises()
        expect(api.leave).toHaveBeenCalledWith(UID)
        expect(push).toHaveBeenCalledWith({name: 'station-federation-groups'})

        await openMenu(view, 'group-menu', 'Gruppe auflösen')
        press('group-dissolve-confirm')
        await flushPromises()
        expect(api.dissolve).toHaveBeenCalledWith(UID)
        view.unmount()
    })

    it('shows the readable sentence of a refusal', async () => {
        api.setNotPaired.mockRejectedValue({
            response: {status: 409, data: {code: 'X-136', message: 'The group is being handed over'}},
        })
        const view = page()
        await flushPromises()

        await openMenu(view, `member-menu-${OTHER}`, 'Wieder verbinden')

        expect(view.text()).toContain('wird gerade an eine andere Instanz übergeben')
        view.unmount()
    })

    it('offers the logo only where the group is hosted', async () => {
        api.detail.mockResolvedValue(detail(GroupRole.MANAGER, false))
        const view = page()
        await flushPromises()

        expect(view.text()).toContain('Das Logo legt die Organisation fest, die die Gruppe betreibt.')
        expect(view.text()).not.toContain('Logo hochladen')
        view.unmount()
    })

    it('shows a running handover and offers no second one', async () => {
        const running = detail(GroupRole.MANAGER)
        running.group.handover = {stationName: 'Wache Neu', since: '2026-12-05T10:00:00Z'}
        api.detail.mockResolvedValue(running)
        const view = page()
        await flushPromises()

        expect(view.get('[data-testid="group-handover"]').text()).toContain('Wache Neu')
        await view.get('[data-testid="group-menu-trigger"]').trigger('click')
        await flushPromises()
        const entries = [...document.body.querySelectorAll('[role="menu"] button')].map(button => button.textContent ?? '')
        expect(entries.some(text => text.includes('Betrieb übergeben'))).toBe(false)
        view.unmount()
    })

    it('keeps settings being typed while the page reads the group again for something else', async () => {
        api.detail.mockResolvedValue(detail(GroupRole.MANAGER))
        api.setNotPaired.mockResolvedValue(detail(GroupRole.MANAGER))
        const view = page()
        await flushPromises()

        await view.get('[data-testid="group-name"]').setValue('Neuer Name')
        await openMenu(view, `member-menu-${OTHER}`, 'Wieder verbinden')

        expect((view.get('[data-testid="group-name"]').element as HTMLInputElement).value).toBe('Neuer Name')
        view.unmount()
    })
})
