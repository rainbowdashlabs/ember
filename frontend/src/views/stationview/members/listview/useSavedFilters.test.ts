/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {beforeEach, describe, expect, it, vi} from 'vitest'
import {ref} from 'vue'
import {emptyTableState} from '@/composables/useDataTable'
import type {RuleNode} from '@/api/generated/schema'
import {presetOf, useSavedFilters, type SavedRuleFilter} from './useSavedFilters'

const createFilter = vi.fn()
const listFilters = vi.fn()

vi.mock('@/api', () => ({
    savedFilters: {
        createFilter: (...args: unknown[]) => createFilter(...args),
        listFilters: (...args: unknown[]) => listFilters(...args),
        deleteFilter: vi.fn(),
    },
}))
vi.mock('vue-i18n', () => ({useI18n: () => ({t: (key: string) => key})}))

const RULE = {kind: 'ALL', children: []} as unknown as RuleNode

/** The saved filters of a list holding one tab, with a rule filter that records what it is asked to apply. */
function savedFilters(current: RuleNode | null = null) {
    const applied: (RuleNode | null)[] = []
    const ruleFilter: SavedRuleFilter = {current: () => current, apply: rule => { applied.push(rule) }}
    const tabStates = ref({ALL: emptyTableState()})
    const filters = useSavedFilters(tabStates, ref('ALL'), ruleFilter)
    return {filters, applied}
}

describe('useSavedFilters', () => {
    beforeEach(() => {
        vi.clearAllMocks()
        listFilters.mockResolvedValue([])
        createFilter.mockResolvedValue({})
    })

    it('brings back the empty filters a saved filter was stored with', () => {
        const stored = JSON.stringify({tab: 'MEMBER', multiFilters: {groups: ['Jugend']}, emptyFilters: ['12']})

        const preset = presetOf(4, 'Ohne Ausweis', stored)

        expect(preset.emptyFilters).toEqual(['12'])
        expect(preset.multiFilters).toEqual({groups: ['Jugend']})
        expect(preset.tab).toBe('MEMBER')
    })

    it('reads a filter saved before empty filters were kept as having none', () => {
        const preset = presetOf(5, 'Alt', JSON.stringify({tab: 'ALL', multiFilters: {}}))

        expect(preset.emptyFilters).toEqual([])
    })

    it('brings back the rule a saved filter was stored with', () => {
        const preset = presetOf(6, 'Regel', JSON.stringify({tab: 'ALL', multiFilters: {}, rule: RULE}))

        expect(preset.rule).toEqual(RULE)
    })

    it('reads a filter saved before rules were kept as having none', () => {
        const preset = presetOf(7, 'Alt', JSON.stringify({tab: 'ALL', multiFilters: {}}))

        expect(preset.rule).toBeNull()
    })

    it('saves the rule the list is filtered by', async () => {
        const {filters} = savedFilters(RULE)

        await filters.saveCurrentFilter('Mit Regel')

        const stored = JSON.parse(createFilter.mock.calls[0]![0].filterData)
        expect(stored.rule).toEqual(RULE)
    })

    it('applies the rule of a saved filter, and clears a rule left from before when it has none', () => {
        const {filters, applied} = savedFilters()

        filters.applyFilter({name: 'Regel', tab: 'ALL', multiFilters: {}, emptyFilters: [], rule: RULE})
        filters.applyFilter(presetOf(8, 'Alt', JSON.stringify({tab: 'ALL', multiFilters: {}})))

        expect(applied).toEqual([RULE, null])
    })

    it('clears the rule with the other filters', () => {
        const {filters, applied} = savedFilters(RULE)

        filters.clearFilters()

        expect(applied).toEqual([null])
    })
})
