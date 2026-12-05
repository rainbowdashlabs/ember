/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it} from 'vitest'
import {mount} from '@vue/test-utils'
import ChoiceCards from './ChoiceCards.vue'

const options = [
    {value: 'a', label: 'Eins', hint: 'Das erste', testId: 'choice-a'},
    {value: 'b', label: 'Zwei', testId: 'choice-b'},
]

describe('ChoiceCards', () => {
    it('writes each answer out with its hint and marks the chosen one', () => {
        const wrapper = mount(ChoiceCards<string>, {props: {options, modelValue: 'b', label: 'Frage'}})

        expect(wrapper.get('[role="radiogroup"]').attributes('aria-label')).toBe('Frage')
        expect(wrapper.get('[data-testid="choice-a"]').text()).toContain('Das erste')
        expect(wrapper.get('[data-testid="choice-a"]').attributes('aria-checked')).toBe('false')
        expect(wrapper.get('[data-testid="choice-b"]').attributes('aria-checked')).toBe('true')
    })

    it('answers with the picked card', async () => {
        const wrapper = mount(ChoiceCards<string>, {props: {options, modelValue: null}})

        await wrapper.get('[data-testid="choice-a"]').trigger('click')

        expect(wrapper.emitted('update:modelValue')).toEqual([['a']])
        expect(wrapper.emitted('picked')).toEqual([['a']])
    })
})
