/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {flushPromises, shallowMount} from '@vue/test-utils'
import {afterEach, beforeEach, describe, expect, it, vi} from 'vitest'
import BoardSettingsView from './BoardSettingsView.vue'
import BoardAccessSections from './boardsettingsview/BoardAccessSections.vue'
import {StationUserType, type FederationConfigResponse} from '@/api/generated/schema'

const api = vi.hoisted(() => ({
    boards: {
        getBoard: vi.fn(),
        getLanes: vi.fn(),
        getFields: vi.fn(),
        getViewAccess: vi.fn(),
        getEditAccess: vi.fn(),
        getBoardFederationConfig: vi.fn(),
        updateBoard: vi.fn(),
        setLanes: vi.fn(),
        setFields: vi.fn(),
        setViewAccess: vi.fn(),
        setEditAccess: vi.fn(),
        setBoardFederationConfig: vi.fn(),
        enableBacklog: vi.fn(),
        disableBacklog: vi.fn(),
    },
    stationMembers: {listAllPermissions: vi.fn()},
    memberGroups: {listGroups: vi.fn()},
    userTags: {listChoosableTags: vi.fn()},
    federation: {listPartners: vi.fn()},
}))
vi.mock('@/api', () => api)
vi.mock('vue-router', () => ({
    useRoute: () => ({params: {boardKey: 'UEV'}}),
    useRouter: () => ({push: vi.fn()}),
}))
vi.mock('@/composables/useSession', () => ({useSession: () => ({hasPermission: () => true})}))

const groupTarget = {groupUid: 'g-north', shareMode: 'READ_ONLY' as const, requiredUserType: StationUserType.MEMBER}

async function settings(config: FederationConfigResponse) {
    api.boards.getBoardFederationConfig.mockResolvedValue(config)
    const wrapper = shallowMount(BoardSettingsView, {global: {renderStubDefaultSlot: true}})
    await flushPromises()
    return wrapper
}

async function afterSaveDelay() {
    await vi.advanceTimersByTimeAsync(1000)
    await flushPromises()
}

/** The board's federation settings are saved as they change, the groups among them and their removal as well. */
describe('BoardSettingsView', () => {
    beforeEach(() => {
        vi.clearAllMocks()
        vi.useFakeTimers({toFake: ['setTimeout', 'clearTimeout']})
        api.boards.getBoard.mockResolvedValue({name: 'Übung', description: '', hideDoneAfterDays: 7, backlogLaneId: null})
        api.boards.getLanes.mockResolvedValue([])
        api.boards.getFields.mockResolvedValue([])
        api.boards.getViewAccess.mockResolvedValue({userTypes: [], groupIds: [], tagIds: []})
        api.boards.getEditAccess.mockResolvedValue({userTypes: [], groupIds: [], tagIds: []})
        api.stationMembers.listAllPermissions.mockResolvedValue([])
        api.memberGroups.listGroups.mockResolvedValue([])
        api.userTags.listChoosableTags.mockResolvedValue([])
        api.federation.listPartners.mockResolvedValue([])
    })

    afterEach(() => {
        vi.useRealTimers()
    })

    it('saves a picked federation group with the board', async () => {
        const wrapper = await settings({targets: [], groups: [], editUserTypes: []})

        wrapper.findComponent(BoardAccessSections).vm.$emit('update:federationGroupTargets', [groupTarget])
        await afterSaveDelay()

        expect(api.boards.setBoardFederationConfig).toHaveBeenCalledWith('UEV', {targets: [], groups: [groupTarget], editUserTypes: []})
    })

    it('writes the settings empty when the last group is taken off', async () => {
        const wrapper = await settings({targets: [], groups: [groupTarget], editUserTypes: []})

        wrapper.findComponent(BoardAccessSections).vm.$emit('update:federationGroupTargets', [])
        await afterSaveDelay()

        expect(api.boards.setBoardFederationConfig).toHaveBeenCalledWith('UEV', {targets: [], groups: [], editUserTypes: []})
    })

    it('writes no federation settings for a board that never had any', async () => {
        const wrapper = await settings({targets: [], groups: [], editUserTypes: []})

        wrapper.findComponent(BoardAccessSections).vm.$emit('update:viewUserTypes', [StationUserType.TEAM])
        await afterSaveDelay()

        expect(api.boards.setViewAccess).toHaveBeenCalled()
        expect(api.boards.setBoardFederationConfig).not.toHaveBeenCalled()
    })
})
