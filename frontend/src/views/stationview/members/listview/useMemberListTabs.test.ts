/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it, vi} from 'vitest'
import {ref} from 'vue'
import type {ProfileField, ProfileFieldAssignment} from '@/api/generated/schema'
import {useMemberListTabs} from './useMemberListTabs'

vi.mock('vue-i18n', () => ({useI18n: () => ({t: (key: string) => key})}))

const DRIVERS = {id: 7, name: 'Fahrer'}

function field(id: number): ProfileField {
    return {id, name: `Feld ${id}`, fieldType: 'TEXT', config: {}} as unknown as ProfileField
}

function assignment(fieldId: number, target: {role?: string, groupId?: number}): ProfileFieldAssignment {
    return {
        fieldId, targetKind: target.role ? 'ROLE' : 'GROUP', role: target.role ?? null, groupId: target.groupId ?? null,
    } as unknown as ProfileFieldAssignment
}

const DIVERS = {id: 9, name: 'Atemschutz'}

/**
 * Field 1 is asked of members, field 2 of the drivers, field 3 of a group nobody listed is in, and field 4 of
 * members and of two groups.
 */
function memberTabs() {
    return useMemberListTabs(
        ref([field(1), field(2), field(3), field(4)]),
        ref([
            assignment(1, {role: 'MEMBER'}), assignment(2, {groupId: 7}), assignment(3, {groupId: 8}),
            assignment(4, {role: 'MEMBER'}), assignment(4, {groupId: 7}), assignment(4, {groupId: 9}),
        ]),
        ref([{userType: 'TEAM', groups: [DRIVERS, DIVERS]}, {userType: 'MEMBER', groups: []}]),
    )
}

describe('useMemberListTabs', () => {
    it('shows the field of a group on the tabs where somebody of the group is', () => {
        const tabs = memberTabs()

        expect(tabs.fieldsOfTab('ALL').map(f => f.id)).toEqual([1, 2, 4])
        expect(tabs.fieldsOfTab('TEAM').map(f => f.id)).toEqual([2, 4])
        expect(tabs.fieldsOfTab('MEMBER').map(f => f.id)).toEqual([1, 4])
    })

    it('names whom of the open tab a field is asked of', () => {
        const tabs = memberTabs()

        expect(tabs.audienceOf(1)).toBe('membersConfig.roles.MEMBER')
        expect(tabs.audienceOf(2)).toBe('Fahrer')
        expect(tabs.audienceOf(4), 'kinds, then groups by name').toBe('membersConfig.roles.MEMBER, Atemschutz, Fahrer')

        tabs.activeTab.value = 'MEMBER'
        expect(tabs.audienceOf(1), 'everybody on the tab is asked').toBeUndefined()
        expect(tabs.audienceOf(4)).toBeUndefined()

        tabs.activeTab.value = 'TEAM'
        expect(tabs.audienceOf(2)).toBe('Fahrer')
    })
})
