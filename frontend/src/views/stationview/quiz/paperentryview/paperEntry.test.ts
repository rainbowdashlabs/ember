/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it} from 'vitest'
import type {SheetGaps} from '@/api/generated/schema'
import {gapCountOf, isUnanswered, paperRequest, toggledTick, withEntry, writtenItems} from './paperEntry'

function gaps(overrides: Partial<SheetGaps>): SheetGaps {
    return {kind: 'gaps', words: [], parts: [], answers: [], gapCount: 0, ...overrides}
}

/** What was entered becomes the request the server reads, without the questions left empty. */
describe('paperEntry', () => {
    it('leaves out every question nothing was written for', () => {
        const request = paperRequest({
            1: {ticked: [2]},
            2: {},
            3: {order: {}, text: '  '},
            4: {markers: {t1: 1}},
        }, null)

        expect(request).toEqual({answers: {1: {ticked: [2]}, 4: {markers: {t1: 1}}}})
    })

    it('names the writer of a blank sheet', () => {
        expect(paperRequest({1: {value: false}}, 9)).toEqual({memberId: 9, answers: {1: {value: false}}})
    })

    it('counts false as an answer', () => {
        expect(isUnanswered({value: false})).toBe(false)
        expect(isUnanswered({value: null, ticked: []})).toBe(true)
    })

    it('sets an entry and takes it out again', () => {
        const set = withEntry({a: 1}, 'b', 2)
        expect(set).toEqual({a: 1, b: 2})
        expect(withEntry(set, 'a', null)).toEqual({b: 2})
    })

    it('keeps ticks in printed order', () => {
        expect(toggledTick([3], 1)).toEqual([1, 3])
        expect(toggledTick([1, 3], 3)).toEqual([1])
    })

    it('counts the gaps of a text, the bare lines, or the answers of a word bank without text', () => {
        const gap = {gap: true, text: null, number: null, width: 1.5}
        const word = {gap: false, text: 'Wasser', number: null, width: 0}
        expect(gapCountOf(gaps({parts: [word, gap, word, gap]}))).toBe(2)
        expect(gapCountOf(gaps({gapCount: 3}))).toBe(3)
        expect(gapCountOf(gaps({words: ['B', 'A'], answers: ['A']}))).toBe(1)
    })

    it('drops empty lines at the end of an enumeration only', () => {
        expect(writtenItems(['A', '', 'C', '', ' '])).toEqual(['A', '', 'C'])
    })
})
