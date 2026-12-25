/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {describe, expect, it} from 'vitest'
import {RuleNeed, RuleOperator, RuleSubject, type RuleNode} from '@/api/generated/schema'
import type {RuleCatalog} from './ruleCatalog'
import {emptyBlock, emptyCheck} from './ruleDraft'
import {ruleStatus} from './ruleStatus'

const CATALOG: RuleCatalog = {
    options: [{subject: RuleSubject.GROUP, fieldType: null, operator: RuleOperator.IN, need: RuleNeed.NOTHING}],
    fields: [],
    groups: [{id: 4, name: 'Team'}],
    tags: [],
    readsMembers: false,
    limits: {depth: 2, checks: 2},
}

function groupCheck(): RuleNode {
    return {...emptyCheck(), subject: RuleSubject.GROUP, operator: RuleOperator.IN, groupId: 4}
}

/** Where a rule tree stands: what is missing, whether it fits, and whether it can be used. */
describe('ruleStatus', () => {
    it('counts an empty rule as unfinished', () => {
        const status = ruleStatus(emptyBlock(), CATALOG)
        expect(status.emptyBlocks).toBe(1)
        expect(status.ready).toBe(false)
    })

    it('counts a check without a target as missing', () => {
        const status = ruleStatus({...emptyBlock(), children: [emptyCheck()]}, CATALOG)
        expect(status.missing).toBe(1)
        expect(status.ready).toBe(false)
    })

    it('takes a complete rule as ready and full once it holds as many checks as a rule may', () => {
        const one = ruleStatus({...emptyBlock(), children: [groupCheck()]}, CATALOG)
        expect(one).toEqual({missing: 0, emptyBlocks: 0, full: false, fits: true, ready: true})

        const two = ruleStatus({...emptyBlock(), children: [groupCheck(), groupCheck()]}, CATALOG)
        expect(two.full).toBe(true)
        expect(two.ready).toBe(true)
    })

    it('takes a rule beyond the limits as not fitting', () => {
        const deep = {...emptyBlock(), children: [{...emptyBlock(), children: [{...emptyBlock(), children: [groupCheck()]}]}]}
        expect(ruleStatus(deep, CATALOG).fits).toBe(false)
        expect(ruleStatus(deep, CATALOG).ready).toBe(false)
    })
})
