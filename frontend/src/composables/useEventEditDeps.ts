/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {ref, type Ref} from 'vue'
import {attendance, events, memberGroups as memberGroupsApi, stationMembers, userTags as userTagsApi} from '@/api'
import type {
    AttendanceTemplate,
    EventCategory,
    MemberGroup,
    MemberWithName,
    RegistrationCount,
    UserTag,
} from '@/api/generated/schema'
import {useAsyncLoader} from './useAsyncLoader'
import {usePermissions} from './usePermissions'
import {StationPermission} from '@/api/generated/schema'

/**
 * The rights the server reads the member roster for, any one of them: the gate of `GET /station-members`
 * in `StationMemberRoutes`, which this list follows when that gate changes.
 */
const ROSTER_READERS: readonly StationPermission[] = [
    StationPermission.MEMBER_LIST,
    StationPermission.ATTENDANCE_READ,
    StationPermission.EVENT_EDIT,
    StationPermission.INVENTORY_READ,
    StationPermission.POLL_VIEW_RESULTS,
    StationPermission.PROTOCOL_TESTER,
    StationPermission.TEST_RESULT_READ,
]

export interface UseEventEditDepsOptions {
    /**
     * Also load the station's member roster. Defaults to false. A manager of categories who holds none of the
     * rights the roster is read with skips it, since the server would refuse it, and is offered no members by name.
     */
    withMembers?: boolean
    /** Also load aggregated registration counts per event. Defaults to false. */
    withCounts?: boolean
    /** Run on mount. Defaults to true; set false to defer until {@link reload} is called. */
    autoLoad?: boolean
}

export interface EventEditDeps {
    categories: Ref<EventCategory[]>
    templates: Ref<AttendanceTemplate[]>
    groups: Ref<MemberGroup[]>
    tags: Ref<UserTag[]>
    /** Empty unless `withMembers: true` was passed. */
    members: Ref<MemberWithName[]>
    /** Empty unless `withCounts: true` was passed. */
    registrationCounts: Ref<RegistrationCount[]>
    loading: Ref<boolean>
    error: Ref<string>
    reload: () => Promise<void>
}

/**
 * Loads the common bundle of resources every event-edit / event-list view depends on
 * (categories, attendance templates, member groups, user tags) in a single
 * {@link Promise.all}. Opt-in flags extend the bundle with the member roster and
 * registration counts so views that need them can share the same loader lifecycle
 * instead of stacking their own.
 */
export function useEventEditDeps(options: UseEventEditDepsOptions = {}): EventEditDeps {
    const categories = ref<EventCategory[]>([])
    const templates = ref<AttendanceTemplate[]>([])
    const groups = ref<MemberGroup[]>([])
    const tags = ref<UserTag[]>([])
    const members = ref<MemberWithName[]>([])
    const registrationCounts = ref<RegistrationCount[]>([])
    const {hasPermission, managedEventCategoryIds} = usePermissions()

    const {loading, error, reload} = useAsyncLoader(async () => {
        const readsRoster = !!options.withMembers
            && (managedEventCategoryIds().length === 0 || ROSTER_READERS.some(hasPermission))
        const core = [
            events.listCategories().catch(() => [] as EventCategory[]),
            attendance.listTemplates().catch(() => [] as AttendanceTemplate[]),
            memberGroupsApi.listGroups().catch(() => [] as MemberGroup[]),
            userTagsApi.listChoosableTags().catch(() => [] as UserTag[]),
        ] as const
        const tasks: Promise<unknown>[] = [...core]
        if (readsRoster) tasks.push(stationMembers.listMembers().catch(() => [] as MemberWithName[]))
        if (options.withCounts) tasks.push(events.listRegistrationCounts().catch(() => [] as RegistrationCount[]))
        const results = await Promise.all(tasks)
        categories.value = results[0] as EventCategory[]
        templates.value = results[1] as AttendanceTemplate[]
        groups.value = results[2] as MemberGroup[]
        tags.value = results[3] as UserTag[]
        const optional = results.slice(4)
        if (readsRoster) {
            members.value = optional.shift() as MemberWithName[]
        }
        if (options.withCounts) {
            registrationCounts.value = optional.shift() as RegistrationCount[]
        }
    }, {autoLoad: options.autoLoad})

    return {categories, templates, groups, tags, members, registrationCounts, loading, error, reload}
}
