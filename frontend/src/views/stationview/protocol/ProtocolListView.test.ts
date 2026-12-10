/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {flushPromises} from '@vue/test-utils'
import {mountSuspended} from '@nuxt/test-utils/runtime'
import {ref} from 'vue'
import {beforeEach, describe, expect, it, vi} from 'vitest'
import ProtocolListView from './ProtocolListView.vue'
import LocalProtocolRow from './protocollistview/LocalProtocolRow.vue'
import SharedProtocolRow from './protocollistview/SharedProtocolRow.vue'
import ShareAudienceModal from '@/components/federationgroup/ShareAudienceModal.vue'
import GroupFilterChips from '@/components/input/GroupFilterChips.vue'
import SelectionToggleButton from '@/components/button/SelectionToggleButton.vue'
import {ShareScope, type SharedProtocolView, type TestProtocol} from '@/api/generated/schema'

const api = vi.hoisted(() => ({
    protocol: {listProtocols: vi.fn(), getSharing: vi.fn(), setSharing: vi.fn(), createProtocol: vi.fn(), deleteProtocol: vi.fn()},
    federation: {copyProtocol: vi.fn(), listPartners: vi.fn()},
    federationGroups: {overview: vi.fn(), detail: vi.fn()},
}))
vi.mock('@/api', () => api)
vi.mock('@/composables/useSession', () => ({useSession: () => ({loaded: ref(true), hasPermission: () => true})}))

function partnerProtocol(id: number, name: string, viaGroups: string[]): SharedProtocolView {
    return {id, name, description: '', stationName: 'FF Nordstadt', stationUid: 'nord', viaGroups} as unknown as SharedProtocolView
}

async function list() {
    const view = await mountSuspended(ProtocolListView, {shallow: true, global: {renderStubDefaultSlot: true}})
    await flushPromises()
    return view
}

function shown(view: Awaited<ReturnType<typeof list>>) {
    return [
        ...view.findAllComponents(LocalProtocolRow).map(row => (row.props('protocol') as TestProtocol).name),
        ...view.findAllComponents(SharedProtocolRow).map(row => (row.props('shared') as SharedProtocolView).name),
    ]
}

/** Test protocols are shared through a dialog, and the partners' ones are filtered by federation group. */
describe('ProtocolListView', () => {
    beforeEach(() => {
        vi.clearAllMocks()
        api.protocol.listProtocols.mockResolvedValue({
            protocols: [{id: 1, name: 'Eigener Bogen', description: ''}],
            shared: [partnerProtocol(7, 'Bogen Nord', ['g-north']), partnerProtocol(8, 'Bogen direkt', [])],
        })
        api.protocol.getSharing.mockResolvedValue({protocolIds: [1], audiences: [
            {itemId: 1, scope: ShareScope.SPECIFIC, partnerIds: [], groupUids: ['g-north']},
        ]})
        api.protocol.setSharing.mockResolvedValue(undefined)
        api.federationGroups.overview.mockResolvedValue({groups: [{uid: 'g-north', name: 'Kreis Nord'}], waiting: []})
    })

    it('shows only the protocols of the chosen group', async () => {
        const view = await list()
        expect(shown(view)).toEqual(['Eigener Bogen', 'Bogen Nord', 'Bogen direkt'])

        view.findComponent(GroupFilterChips).vm.$emit('update:modelValue', 'g-north')
        await flushPromises()

        expect(shown(view)).toEqual(['Bogen Nord'])
    })

    it('lets go of the group filter when shared protocols are hidden', async () => {
        const view = await list()
        view.findComponent(GroupFilterChips).vm.$emit('update:modelValue', 'g-north')
        await flushPromises()

        view.findComponent(SelectionToggleButton).vm.$emit('toggle')
        await flushPromises()

        expect(shown(view)).toEqual(['Eigener Bogen'])
    })

    it('opens the share dialog on the protocol\'s audience and saves the choice', async () => {
        const view = await list()

        view.findComponent(LocalProtocolRow).vm.$emit('share', {id: 1, name: 'Eigener Bogen'})
        await flushPromises()
        const dialog = view.findComponent(ShareAudienceModal)
        expect(dialog.props('audience')).toEqual({itemId: 1, scope: ShareScope.SPECIFIC, partnerIds: [], groupUids: ['g-north']})

        const choice = {shared: true, scope: ShareScope.SPECIFIC, partnerIds: [4], groupUids: ['g-north']}
        dialog.vm.$emit('save', choice)
        await flushPromises()

        expect(api.protocol.setSharing).toHaveBeenCalledWith(1, choice)
        expect(api.protocol.getSharing).toHaveBeenCalledTimes(2)
    })
})
