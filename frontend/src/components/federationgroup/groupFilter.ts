/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import type {FederationGroupSummary} from '@/api/generated/schema'

/**
 * Whether an item passes the group filter: every item while no group is chosen, otherwise only the items that
 * reached the station through the chosen group.
 */
export function passesGroupFilter(viaGroups: readonly string[] | null | undefined, groupUid: string | null): boolean {
    return groupUid === null || (viaGroups ?? []).includes(groupUid)
}

/** The station's groups that at least one of the items reached it through, in the order of the station's list. */
export function groupsAmong(
    groups: readonly FederationGroupSummary[],
    items: readonly {viaGroups?: readonly string[] | null}[],
): FederationGroupSummary[] {
    const seen = new Set(items.flatMap(item => item.viaGroups ?? []))
    return groups.filter(group => seen.has(group.uid))
}
