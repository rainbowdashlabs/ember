/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {beforeEach, describe, expect, it, vi} from 'vitest'
import {LISTED_MEMBER_SOURCE} from './useMemberData'

const calls = vi.hoisted(() => ({
    listRichMembers: vi.fn(),
    listFields: vi.fn(),
    listAssignments: vi.fn(),
    listColumns: vi.fn(),
    memberLinks: vi.fn(),
    listAllPermissions: vi.fn(),
}))
vi.mock('@/api', () => ({
    stationMembers: {listRichMembers: calls.listRichMembers, listAllPermissions: calls.listAllPermissions},
    profileFields: {listFields: calls.listFields, listAssignments: calls.listAssignments},
    memberTable: {listColumns: calls.listColumns},
    accountLinks: {memberLinks: calls.memberLinks},
}))

/** A reader who may only list members reads the roll and the questions their groups look after, nothing more. */
describe('LISTED_MEMBER_SOURCE', () => {
    beforeEach(() => {
        calls.listRichMembers.mockResolvedValue([])
        calls.listAssignments.mockResolvedValue([])
        calls.listFields.mockResolvedValue([{id: 21, name: 'Juleica'}, {id: 23, name: 'Adresse'}])
        calls.listColumns.mockResolvedValue([
            {kind: 'BUILTIN', key: 'name', fieldId: null},
            {kind: 'PROFILE_FIELD', key: null, fieldId: 21},
        ])
    })

    it('keeps the questions a table of theirs may carry and asks for neither permissions nor links', async () => {
        const loaded = await LISTED_MEMBER_SOURCE.load()

        expect(loaded.fields.map(field => field.id)).toEqual([21])
        expect(loaded.roles).toEqual([])
        expect(calls.memberLinks).not.toHaveBeenCalled()
        expect(calls.listAllPermissions).not.toHaveBeenCalled()
    })
})
