/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {mount} from '@vue/test-utils'
import {describe, expect, it} from 'vitest'
import FillInBlankInput from './FillInBlankInput.vue'
import {wordListOf} from './fillWords'

/** A gap question with a word list is answered by choosing words; without one, by typing them. */
describe('FillInBlankInput', () => {
    it('offers the words of a test in the order given, one choice per gap', async () => {
        const wrapper = mount(FillInBlankInput, {
            props: {config: {text: 'Das ___ löscht.', gapCount: 1, useDropdown: true, wordBank: ['Wasser', 'Sand']}, disabled: false, fillGaps: {}},
        })

        const select = wrapper.find('[data-testid="fill-gap-select"]')
        expect(select.findAll('option').map(option => option.text()).slice(1)).toEqual(['Wasser', 'Sand'])
        await select.setValue('Sand')
        expect(wrapper.emitted('setFillGap')).toEqual([[0, 'Sand']])
    })

    it('hides the bracketed answers of a full configuration the way a test shows its text', () => {
        const training = mount(FillInBlankInput, {
            props: {config: {text: 'Ein C-Schlauch ist [15 Meter] lang.', answers: ['15 Meter']}, disabled: false, fillGaps: {}},
        })
        const test = mount(FillInBlankInput, {
            props: {config: {text: 'Ein C-Schlauch ist ___ lang.', gapCount: 1}, disabled: false, fillGaps: {}},
        })

        expect(training.find('[data-testid="fill-gap-text"]').text()).toBe('Ein C-Schlauch ist ___ lang.')
        expect(test.find('[data-testid="fill-gap-text"]').text()).toBe('Ein C-Schlauch ist ___ lang.')
    })

    it('keeps text fields without a word list', () => {
        const wrapper = mount(FillInBlankInput, {
            props: {config: {gapCount: 2, useDropdown: false, wordBank: ['Wasser']}, disabled: false, fillGaps: {}},
        })

        expect(wrapper.find('[data-testid="fill-gap-select"]').exists()).toBe(false)
        expect(wrapper.findAll('input')).toHaveLength(2)
    })
})

/** Training builds the word list from the full configuration and mixes it there. */
describe('wordListOf', () => {
    it('builds the list from answers and wrong words and puts it in order', () => {
        const reversed = (words: string[]) => [...words].reverse()

        expect(wordListOf({useDropdown: true, answers: ['Wasser'], distractors: ['Sand', 'Erde']}, reversed))
            .toEqual(['Erde', 'Sand', 'Wasser'])
    })

    it('takes the list of a test as it comes and offers none without the choice switched on', () => {
        expect(wordListOf({useDropdown: true, wordBank: ['B', 'A']}, () => [])).toEqual(['B', 'A'])
        expect(wordListOf({useDropdown: false, answers: ['A']})).toEqual([])
    })

    it('mixes the list for training', () => {
        const list = wordListOf({useDropdown: true, answers: ['A', 'B'], distractors: ['C', 'D']})

        expect([...list].sort()).toEqual(['A', 'B', 'C', 'D'])
    })
})
