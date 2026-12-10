/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {computed, ref, watch, type ComputedRef, type Ref} from 'vue'
import type {FederationGroupSummary} from '@/api/generated/schema'
import {groupsAmong, passesGroupFilter} from '@/components/federationgroup/groupFilter'
import {provideStationGroups} from './useStationGroups'

/** Something a partner shares, with the federation groups it reached the station through. */
export interface ReachedThroughGroups {
    viaGroups?: readonly string[] | null
}

/** The group filter of a list of shared items. */
export interface GroupFilter {
    /** The chosen group, or null for every item. */
    chosen: Ref<string | null>
    /** The groups the filter offers: those some item came through, and the chosen one in any case. */
    offered: ComputedRef<FederationGroupSummary[]>
    /** Whether an item passes the filter. */
    passes: (viaGroups: readonly string[] | null | undefined) => boolean
}

/**
 * The filter by federation group of a list of shared items, which also hands the station's groups down to the
 * group badges of the list.
 *
 * <p>The chosen group stays among the offered ones even once no item came through it any more, so the filter can
 * always be taken back. Where the list stops showing shared items at all (`enabled` turns false), the choice is
 * dropped, since a filter nobody can see would keep hiding items.
 *
 * @param items   the shared items of the list
 * @param options `chosen` to keep the choice in a ref the caller already holds; `enabled` for whether shared items
 *                are shown
 */
export function useGroupFilter(
    items: () => readonly ReachedThroughGroups[],
    options: {chosen?: Ref<string | null>; enabled?: () => boolean} = {},
): GroupFilter {
    const {groups} = provideStationGroups()
    const chosen = options.chosen ?? ref<string | null>(null)

    const offered = computed(() => {
        const among = groupsAmong(groups.value, items())
        const picked = groups.value.find(group => group.uid === chosen.value)
        if (!picked || among.includes(picked)) return among
        return groups.value.filter(group => group === picked || among.includes(group))
    })

    if (options.enabled) {
        watch(options.enabled, enabled => {
            if (!enabled) chosen.value = null
        })
    }

    function passes(viaGroups: readonly string[] | null | undefined): boolean {
        return passesGroupFilter(viaGroups, chosen.value)
    }

    return {chosen, offered, passes}
}
