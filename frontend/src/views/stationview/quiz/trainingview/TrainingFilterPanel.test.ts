/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it, vi} from 'vitest'
import {mount} from '@vue/test-utils'
import TrainingFilterPanel from './TrainingFilterPanel.vue'
import {NO_TRAINING_FILTER, type TrainingFilter} from '@/api/quiz'

vi.mock('vue-i18n', () => ({useI18n: () => ({t: (key: string) => key})}))

function panel() {
    const state = {filter: {...NO_TRAINING_FILTER} as TrainingFilter}
    const wrapper = mount(TrainingFilterPanel, {
        props: {
            modelValue: state.filter,
            categories: [{id: 3, name: 'Knoten', questions: 4}],
            'onUpdate:modelValue': (value: TrainingFilter) => {
                state.filter = value
                void wrapper.setProps({modelValue: value})
            },
        },
    })
    return {wrapper, state}
}

/** The filter picks categories by chip and a range of levels by two clicks on the strip. */
describe('TrainingFilterPanel', () => {
    it('picks a category and a range of levels', async () => {
        const {wrapper, state} = panel()

        await wrapper.get('[data-testid="training-category-3"]').trigger('click')
        await wrapper.get('[data-testid="training-level-7"]').trigger('click')
        await wrapper.get('[data-testid="training-level-3"]').trigger('click')

        expect(state.filter).toEqual({categoryIds: [3], minDifficulty: 3, maxDifficulty: 7, ratedOnly: false})
        expect(wrapper.get('[data-testid="training-level-5"]').attributes('aria-pressed')).toBe('true')

        await wrapper.get('[data-testid="training-levels-clear"]').trigger('click')
        expect(state.filter.minDifficulty).toBeNull()
    })
})
