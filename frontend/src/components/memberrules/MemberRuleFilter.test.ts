/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {flushPromises, mount} from '@vue/test-utils'
import {afterEach, beforeEach, describe, expect, it, vi} from 'vitest'
import {RuleNeed, RuleOperator, RuleSubject, type RuleNode} from '@/api/generated/schema'
import type {RuleCatalog} from './ruleCatalog'
import {emptyBlock, emptyCheck} from './ruleDraft'
import {useRuleFilter} from './useRuleFilter'
import MemberRuleFilter from './MemberRuleFilter.vue'

vi.mock('@/composables/useSession', () => ({useSession: () => ({hasPermission: () => false})}))

const CATALOG: RuleCatalog = {
    options: [{subject: RuleSubject.GROUP, fieldType: null, operator: RuleOperator.IN, need: RuleNeed.NOTHING}],
    fields: [],
    groups: [{id: 4, name: 'Team'}],
    tags: [],
    readsMembers: false,
    limits: {depth: 6, checks: 50},
}

const RULE: RuleNode = {
    ...emptyBlock(),
    children: [{...emptyCheck(), subject: RuleSubject.GROUP, operator: RuleOperator.IN, groupId: 4}],
}

/** Mounts the filter around a fresh rule filter, the way a member list holds one. */
function filterBar(match = vi.fn().mockResolvedValue([1, 2])) {
    let filter!: ReturnType<typeof useRuleFilter>
    const wrapper = mount({
        components: {MemberRuleFilter},
        setup() {
            filter = useRuleFilter(match)
            return {filter, loadCatalog: async () => CATALOG}
        },
        template: '<MemberRuleFilter :filter="filter" :load-catalog="loadCatalog"/>',
    })
    return {wrapper, filter: () => filter, match}
}

function button(wrapper: ReturnType<typeof mount>, label: string) {
    return wrapper.findAll('button').find(candidate => candidate.text().includes(label))
}

/** Lets the builder's pause after the last change run out, then the server answer. */
async function settle() {
    await vi.advanceTimersByTimeAsync(500)
    await flushPromises()
}

/**
 * Filtering a member list by a rule: a rule applies once complete and after a pause, an unfinished one leaves the
 * list alone, removing it filters nothing, and a rule applied from a saved filter shows up in the builder.
 *
 * @vitest-environment happy-dom
 */
describe('MemberRuleFilter', () => {
    beforeEach(() => vi.useFakeTimers())
    afterEach(() => vi.useRealTimers())

    it('applies a rule once it is complete, and removes it again', async () => {
        const {wrapper, filter, match} = filterBar()
        await button(wrapper, 'Nach Regel filtern')!.trigger('click')
        await flushPromises()

        await button(wrapper, 'Bedingung')!.trigger('click')
        await wrapper.get('select[aria-label="Worauf"]').setValue(RuleSubject.GROUP)
        await settle()
        expect(match).not.toHaveBeenCalled()

        await wrapper.get('select[aria-label="Gruppe wählen"]').setValue('4')
        expect(match).not.toHaveBeenCalled()
        await settle()

        expect(match).toHaveBeenCalledTimes(1)
        expect(filter().matched.value).toEqual(new Set([1, 2]))
        expect(wrapper.text()).toContain('Treffer der Regel: 2')
        expect(wrapper.text()).toContain('Regel-Filter, Bedingungen: 1')

        await button(wrapper, 'Regel-Filter entfernen')!.trigger('click')
        await settle()
        expect(filter().rule.value).toBeNull()
        expect(filter().matched.value).toBeNull()
        expect(match).toHaveBeenCalledTimes(1)
        expect(wrapper.text()).toContain('Nach Regel filtern')
    })

    it('shows a rule applied from a saved filter in the builder without asking twice', async () => {
        const {wrapper, filter, match} = filterBar()

        await filter().apply(RULE, true)
        await settle()

        expect(match).toHaveBeenCalledTimes(1)
        expect((wrapper.get('select[aria-label="Gruppe wählen"]').element as HTMLSelectElement).value).toBe('4')
        expect(wrapper.text()).toContain('Regel-Filter, Bedingungen: 1')
    })
})
