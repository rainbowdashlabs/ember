/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import type {MakeUpCandidate} from '@/api/generated/schema'

/**
 * The latest grant the make-up writers hold already: a new closing time before it would shorten that grant, and a
 * grant without closing time is kept only by a new one without.
 *
 * @return whether any of them is let in without closing time, and otherwise the latest closing time, null for none
 */
export function latestGrant(candidates: MakeUpCandidate[]): {openEnded: boolean; closesAt: string | null} {
    const granted = candidates.filter(candidate => candidate.granted)
    if (granted.some(candidate => !candidate.closesAt)) return {openEnded: true, closesAt: null}
    const latest = granted
        .map(candidate => candidate.closesAt!)
        .reduce<string | null>((max, at) => (max === null || Date.parse(at) > Date.parse(max) ? at : max), null)
    return {openEnded: false, closesAt: latest}
}
