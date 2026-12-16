/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import type {MergedField} from '@/api/generated/schema'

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
