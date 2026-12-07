/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {stationMembers} from '@/api'
import type {MemberGroup, MemberWithName, UserTag} from '@/api/generated/schema'
import {audienceLists} from '@/components/documents/generation'

/** Whom a time rule can be written for: the station's groups, tags and current members. */
export interface TimeRuleChoices {
    groups: MemberGroup[]
    tags: UserTag[]
    members: MemberWithName[]
}

/**
 * Reads whom time rules can be written for. A template's time rules and the creation wizard both offer
 * these, so the same people are offered in both. Former members are left out, and a member list that
 * cannot be read leaves the rule to groups and tags rather than failing the whole editor.
 */
export async function loadTimeRuleChoices(): Promise<TimeRuleChoices> {
    const [lists, members] = await Promise.all([
        audienceLists(),
        stationMembers.listMembers().catch(() => []),
    ])
    return {groups: lists.groups, tags: lists.tags, members: members.filter(member => !member.formerAt)}
}
