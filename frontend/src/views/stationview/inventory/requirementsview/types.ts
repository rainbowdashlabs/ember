/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import type { MemberGroup, RequirementRequest, RequirementResponse } from '@/api/generated/schema'
import { StationUserTypeLabels } from '@/api/types'
import { userTypesOf } from '@/util/stationUserTypes'

/**
 * A grouping of inventory requirements rendered as a single card in the
 * requirements view. Each group represents either a user type or a member
 * group.
 */
export interface RequirementGroup {
    type: 'userType' | 'group'
    key: string
    label: string
    items: RequirementResponse[]
}

export { StationUserTypeLabels as userTypeFriendlyNames } from '@/api/types'

/** Who a requirement is about, as the target fields hold it: ids as text, empty where nothing is chosen. */
export interface RequirementTarget {
    targetType: 'userType' | 'group'
    userType: string
    groupId: string
    stationGroupId: string
}

/** Whether somebody is chosen as the target: a member type, or a group where it is keyed to one. */
export function targetChosen(target: RequirementTarget): boolean {
    return target.targetType === 'userType' ? target.userType !== '' : target.groupId !== ''
}

/**
 * What creating a requirement for the target sends. The requirements page and the creation wizard both
 * write requirements through this, so a target is read the same way in both.
 */
export function requirementRequest(target: RequirementTarget, inventoryId: number, quantity: number): RequirementRequest {
    return {
        inventoryId,
        userType: target.targetType === 'userType' ? userTypesOf([target.userType])[0] : undefined,
        groupId: target.targetType === 'group' ? Number(target.groupId) : undefined,
        stationGroupId: target.stationGroupId ? Number(target.stationGroupId) : undefined,
        quantity,
    }
}

/** The readable name of a member type, or the type itself where it has none. */
export function userTypeName(userType: string): string {
    const labels: Record<string, string> = StationUserTypeLabels
    return labels[userType] ?? userType
}

/** The name of a group of members, or its number where the group is not among those given. */
export function groupName(groupId: number, groups: MemberGroup[]): string {
    return groups.find(group => group.id === groupId)?.name ?? `#${groupId}`
}

/** Whom a requirement is for, as the requirements page and the creation wizard show it. */
export function requirementTargetName(target: RequirementTarget, groups: MemberGroup[]): string {
    return target.targetType === 'group' ? groupName(Number(target.groupId), groups) : userTypeName(target.userType)
}
