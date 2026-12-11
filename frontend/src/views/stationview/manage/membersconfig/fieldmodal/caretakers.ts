/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import type {PermissionNode} from '@/api/generated/schema'
import type {CaretakerChoice} from '@/api/profileFields'

/** Whether two lists name the same groups with the same access, in whatever order. */
export function sameCaretakers(a: CaretakerChoice[], b: CaretakerChoice[]): boolean {
    if (a.length !== b.length) return false
    const accessOf = new Map(a.map(entry => [entry.groupId, entry.access]))
    return b.every(entry => accessOf.get(entry.groupId) === entry.access)
}

/**
 * Whether permissions granted directly reach a permission, themselves or through what they include.
 *
 * @param hierarchy every permission with the ones it includes directly
 * @param granted   the permissions granted
 * @param target    the permission asked about
 */
export function reaches(hierarchy: PermissionNode[], granted: string[], target: string): boolean {
    const includes = new Map(hierarchy.map(node => [node.name, node.children]))
    const seen = new Set<string>()
    const open = [...granted]
    while (open.length > 0) {
        const name = open.pop()!
        if (name === target) return true
        if (seen.has(name)) continue
        seen.add(name)
        open.push(...(includes.get(name) ?? []))
    }
    return false
}
