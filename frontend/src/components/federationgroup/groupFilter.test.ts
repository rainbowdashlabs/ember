/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it} from 'vitest'
import {groupsAmong, passesGroupFilter} from './groupFilter'
import type {FederationGroupSummary} from '@/api/generated/schema'

const groups = [{uid: 'a', name: 'A'}, {uid: 'b', name: 'B'}, {uid: 'c', name: 'C'}] as FederationGroupSummary[]

describe('groupFilter', () => {
    it('lets everything through while no group is chosen', () => {
        expect(passesGroupFilter(null, null)).toBe(true)
        expect(passesGroupFilter(['a'], null)).toBe(true)
    })

    it('keeps only what came through the chosen group', () => {
        expect(passesGroupFilter(['a', 'b'], 'b')).toBe(true)
        expect(passesGroupFilter(['a'], 'b')).toBe(false)
        expect(passesGroupFilter(undefined, 'b')).toBe(false)
    })

    it('offers only the groups some item came through, in the order of the station', () => {
        expect(groupsAmong(groups, [{viaGroups: ['c']}, {viaGroups: null}, {viaGroups: ['a', 'x']}]).map(group => group.uid))
            .toEqual(['a', 'c'])
    })
})
