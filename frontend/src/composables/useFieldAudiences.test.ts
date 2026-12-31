/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it} from 'vitest'
import {ref} from 'vue'
import type {ProfileFieldAssignment} from '@/api/generated/schema'
import {fieldAudiences} from './useFieldAudiences'

function assignment(fieldId: number, target: Pick<ProfileFieldAssignment, 'targetKind' | 'role' | 'groupId'>): ProfileFieldAssignment {
    return {
        ...target, fieldId, id: fieldId, position: 0,
        readonlyOverride: null, requiredOverride: null, suggestableOverride: null, widthOverride: null,
    }
}

describe('fieldAudiences', () => {
    const audiences = fieldAudiences(ref([
        assignment(1, {targetKind: 'ROLE', role: 'GUARDIAN', groupId: null}),
        assignment(2, {targetKind: 'GROUP', role: null, groupId: 7}),
    ]))

    it('puts a question to the members of the kind it is asked of', () => {
        expect(audiences.isAskedOfMember(1, {userType: 'GUARDIAN', groups: []})).toBe(true)
        expect(audiences.isAskedOfMember(1, {userType: 'MEMBER', groups: []})).toBe(false)
    })

    it('puts a question to the members of the group it is asked of, whatever their kind', () => {
        expect(audiences.isAskedOfMember(2, {userType: 'TEAM', groups: [{id: 7}]})).toBe(true)
        expect(audiences.isAskedOfMember(2, {userType: 'TEAM', groups: [{id: 8}]})).toBe(false)
    })
})
