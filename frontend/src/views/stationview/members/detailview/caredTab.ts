/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import type {MergedField} from '@/api/generated/schema'

/** How the tab of looked-after fields stands on one member's page, if at all. */
export type CaredTabKind = 'profile' | 'cared' | null

/**
 * Which tab of looked-after fields a member's page carries.
 *
 * <p>A reader who may only list members reads the member through it alone, so it is their profile tab. A reader
 * of the register reads the profile on its own tab, and gets this one beside it only where a group of theirs
 * writes some of the member's answers and they may not edit members anyway.
 *
 * @param listsOnly         whether the reader may only list members
 * @param writesCaredFields whether a reader of the register writes looked-after answers of this member
 */
export function caredTabKind(listsOnly: boolean, writesCaredFields: boolean): CaredTabKind {
    if (listsOnly) return 'profile'
    return writesCaredFields ? 'cared' : null
}

/** Whether the server's form of a member leaves any question open to this reader. */
export function leavesOpen(form: readonly MergedField[]): boolean {
    return form.some(field => !field.readonly && !field.readonlyAtStation)
}

/**
 * Whether the reader acts for the member: it is themselves or somebody in their care, whose profile they
 * reach whole and edit elsewhere.
 */
export function actsFor(memberId: number, ownMemberId: number, wardIds: readonly number[]): boolean {
    return memberId === ownMemberId || wardIds.includes(memberId)
}
