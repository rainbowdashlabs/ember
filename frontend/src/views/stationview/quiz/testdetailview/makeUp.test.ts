/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {describe, expect, it} from 'vitest'
import {latestGrant} from './makeUp'

const candidate = (granted: boolean, closesAt: string | null) => ({memberId: 1, name: null, granted, closesAt})

/** The latest grant decides the earliest new closing time, and a grant without one allows only none. */
describe('latestGrant', () => {
    it('finds the latest closing time among the grants held', () => {
        expect(latestGrant([
            candidate(true, '2026-12-24T10:00:00Z'),
            candidate(true, '2026-12-30T10:00:00Z'),
            candidate(false, null),
        ])).toEqual({openEnded: false, closesAt: '2026-12-30T10:00:00Z'})
    })

    it('marks a grant without closing time', () => {
        expect(latestGrant([candidate(true, '2026-12-24T10:00:00Z'), candidate(true, null)]))
            .toEqual({openEnded: true, closesAt: null})
    })

    it('has nothing to keep where nobody holds a grant', () => {
        expect(latestGrant([candidate(false, null)])).toEqual({openEnded: false, closesAt: null})
    })
})
