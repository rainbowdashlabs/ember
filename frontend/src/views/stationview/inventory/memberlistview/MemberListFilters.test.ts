/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {flushPromises, mount} from '@vue/test-utils'
import {describe, expect, it, vi} from 'vitest'
import {useRuleFilter} from '@/components/memberrules/useRuleFilter'
import {emptyBlock} from '@/components/memberrules/ruleDraft'
import MemberRuleFilter from '@/components/memberrules/MemberRuleFilter.vue'
import MemberListFilters from './MemberListFilters.vue'

vi.mock('@/composables/useSession', () => ({useSession: () => ({hasPermission: () => false})}))
vi.mock('@/api', () => ({
    memberRules: {listOperators: async () => ({operators: [], maxDepth: 6, maxChecks: 50}), listFields: async () => []},
    memberGroups: {listGroups: async () => []},
    userTags: {listTags: async () => [], listChoosableTags: async () => []},
}))

/** The inventory's member list filters by the same rule as the station's member list. */
describe('MemberListFilters', () => {
    it('filters by a rule rather than by picked groups and tags', async () => {
        let filter!: ReturnType<typeof useRuleFilter>
        const wrapper = mount({
            components: {MemberListFilters},
            setup() {
                filter = useRuleFilter(async () => [3])
                const table = {visibleColumns: [], columns: [], hidden: new Set(), toggleColumn: () => {}}
                return {filter, table}
            },
            template: `<MemberListFilters :rule-filter="filter" :table="table" :show-empty="false" :show-name="true"
                                          :show-internal-id="false" :show-size="true"/>`,
        }, {global: {stubs: {TableColumnPicker: true}}})

        expect(wrapper.findComponent(MemberRuleFilter).exists()).toBe(true)
        expect(wrapper.text()).toContain('Nach Regel filtern')

        await filter.apply({...emptyBlock(), children: [emptyBlock()]})
        await flushPromises()

        expect(wrapper.text()).toContain('Treffer der Regel: 1')
    })
})
