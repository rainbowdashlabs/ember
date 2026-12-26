/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {ref} from 'vue'
import {useI18n} from 'vue-i18n'
import type {RuleNode} from '@/api/generated/schema'
import {describeFailure, type Failure} from '@/util/failure'

/** Asks the server which members a rule matches. */
export type RuleMatcher = (rule: RuleNode) => Promise<number[]>

/**
 * A member list filtered by a rule: the rule asked for, which members the server found it to match, and what went
 * wrong asking. The server evaluates the rule, so a check on a field or an age counts exactly as it does for the
 * rule of a group or tag.
 *
 * @param match asks the server which members a rule matches
 */
export function useRuleFilter(match: RuleMatcher) {
    const {t} = useI18n()

    const rule = ref<RuleNode | null>(null)
    const matched = ref<ReadonlySet<number> | null>(null)
    const running = ref(false)
    const failure = ref<Failure | null>(null)
    let asked = 0

    /**
     * Filters by the rule, or by nothing for null. A later call wins over one still being answered.
     *
     * <p>The rule asked for is held at once, so the builder shows it even where the server refuses it. A refused
     * rule built in place keeps the last result on screen; one loaded from a saved filter clears it, since the
     * list would otherwise show the old rule under the new filter's name.
     *
     * @param next            the rule, or null for none
     * @param clearOnRefusal  whether a refused rule leaves the list unfiltered rather than as it was
     */
    async function apply(next: RuleNode | null, clearOnRefusal = false) {
        const call = ++asked
        failure.value = null
        rule.value = next
        if (next === null) {
            matched.value = null
            running.value = false
            return
        }
        running.value = true
        try {
            const ids = await match(next)
            if (call !== asked) return
            matched.value = new Set(ids)
        } catch (e) {
            if (call !== asked) return
            failure.value = describeFailure(e, t)
            if (clearOnRefusal) matched.value = null
        } finally {
            if (call === asked) running.value = false
        }
    }

    /** The members of a list the applied rule matches, or the whole list while no rule applies. */
    function keep<T extends {id: number}>(list: T[]): T[] {
        const ids = matched.value
        return ids ? list.filter(member => ids.has(member.id)) : list
    }

    return {rule, matched, running, failure, apply, keep}
}

export type RuleFilter = ReturnType<typeof useRuleFilter>
