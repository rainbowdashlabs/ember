/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import type {RuleNode} from '@/api/generated/schema'
import type {RuleCatalog} from './ruleCatalog'
import {countChecks, countEmptyBlocks, depthOf, incompleteChecks} from './ruleDraft'

/** How far a rule tree is from being usable. */
export interface RuleStatus {
    /** Checks that still lack a target, an operator or a value. */
    missing: number
    /** Blocks without any condition. */
    emptyBlocks: number
    /** Whether the rule holds as many checks as a rule may, so nothing more can be added. */
    full: boolean
    /** Whether the rule stays within the depth and the number of checks a rule may have. */
    fits: boolean
    /** Whether the rule is complete and fits, ready to be saved or applied. */
    ready: boolean
}

/** Where a rule tree stands against the catalog it was built from. */
export function ruleStatus(rule: RuleNode, catalog: RuleCatalog): RuleStatus {
    const checks = countChecks(rule)
    const missing = incompleteChecks(rule, catalog.options, catalog.fields)
    const emptyBlocks = countEmptyBlocks(rule)
    const fits = checks <= catalog.limits.checks && depthOf(rule) <= catalog.limits.depth
    return {
        missing,
        emptyBlocks,
        full: checks >= catalog.limits.checks,
        fits,
        ready: missing === 0 && emptyBlocks === 0 && fits,
    }
}
