/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {mount} from '@vue/test-utils'
import {afterEach, describe, expect, it} from 'vitest'
import {nextTick} from 'vue'
import FillInBlankInput from './FillInBlankInput.vue'
import {usedWordFlags, wordListOf} from './fillWords'

/** A gap question with a word list is answered by choosing words; without one, by typing them. */
describe('FillInBlankInput', () => {
    afterEach(() => {
        document.body.innerHTML = ''
    })

    async function openGap(gap: {trigger: (event: string) => Promise<void>}): Promise<HTMLElement[]> {
        await gap.trigger('click')
        await nextTick()
        return [...document.body.querySelectorAll<HTMLElement>('[data-testid="fill-gap-word"]')]
    }

    it('offers the words of a test in the order given, one choice per gap', async () => {
        const wrapper = mount(FillInBlankInput, {
            attachTo: document.body,
            props: {config: {text: 'Das ___ löscht.', gapCount: 1, wordBank: ['Wasser', 'Sand']}, disabled: false, fillGaps: {}},
        })

        const words = await openGap(wrapper.get('[data-testid="fill-gap-select"]'))
        expect(words.map(word => word.textContent?.trim())).toEqual(['Wasser', 'Sand'])
        words[1]!.click()
        expect(wrapper.emitted('setFillGap')).toEqual([[0, 'Sand']])
        wrapper.unmount()
    })

    it('hides the bracketed answers of a full configuration the way a test shows its text', () => {
        const training = mount(FillInBlankInput, {
            props: {config: {text: 'Ein C-Schlauch ist [15 Meter] lang.', answers: ['15 Meter']}, disabled: false, fillGaps: {}},
        })
        const test = mount(FillInBlankInput, {
            props: {config: {text: 'Ein C-Schlauch ist ___ lang.', gapCount: 1}, disabled: false, fillGaps: {}},
        })

        for (const wrapper of [training, test]) {
            const text = wrapper.find('[data-testid="fill-gap-text"]')
            expect(text.text().replace(/\s+/g, ' ')).toBe('Ein C-Schlauch ist lang.')
            expect(text.findAll('[data-testid="fill-gap-input"]')).toHaveLength(1)
        }
    })

    it('puts the choice into the gap and strikes through the words already placed', async () => {
        const wrapper = mount(FillInBlankInput, {
            attachTo: document.body,
            props: {
                config: {text: 'Der ___ schützt den Kopf und die ___ die Hände.', gapCount: 2, wordBank: ['Helm', 'Handschuhe', 'Stiefel']},
                disabled: false,
                fillGaps: {'0': 'Helm'},
            },
        })

        const gaps = wrapper.find('[data-testid="fill-gap-text"]').findAll('[data-testid="fill-gap-select"]')
        expect(gaps.map(gap => gap.text())).toEqual(['Helm', '2'])
        expect(wrapper.findAll('[data-testid="fill-word"]').map(word => word.attributes('data-used'))).toEqual(['true', 'false', 'false'])
        const words = await openGap(gaps[1]!)
        expect(words.map(word => word.classList.contains('line-through'))).toEqual([true, false, false])
        wrapper.unmount()
    })

    it('empties a filled gap from the cross after it', async () => {
        const wrapper = mount(FillInBlankInput, {
            props: {config: {text: 'Der ___ und die ___.', gapCount: 2, wordBank: ['Helm', 'Jacke']}, disabled: false, fillGaps: {'1': 'Jacke'}},
        })

        const clears = wrapper.findAll('[data-testid="fill-gap-clear"]')
        expect(clears).toHaveLength(1)
        await clears[0]!.trigger('click')
        expect(wrapper.emitted('setFillGap')).toEqual([[1, '']])
    })

    it('lists the fields below a text whose gaps do not match', () => {
        const wrapper = mount(FillInBlankInput, {
            props: {config: {text: 'Ohne Lücke.', gapCount: 2}, disabled: false, fillGaps: {}},
        })

        expect(wrapper.find('[data-testid="fill-gap-text"]').text()).toBe('Ohne Lücke.')
        expect(wrapper.findAll('[data-testid="fill-gap-input"]')).toHaveLength(2)
    })

    it('keeps text fields without a word list', () => {
        const wrapper = mount(FillInBlankInput, {
            props: {config: {gapCount: 2, wordBank: []}, disabled: false, fillGaps: {}},
        })

        expect(wrapper.find('[data-testid="fill-gap-select"]').exists()).toBe(false)
        expect(wrapper.findAll('input')).toHaveLength(2)
    })
})

/** Training builds the word list from the full configuration and mixes it there. */
describe('wordListOf', () => {
    it('builds the list from answers and wrong words and puts it in order', () => {
        const reversed = (words: string[]) => [...words].reverse()

        expect(wordListOf({answers: ['Wasser'], distractors: ['Sand', 'Erde']}, reversed))
            .toEqual(['Erde', 'Sand', 'Wasser'])
    })

    it('takes the list of a test as it comes and offers none without wrong words', () => {
        expect(wordListOf({wordBank: ['B', 'A']}, () => [])).toEqual(['B', 'A'])
        expect(wordListOf({wordBank: []})).toEqual([])
        expect(wordListOf({answers: ['A'], distractors: []})).toEqual([])
    })

    it('builds the list once wrong words are given', () => {
        expect(wordListOf({answers: ['Helm'], distractors: ['Stiefel']}, words => words))
            .toEqual(['Helm', 'Stiefel'])
    })

    it('mixes the list for training', () => {
        const list = wordListOf({answers: ['A', 'B'], distractors: ['C', 'D']})

        expect([...list].sort()).toEqual(['A', 'B', 'C', 'D'])
    })
})

/** A word counts as placed once per gap holding it. */
describe('usedWordFlags', () => {
    it('marks each placed word once, a doubled word once per gap', () => {
        expect(usedWordFlags(['A', 'B', 'A'], ['A', '', 'B'])).toEqual([true, true, false])
        expect(usedWordFlags(['A', 'A'], ['A', 'A'])).toEqual([true, true])
    })
})
