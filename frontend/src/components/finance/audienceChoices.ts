/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import type {MemberCompletion, MemberGroup, UserTag} from '@/api/generated/schema'

/** The people the bookkeepers and viewers of an account, or the owners of a budget, are picked from. */
export interface AudienceChoices {
    groups: MemberGroup[]
    tags: UserTag[]
    members: MemberCompletion[]
}
