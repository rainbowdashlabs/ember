/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import type {MemberGroup, TemplateGroupEntry} from '@/api/generated/schema'
import {moveWithin} from '@/util/reorder'

/**
 * The groups of an attendance template as a list, changed the same way in the template editor and the
 * creation wizard: each change numbers the positions again from zero.
 */
function renumbered(groups: TemplateGroupEntry[]): TemplateGroupEntry[] {
    return groups.map((group, position) => ({...group, position}))
}

/** The groups with one more at the end. */
export function withGroupAdded(groups: TemplateGroupEntry[], groupId: number): TemplateGroupEntry[] {
    return renumbered([...groups, {groupId, position: groups.length}])
}

/** The groups without the given one. */
export function withGroupRemoved(groups: TemplateGroupEntry[], groupId: number): TemplateGroupEntry[] {
    return renumbered(groups.filter(group => group.groupId !== groupId))
}

/** The groups with one moved to another place. */
export function withGroupMoved(groups: TemplateGroupEntry[], fromIndex: number, toIndex: number): TemplateGroupEntry[] {
    return renumbered(moveWithin(groups, fromIndex, toIndex))
}

/** The name of a template's group, or its number where the group is not among those given. */
export function templateGroupName(groups: MemberGroup[], groupId: number): string {
    return groups.find(group => group.id === groupId)?.name ?? `#${groupId}`
}
