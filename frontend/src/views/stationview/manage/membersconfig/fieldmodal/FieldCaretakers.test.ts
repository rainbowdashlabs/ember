/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {beforeEach, describe, expect, it, vi} from 'vitest'
import {flushPromises} from '@vue/test-utils'
import {mountSuspended} from '@nuxt/test-utils/runtime'
import FieldCaretakers from './FieldCaretakers.vue'
import MultiSelectDropdown from '@/components/input/select/MultiSelectDropdown.vue'
import {FieldCareAccess, StationPermission} from '@/api/generated/schema'
import {createGroup, createSessionInfo} from '@/test/mocks/factories'
import {sessionWriter} from '@/util/sessionState'
import type {CaretakerChoice} from '@/api/profileFields'

const calls = vi.hoisted(() => ({
    listGroups: vi.fn(),
    getGroupPermissions: vi.fn(),
    setGroupPermissions: vi.fn(),
    listAllPermissions: vi.fn(),
    hierarchy: vi.fn(),
}))
vi.mock('@/api', () => ({
    memberGroups: {
        listGroups: calls.listGroups,
        getGroupPermissions: calls.getGroupPermissions,
        setGroupPermissions: calls.setGroupPermissions,
    },
    stationMembers: {listAllPermissions: calls.listAllPermissions},
    data: {getPermissionHierarchy: calls.hierarchy},
}))

const youth = createGroup({id: 4, name: 'Jugendleitung'})
const board = createGroup({id: 6, name: 'Vorstand'})

/** The groups looking after a question are chosen here, and a group that could not see the field is marked. */
describe('FieldCaretakers', () => {
    beforeEach(() => {
        vi.clearAllMocks()
        calls.listGroups.mockResolvedValue([youth, board])
        calls.listAllPermissions.mockResolvedValue([{id: 77, permission: StationPermission.MEMBER_LIST}])
        calls.getGroupPermissions.mockResolvedValue([])
        calls.hierarchy.mockResolvedValue([
            {name: StationPermission.MEMBER_EXPORT, children: [StationPermission.MEMBER_READ]},
            {name: StationPermission.MEMBER_READ, children: [StationPermission.MEMBER_LIST]},
        ])
    })

    it('adds a group as reading, lets it write, and drops it again', async () => {
        sessionWriter().setInfo(createSessionInfo({permissions: [
            StationPermission.MEMBER_FIELDS, StationPermission.MEMBER_READ, StationPermission.MEMBER_EDIT,
        ]}))
        const wrapper = await mountSuspended(FieldCaretakers, {props: {modelValue: [], given: []}})
        await flushPromises()

        wrapper.getComponent(MultiSelectDropdown).vm.$emit('update:modelValue', ['4'])
        await flushPromises()
        const added = wrapper.emitted('update:modelValue')!.at(-1)![0] as CaretakerChoice[]
        expect(added).toEqual([{groupId: 4, access: FieldCareAccess.READ}])

        await wrapper.setProps({modelValue: added})
        await wrapper.get('[data-testid="field-caretaker-4"] select').setValue(FieldCareAccess.EDIT)
        expect(wrapper.emitted('update:modelValue')!.at(-1)![0]).toEqual([{groupId: 4, access: FieldCareAccess.EDIT}])

        await wrapper.get('[data-testid="field-caretaker-4"] button').trigger('click')
        expect(wrapper.emitted('update:modelValue')!.at(-1)![0]).toEqual([])
        expect(calls.getGroupPermissions).not.toHaveBeenCalled()
        expect(wrapper.find('[data-testid="field-caretaker-limited"]').exists()).toBe(false)
    })

    it('ticks several groups at once and keeps the access of those already chosen', async () => {
        sessionWriter().setInfo(createSessionInfo({permissions: [
            StationPermission.MEMBER_FIELDS, StationPermission.MEMBER_READ, StationPermission.MEMBER_EDIT,
        ]}))
        const wrapper = await mountSuspended(FieldCaretakers, {
            props: {modelValue: [{groupId: 4, access: FieldCareAccess.EDIT}], given: []},
        })
        await flushPromises()

        const picker = wrapper.getComponent(MultiSelectDropdown)
        expect(picker.props('modelValue')).toEqual(['4'])
        picker.vm.$emit('update:modelValue', ['4', '6'])
        await flushPromises()
        const both = wrapper.emitted('update:modelValue')!.at(-1)![0] as CaretakerChoice[]
        expect(both).toEqual([
            {groupId: 4, access: FieldCareAccess.EDIT},
            {groupId: 6, access: FieldCareAccess.READ},
        ])

        await wrapper.setProps({modelValue: both})
        picker.vm.$emit('update:modelValue', ['6'])
        await flushPromises()
        expect(wrapper.emitted('update:modelValue')!.at(-1)![0]).toEqual([{groupId: 6, access: FieldCareAccess.READ}])
    })

    it('marks a group that may not list members and gives it that right beside what it grants', async () => {
        sessionWriter().setInfo(createSessionInfo({
            permissions: [StationPermission.MEMBER_FIELDS, StationPermission.MEMBER_MANAGE_GROUP],
        }))
        calls.getGroupPermissions.mockResolvedValue([{id: 12, permission: StationPermission.EVENT_EDIT}])
        calls.setGroupPermissions.mockResolvedValue([
            {id: 12, permission: StationPermission.EVENT_EDIT},
            {id: 77, permission: StationPermission.MEMBER_LIST},
        ])
        const wrapper = await mountSuspended(FieldCaretakers, {
            props: {modelValue: [{groupId: 4, access: FieldCareAccess.READ}], given: []},
        })
        await flushPromises()

        const warning = wrapper.get('[data-testid="field-caretaker-unlisted-4"]')
        await warning.get('button').trigger('click')
        await flushPromises()

        expect(calls.setGroupPermissions).toHaveBeenCalledWith(4, {permissionIds: [12, 77]})
        expect(wrapper.find('[data-testid="field-caretaker-unlisted-4"]').exists()).toBe(false)
    })

    it('counts a permission that includes listing members and marks nothing then', async () => {
        sessionWriter().setInfo(createSessionInfo({
            permissions: [StationPermission.MEMBER_FIELDS, StationPermission.MEMBER_MANAGE_GROUP],
        }))
        calls.getGroupPermissions.mockResolvedValue([{id: 13, permission: StationPermission.MEMBER_EXPORT}])
        const wrapper = await mountSuspended(FieldCaretakers, {
            props: {modelValue: [{groupId: 4, access: FieldCareAccess.READ}], given: []},
        })
        await flushPromises()

        expect(wrapper.find('[data-testid="field-caretaker-unlisted-4"]').exists()).toBe(false)
    })

    it('gives a group no more than the reader holds, and lets them keep and remove what is there', async () => {
        sessionWriter().setInfo(createSessionInfo({permissions: [StationPermission.MEMBER_FIELDS]}))
        const wrapper = await mountSuspended(FieldCaretakers, {
            props: {
                modelValue: [{groupId: 4, access: FieldCareAccess.EDIT}, {groupId: 6, access: FieldCareAccess.READ}],
                given: [{groupId: 4, access: FieldCareAccess.EDIT}, {groupId: 6, access: FieldCareAccess.READ}],
            },
        })
        await flushPromises()

        const editOf = (groupId: number) =>
            wrapper.get(`[data-testid="field-caretaker-${groupId}"] option[value="${FieldCareAccess.EDIT}"]`)
        expect(editOf(4).attributes('disabled')).toBeUndefined()
        expect(editOf(6).attributes('disabled')).toBeDefined()
        expect(wrapper.find('[data-testid="field-caretaker-add"]').exists()).toBe(false)
        expect(wrapper.find('[data-testid="field-caretaker-limited"]').exists()).toBe(true)
        expect(wrapper.find('[data-testid="field-caretaker-needs-list"]').exists()).toBe(true)
    })
})
