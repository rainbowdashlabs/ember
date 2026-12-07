/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it} from 'vitest'
import {QuizQuestionType} from '@/api/generated/schema'
import {byIds, inAttemptOrder, indexOrder, orderOf} from './attemptOrder'

const ORDER = {questionId: 7, indices: [2, 0, 1], terms: ['t2', 't1'], items: ['i2', 'i1'], words: ['Rohr', 'Wasser', 'Schaum'], left: []}

/** The browser follows the order the server gives an attempt, and falls back to the configured order. */
describe('attemptOrder', () => {
    it('finds the order of a question', () => {
        expect(orderOf([ORDER], 7)).toBe(ORDER)
        expect(orderOf([ORDER], 8)).toBeNull()
        expect(orderOf(undefined, 7)).toBeNull()
    })

    it('takes indices that fit and falls back otherwise', () => {
        expect(indexOrder([2, 0, 1], 3)).toEqual([2, 0, 1])
        expect(indexOrder([2, 0], 3)).toEqual([0, 1, 2])
        expect(indexOrder([0, 0, 1], 3)).toEqual([0, 1, 2])
        expect(indexOrder([0, 1, 5], 3)).toEqual([0, 1, 2])
        expect(indexOrder(null, 2)).toEqual([0, 1])
    })

    it('orders by ids that name every entry and falls back otherwise', () => {
        const list = [{id: 'a'}, {id: 'b'}]
        expect(byIds(list, ['b', 'a'], entry => entry.id)).toEqual([{id: 'b'}, {id: 'a'}])
        expect(byIds(list, ['b', 'x'], entry => entry.id)).toEqual(list)
        expect(byIds(list, ['b'], entry => entry.id)).toEqual(list)
    })

    it('puts the terms and pictures of a picture question in the attempt order', () => {
        const config = {terms: [{id: 't1'}, {id: 't2'}], items: [{id: 'i1'}, {id: 'i2'}]}

        expect(inAttemptOrder(QuizQuestionType.IMAGE_MATCH, config, ORDER))
            .toEqual({terms: [{id: 't2'}, {id: 't1'}], items: [{id: 'i2'}, {id: 'i1'}]})
        expect(inAttemptOrder(QuizQuestionType.IMAGE_LABEL, config, ORDER))
            .toEqual({terms: [{id: 't2'}, {id: 't1'}], items: [{id: 'i1'}, {id: 'i2'}]})
        expect(inAttemptOrder(QuizQuestionType.MULTIPLE_CHOICE, config, ORDER)).toBe(config)
        expect(inAttemptOrder(QuizQuestionType.IMAGE_MATCH, config, null)).toBe(config)
    })
    it('puts the word list of a gap question in the attempt order when it names the same words', () => {
        const config = {useDropdown: true, wordBank: ['Wasser', 'Schaum', 'Rohr']}

        expect(inAttemptOrder(QuizQuestionType.FILL_IN_THE_BLANK, config, ORDER).wordBank).toEqual(['Rohr', 'Wasser', 'Schaum'])
        expect(inAttemptOrder(QuizQuestionType.FILL_IN_THE_BLANK, {wordBank: ['Wasser', 'Sand', 'Rohr']}, ORDER).wordBank)
            .toEqual(['Wasser', 'Sand', 'Rohr'])
    })
})
