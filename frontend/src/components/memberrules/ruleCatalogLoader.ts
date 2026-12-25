/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {memberGroups, memberRules, userTags} from '@/api'
import {TagVisibility, type UserTag} from '@/api/generated/schema'
import type {RuleCatalog} from './ruleCatalog'

/** What a catalog is loaded for. */
export interface RuleCatalogRequest {
    /** Whether the reader may read members, which offers checks on member data and the fields to check. */
    readsMembers: boolean
    /** Whether private tags are offered: for the rule of a private tag, or a filter of a reader who sees them. */
    privateTags: boolean
    /** The label of a private tag, so the picker distinguishes it from a public one. */
    privateTagLabel: (name: string) => string
}

/**
 * Loads what the rule builder offers in its pickers: the operators and limits, the fields the reader may read,
 * the groups, and the tags the rule may check.
 */
export async function loadRuleCatalog(request: RuleCatalogRequest): Promise<RuleCatalog> {
    const [table, fields, groups, tags] = await Promise.all([
        memberRules.listOperators(),
        request.readsMembers ? memberRules.listFields() : Promise.resolve([]),
        memberGroups.listGroups(),
        request.privateTags ? userTags.listTags() : userTags.listChoosableTags(),
    ])
    const tagLabel = (tag: UserTag) =>
        tag.visibility === TagVisibility.PRIVATE ? request.privateTagLabel(tag.name) : tag.name
    return {
        options: table.operators,
        fields,
        groups: groups.map(group => ({id: group.id, name: group.name ?? ''})),
        tags: tags.map(tag => ({id: tag.id, name: tagLabel(tag)})),
        readsMembers: request.readsMembers,
        limits: {depth: table.maxDepth, checks: table.maxChecks},
    }
}
