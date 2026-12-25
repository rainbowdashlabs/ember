/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it, vi} from 'vitest'
import {FieldOrigin, FieldType, RuleSubject} from '@/api/generated/schema'
import {loadAssociationRuleCatalog} from './ruleCatalogLoader'

const FIELD = {origin: FieldOrigin.CLUSTER, id: 9, name: 'Verbandseintritt', fieldType: FieldType.DATE, options: []}

vi.mock('@/api', () => ({
    clusterMembers: {getMemberRuleCatalog: async () => ({operators: [], maxDepth: 4, maxChecks: 20, fields: [FIELD]})},
    memberGroups: {},
    memberRules: {},
    userTags: {},
}))

/** What an association's member list filter offers. */
describe('loadAssociationRuleCatalog', () => {
    it('offers the member type and the association fields, and nothing of one station', async () => {
        const catalog = await loadAssociationRuleCatalog()

        expect(catalog.subjects).toEqual([RuleSubject.USER_TYPE, RuleSubject.CLUSTER_FIELD, RuleSubject.AGE])
        expect(catalog.fields).toEqual([FIELD])
        expect(catalog.groups).toEqual([])
        expect(catalog.tags).toEqual([])
        expect(catalog.limits).toEqual({depth: 4, checks: 20})
    })
})
