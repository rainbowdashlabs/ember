/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {describe, expect, it} from 'vitest'
import {FieldCareAccess} from '@/api/generated/schema'
import {reaches, sameCaretakers} from './caretakers'

describe('caretakers', () => {
    it('compares caretakers by group and access, not by order', () => {
        const youth = {groupId: 4, access: FieldCareAccess.READ}
        const board = {groupId: 6, access: FieldCareAccess.EDIT}

        expect(sameCaretakers([youth, board], [board, youth])).toBe(true)
        expect(sameCaretakers([youth], [{...youth, access: FieldCareAccess.EDIT}])).toBe(false)
        expect(sameCaretakers([youth], [])).toBe(false)
    })

    it('follows what a permission includes, however deep', () => {
        const hierarchy = [
            {name: 'MEMBER_EXPORT', children: ['MEMBER_READ']},
            {name: 'MEMBER_READ', children: ['MEMBER_LIST']},
            {name: 'MEMBER_LIST', children: []},
            {name: 'EVENT_EDIT', children: []},
        ]

        expect(reaches(hierarchy, ['MEMBER_EXPORT'], 'MEMBER_LIST')).toBe(true)
        expect(reaches(hierarchy, ['EVENT_EDIT'], 'MEMBER_LIST')).toBe(false)
        expect(reaches(hierarchy, ['MEMBER_LIST'], 'MEMBER_LIST')).toBe(true)
    })
})
