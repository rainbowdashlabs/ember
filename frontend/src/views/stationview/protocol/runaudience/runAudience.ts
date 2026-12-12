/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import type {RunAudience} from '@/api/generated/schema'
import type {RestrictionSelection} from '@/api/types'

/** The members a selection names to be tested, as the run endpoints take them; empty parts stay out. */
export function runAudienceOf(selection: RestrictionSelection): RunAudience {
    return {
        memberIds: selection.memberIds.length > 0 ? selection.memberIds : undefined,
        userTypes: selection.userTypes.length > 0 ? selection.userTypes : undefined,
        groupIds: selection.groupIds.length > 0 ? selection.groupIds : undefined,
        tagIds: selection.tagIds.length > 0 ? selection.tagIds : undefined,
        mode: selection.mode,
    }
}

/** Whether a selection names anybody to be tested. */
export function namesAnybody(selection: RestrictionSelection): boolean {
    return selection.memberIds.length > 0 || selection.userTypes.length > 0
        || selection.groupIds.length > 0 || selection.tagIds.length > 0
}
