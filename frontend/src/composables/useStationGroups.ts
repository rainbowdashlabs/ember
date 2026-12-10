/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {inject, onMounted, provide, reactive, ref, type InjectionKey, type Ref} from 'vue'
import {federationGroups} from '@/api'
import type {FederationGroupMember, FederationGroupSummary} from '@/api/generated/schema'

/** The station's federation groups and, once asked for, the members of single ones. */
export interface StationGroups {
    /** The groups the station is a member of, by name. Empty until loaded and where they cannot be read. */
    groups: Ref<FederationGroupSummary[]>
    /** Whether the groups were read. */
    loaded: Ref<boolean>
    /** Reads the groups again. */
    reload: () => Promise<void>
    /** The group with this uid, or undefined for one the station is not a member of. */
    byUid: (uid: string) => FederationGroupSummary | undefined
    /** The members of a group read so far, keyed by group uid: null while loading, empty where they cannot be read. */
    members: Record<string, FederationGroupMember[] | null>
    /** Reads the members of a group, once. */
    loadMembers: (uid: string) => Promise<void>
}

/**
 * The federation groups of the signed-in station, for share pickers, badges and filters.
 *
 * <p>Every component that calls it reads the groups once of its own, on mount unless `autoLoad` is false. A failed
 * read leaves the list empty: a picker then offers partners only, and a badge for a group the station does not know
 * is not drawn. Members are read per group on demand from the group's page, since only a picked group shows them.
 */
export function useStationGroups(options: {autoLoad?: boolean} = {}): StationGroups {
    const groups = ref<FederationGroupSummary[]>([])
    const loaded = ref(false)
    const members = reactive<Record<string, FederationGroupMember[] | null>>({})

    async function reload() {
        try {
            groups.value = (await federationGroups.overview()).groups
        } catch {
            groups.value = []
        }
        loaded.value = true
    }

    function byUid(uid: string) {
        return groups.value.find(group => group.uid === uid)
    }

    async function loadMembers(uid: string) {
        if (uid in members) return
        members[uid] = null
        try {
            members[uid] = (await federationGroups.detail(uid)).members
        } catch {
            members[uid] = []
        }
    }

    if (options.autoLoad !== false) onMounted(reload)

    return {groups, loaded, reload, byUid, members, loadMembers}
}

/** Where a view hands its station's groups down to the group badges of the items it lists. */
export const STATION_GROUPS: InjectionKey<Ref<FederationGroupSummary[]>> = Symbol('stationGroups')

/**
 * Where a help page hands down the members of its sample groups, so a picked group shows them without asking
 * the server.
 */
export const GROUP_MEMBERS: InjectionKey<Readonly<Record<string, FederationGroupMember[]>>> = Symbol('groupMembers')

/**
 * Reads the station's groups and hands them to every group badge below, so a list of shared items reads them once
 * instead of once per item and without passing them through each row.
 */
export function provideStationGroups(): StationGroups {
    const stationGroups = useStationGroups()
    provide(STATION_GROUPS, stationGroups.groups)
    return stationGroups
}

/**
 * The station's groups as a view above handed them down, or read here where none did. A component that only needs
 * them in some uses passes `needed`, which is asked once on mount: a help page showing the component with demo data
 * leaves it false and nothing is requested.
 */
export function stationGroupsHere(needed: () => boolean = () => true): Ref<FederationGroupSummary[]> {
    const provided = inject(STATION_GROUPS, null)
    if (provided) return provided
    const own = useStationGroups({autoLoad: false})
    onMounted(() => {
        if (needed()) void own.reload()
    })
    return own.groups
}

/**
 * The groups of these the station is still a member of, for a share taken over from elsewhere: the server refuses a
 * group the station has left. None where the station's groups cannot be read.
 */
export async function stillJoined(groupUids: readonly string[]): Promise<string[]> {
    try {
        const joined = new Set((await federationGroups.overview()).groups.map(group => group.uid))
        return groupUids.filter(uid => joined.has(uid))
    } catch {
        return []
    }
}
