/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {describe, expect, it} from 'vitest'
import {withGroupAdded, withGroupMoved, withGroupRemoved} from './templateGroups'

const groups = [{groupId: 1, position: 0}, {groupId: 2, position: 1}, {groupId: 3, position: 2}]

/** Each change to a template's groups numbers the positions again from zero. */
describe('templateGroups', () => {
    it('adds a group at the end', () => {
        expect(withGroupAdded(groups, 9).at(-1)).toEqual({groupId: 9, position: 3})
    })

    it('removes a group and closes the gap', () => {
        expect(withGroupRemoved(groups, 2)).toEqual([{groupId: 1, position: 0}, {groupId: 3, position: 1}])
    })

    it('moves a group and numbers the rest again', () => {
        expect(withGroupMoved(groups, 2, 0)).toEqual([{groupId: 3, position: 0}, {groupId: 1, position: 1}, {groupId: 2, position: 2}])
    })
})
