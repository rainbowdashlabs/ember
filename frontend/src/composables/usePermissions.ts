/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {StationPermission, type StationModule} from '@/api/generated/schema'
import {sessionState} from '@/util/sessionState'
import {actingStationState} from '@/util/actingStationState'
import {moduleRuns} from '@/data/stationModules'

/**
 * Declarative permission groups behind the named helpers below. A group is granted as soon
 * as the session carries any single permission listed in it, so a one-entry group expresses
 * a plain "may manage X" check and a longer group expresses "has any X permission at all".
 */
const PERMISSION_GROUPS = {
    stationManagement: [
        StationPermission.STATION_ADMINISTRATOR,
        StationPermission.STATION_GENERAL,
        StationPermission.STATION_LOOK_AND_FEEL,
        StationPermission.STATION_MAIL,
        StationPermission.STATION_MODULES,
        StationPermission.STATION_IMPORT_EXPORT,
        StationPermission.STATION_STATISTICS,
    ],
    memberManagement: [StationPermission.MEMBER_MANAGER],
    memberAccess: [
        StationPermission.MEMBER_MANAGER,
        StationPermission.MEMBER_LIST,
        StationPermission.MEMBER_READ,
        StationPermission.MEMBER_EDIT,
        StationPermission.MEMBER_NOTES,
        StationPermission.MEMBER_CHANGES,
        StationPermission.MEMBER_MANAGE_GROUP,
        StationPermission.MEMBER_MANAGE_TAGS,
        StationPermission.MEMBER_FIELDS,
    ],
    guardian: [StationPermission.MEMBER_GUARDIAN],
    inventoryManagement: [StationPermission.INVENTORY_MANAGER],
    exchangeManagement: [StationPermission.INVENTORY_MOVEMENTS],
    attendanceManagement: [StationPermission.ATTENDANCE_MANAGER],
    attendanceAccess: [
        StationPermission.ATTENDANCE_MANAGER,
        StationPermission.ATTENDANCE_READ,
        StationPermission.ATTENDANCE_EDIT,
        StationPermission.ATTENDANCE_CONFIGURE,
        StationPermission.ATTENDANCE_EXPORT,
    ],
    attendanceExport: [StationPermission.ATTENDANCE_EXPORT],
    newsManagement: [StationPermission.NEWS_MANAGER],
    waitlistAccess: [
        StationPermission.WAITLIST_MANAGER,
        StationPermission.WAITLIST_READ,
        StationPermission.WAITLIST_ADD,
        StationPermission.WAITLIST_EDIT,
    ],
    knowledgeEditing: [StationPermission.KNOWLEDGE_EDIT],
    protocolManagement: [StationPermission.PROTOCOL_MANAGER],
    protocolTesting: [StationPermission.PROTOCOL_TESTER],
    boardManagement: [StationPermission.BOARD_MANAGER],
    federationManagement: [StationPermission.STATION_FEDERATION],
} as const satisfies Record<string, readonly StationPermission[]>

type PermissionGroup = keyof typeof PERMISSION_GROUPS

/** An appointment or event group as far as who runs it goes: the category it is filed under, if any. */
export interface FiledUnder {
    categoryId?: number | null
}

/**
 * Permission checks for the signed-in session. Every named helper is a thin read over
 * {@link PERMISSION_GROUPS}; the names are the public API and are consumed through
 * {@code useSession}, which composes them in.
 *
 * <p>Take it at the top of a setup or a composable, before anything is awaited: the session and the
 * acting station behind the checks are held per request.
 */
export function usePermissions() {
    const session = sessionState()
    const acting = actingStationState()

    /**
     * Whether the caller may do this at the station the request is for.
     *
     * <p>Usually that is the station they belong to. While a screen is open on the association's side, it is
     * the station the association owns, where its knowledge base, news and calendar are kept: those screens
     * are the station's own and ask the station's own question, and the answer there comes from what the
     * reader holds at the association rather than from any membership, which they do not have.
     */
    function hasPermission(permission: string): boolean {
        const info = session.value.info
        const held = acting.current() ? info?.ownStationPermissions : info?.permissions
        return held?.includes(permission) ?? false
    }

    /**
     * Whether the caller holds a permission at the cluster they are acting for. Separate from the station
     * check because the two sets are separate: one person can hold everything at a cluster and nothing at its
     * stations.
     */
    function hasClusterPermission(permission: string): boolean {
        return session.value.info?.clusterPermissions?.includes(permission) ?? false
    }

    function hasAny(group: PermissionGroup): boolean {
        return PERMISSION_GROUPS[group].some(permission => hasPermission(permission))
    }

    function isAdmin(): boolean {
        return session.value.info?.instanceUserType === 'ADMINISTRATOR'
    }

    /**
     * Whether the caller may edit the account behind a name on a station's roll.
     *
     * <p>The station right is the ordinary way in. Whoever administers the instance is let in beside it,
     * because of the one account nobody else can help: an administrator whose address cannot be written
     * to cannot correct it themselves, since the confirmation would go to the address being corrected,
     * and the person who can do it for them need not be at their station.
     */
    function canEditMemberAccounts(): boolean {
        return hasPermission(StationPermission.MEMBER_EDIT) || isAdmin()
    }

    /**
     * Whether the station has a module or a part of one. A part is off whenever its module is, which the
     * server already reflects by listing it too; asking the parent as well keeps that true for any list.
     */
    function isModuleEnabled(module: StationModule): boolean {
        const disabled = session.value.info?.disabledModules ?? []
        return moduleRuns(module, candidate => !disabled.includes(candidate))
    }

    /**
     * The event categories the caller manages at their own station. None while a screen acts for the
     * association's station, where only the rights held there count.
     */
    function managedEventCategoryIds(): readonly number[] {
        if (acting.current()) return []
        return session.value.info?.managedEventCategoryIds ?? []
    }

    /** Whether the caller manages a category; an appointment without a category belongs to nobody's. */
    function managesCategory(categoryId?: number | null): boolean {
        return categoryId != null && managedEventCategoryIds().includes(categoryId)
    }

    /**
     * Whether the caller may change an appointment: they edit every appointment, or they manage the
     * category it is filed under. A part of an event group arrives with the category it takes effect with.
     */
    function canManageEvent(event: FiledUnder): boolean {
        return hasPermission(StationPermission.EVENT_EDIT) || managesCategory(event.categoryId)
    }

    /** Whether the caller handles the sign-ups of an appointment: every sign-up, or those of its category. */
    function canHandleSignUps(event: FiledUnder): boolean {
        return hasPermission(StationPermission.EVENT_REGISTRATION) || managesCategory(event.categoryId)
    }

    /**
     * Whether the caller signs somebody else up for an appointment, past its deadline too: they run every
     * appointment, or they manage its category. Deciding the sign-ups alone does not reach this.
     */
    function canSignUpOthers(event: FiledUnder): boolean {
        return hasPermission(StationPermission.EVENT_MANAGER) || managesCategory(event.categoryId)
    }

    /** Whether the caller creates appointments at all: they edit every one, or manage some category. */
    function canCreateEvents(): boolean {
        return hasPermission(StationPermission.EVENT_EDIT) || managedEventCategoryIds().length > 0
    }

    /** Whether the caller may change an event group: they edit every appointment, or manage its category. */
    function canManageGroup(group: FiledUnder): boolean {
        return canManageEvent(group)
    }

    /** Whether the caller handles the sign-ups of an event group, the same way as of an appointment. */
    function canHandleGroupSignUps(group: FiledUnder): boolean {
        return canHandleSignUps(group)
    }

    return {
        hasPermission,
        hasClusterPermission,
        managedEventCategoryIds,
        managesCategory,
        canManageEvent,
        canHandleSignUps,
        canSignUpOthers,
        canCreateEvents,
        canManageGroup,
        canHandleGroupSignUps,
        isAdmin,
        canEditMemberAccounts,
        isModuleEnabled,
        isManager: () => hasAny('stationManagement'),
        canManageMembers: () => hasAny('memberManagement'),
        hasAnyMemberPermission: () => hasAny('memberAccess'),
        isGuardian: () => hasAny('guardian'),
        canManageInventory: () => hasAny('inventoryManagement'),
        canManageExchanges: () => hasAny('exchangeManagement'),
        canManageAttendance: () => hasAny('attendanceManagement'),
        hasAnyAttendancePermission: () => hasAny('attendanceAccess'),
        canExportAttendance: () => hasAny('attendanceExport'),
        canManageNews: () => hasAny('newsManagement'),
        hasAnyWaitlistPermission: () => hasAny('waitlistAccess'),
        canEditKnowledge: () => hasAny('knowledgeEditing'),
        canManageProtocol: () => hasAny('protocolManagement'),
        canTestProtocol: () => hasAny('protocolTesting'),
        canManageBoards: () => hasAny('boardManagement'),
        canManageFederation: () => hasAny('federationManagement'),
    }
}
