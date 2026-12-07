/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {ref} from 'vue'
import {describe, expect, it} from 'vitest'
import {QuizQuestionType, type QuestionOrder, type QuizQuestionRead, type QuizQuestionView, type QuizTestAttemptQuestion} from '@/api/generated/schema'
import {useQuizQuestionOptions} from './useQuizQuestionOptions'
import {defaultAnswerFor} from './quizAnswerDefaults'

function question(quizQuestionType: QuizQuestionType, config: Record<string, unknown>): QuizQuestionRead {
    const view: QuizQuestionView = {
        id: 7, catalogId: 1, categoryId: null, description: '', imageUrl: null, points: 1, position: 0,
        quizQuestionType, title: 'Frage', config: config as QuizQuestionView['config'],
    }
    return view
}

const ATTEMPT_QUESTION: QuizTestAttemptQuestion = {id: 1, attemptId: 1, position: 0, questionId: 7, sectionId: null}

function optionsFor(detail: QuizQuestionRead, orders: QuestionOrder[]) {
    return useQuizQuestionOptions(ref(ATTEMPT_QUESTION), ref(detail), ref(orders))
}

function order(overrides: Partial<QuestionOrder>): QuestionOrder {
    return {questionId: 7, indices: [], terms: [], items: [], words: [], left: [], ...overrides}
}

/** The test screen shows every question in the order the server gave the attempt, not one of its own. */
describe('useQuizQuestionOptions', () => {
    it('shows the choices in the attempt order', () => {
        const detail = question(QuizQuestionType.MULTIPLE_CHOICE, {options: [{text: 'A'}, {text: 'B'}, {text: 'C'}]})

        expect(optionsFor(detail, [order({indices: [2, 0, 1]})]).mcDisplayOrder.value).toEqual([2, 0, 1])
    })

    it('shows the right side of a pairing in the attempt order and keeps the left side', () => {
        const detail = question(QuizQuestionType.CONNECT, {leftItems: ['L1', 'L2'], rightItems: ['R1', 'R2']})
        const options = optionsFor(detail, [order({indices: [1, 0]})])

        expect(options.connectLeftItems.value).toEqual(['L1', 'L2'])
        expect(options.connectRightItems.value).toEqual(['R2', 'R1'])
    })

    it('shows the terms and pictures of picture questions in the attempt order', () => {
        const match = question(QuizQuestionType.IMAGE_MATCH, {
            items: [{id: 'i1'}, {id: 'i2'}], terms: [{id: 't1', text: 'A'}, {id: 't2', text: 'B'}],
        })
        const config = optionsFor(match, [order({items: ['i2', 'i1'], terms: ['t2', 't1']})]).currentConfig.value

        expect((config.items as {id: string}[]).map(item => item.id)).toEqual(['i2', 'i1'])
        expect((config.terms as {id: string}[]).map(term => term.id)).toEqual(['t2', 't1'])

        const label = question(QuizQuestionType.IMAGE_LABEL, {mode: 'MARKERS', places: [], terms: [{id: 't1'}, {id: 't2'}]})
        const labelConfig = optionsFor(label, [order({terms: ['t2', 't1']})]).currentConfig.value
        expect((labelConfig.terms as {id: string}[]).map(term => term.id)).toEqual(['t2', 't1'])
    })

    it('offers the words of a gap question in the attempt order', () => {
        const detail = question(QuizQuestionType.FILL_IN_THE_BLANK, {useDropdown: true, wordBank: ['B', 'A', 'C'], gapCount: 1})

        expect(optionsFor(detail, [order({words: ['C', 'B', 'A']})]).currentConfig.value.wordBank).toEqual(['C', 'B', 'A'])
        expect(optionsFor(detail, []).currentConfig.value.wordBank).toEqual(['B', 'A', 'C'])
    })

    it('falls back to the configured order where the attempt gives none that fits', () => {
        const detail = question(QuizQuestionType.MULTIPLE_CHOICE, {options: [{text: 'A'}, {text: 'B'}]})

        expect(optionsFor(detail, []).mcDisplayOrder.value).toEqual([0, 1])
        expect(optionsFor(detail, [order({indices: [3, 1]})]).mcDisplayOrder.value).toEqual([0, 1])
    })
})

/** Steps to order start in the order the attempt gives. */
describe('defaultAnswerFor', () => {
    it('starts an ordering question in the attempt order, or the configured one without it', () => {
        const detail = question(QuizQuestionType.ORDERING, {items: ['Eins', 'Zwei', 'Drei']})

        expect(JSON.parse(defaultAnswerFor(detail, order({indices: [1, 2, 0]})))).toEqual({order: [1, 2, 0]})
        expect(JSON.parse(defaultAnswerFor(detail))).toEqual({order: [0, 1, 2]})
    })
})
