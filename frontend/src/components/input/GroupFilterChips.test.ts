/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {mount} from '@vue/test-utils'
import {describe, expect, it} from 'vitest'
import GroupFilterChips from './GroupFilterChips.vue'
import type {FederationGroupSummary} from '@/api/generated/schema'

const groups = [{uid: 'a', name: 'Kreis Nord'}, {uid: 'b', name: 'Kreis Süd'}] as FederationGroupSummary[]

function chips(chosen: string | null, offered = groups) {
    return mount(GroupFilterChips, {props: {groups: offered, modelValue: chosen}, global: {stubs: {'font-awesome-icon': true}}})
}

/** The group filter is one coloured chip per group; choosing the chosen one again shows everything. */
describe('GroupFilterChips', () => {
    it('chooses a group and lets go of it again', async () => {
        const open = chips(null)
        await open.get('[data-testid="group-filter-b"]').trigger('click')
        expect(open.emitted('update:modelValue')).toEqual([['b']])

        const unchosen = chips('b')
        await unchosen.get('[data-testid="group-filter-b"]').trigger('click')

        expect(unchosen.emitted('update:modelValue')).toEqual([[null]])
    })

    it('marks the chosen chip as pressed', () => {
        const wrapper = chips('a')

        expect(wrapper.get('[data-testid="group-filter-a"]').attributes('aria-pressed')).toBe('true')
        expect(wrapper.get('[data-testid="group-filter-b"]').attributes('aria-pressed')).toBe('false')
    })

    it('is not drawn without groups', () => {
        expect(chips(null, []).find('[data-testid="group-filter"]').exists()).toBe(false)
    })
})
