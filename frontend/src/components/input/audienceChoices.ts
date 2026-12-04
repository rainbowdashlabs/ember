/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import type {MemberCompletion, MemberGroup, UserTag} from '@/api/generated/schema'

/** The people an audience picker offers: groups, tags and members one by one. */
export interface AudienceChoices {
    groups: MemberGroup[]
    tags: UserTag[]
    members: MemberCompletion[]
}
