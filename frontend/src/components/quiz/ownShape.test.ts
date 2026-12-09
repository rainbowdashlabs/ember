/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it} from 'vitest'
import {QuizQuestionType, type QuizQuestion} from '@/api/generated/schema'
import {ownShapeOf} from './ownShape'
import {shapeFits} from './generationShape'

function question(quizQuestionType: QuizQuestionType, config: Record<string, unknown>): QuizQuestion {
    return {quizQuestionType, config} as unknown as QuizQuestion
}

describe('ownShapeOf', () => {
    it('keeps the size of a multiple-choice question inside the limits', () => {
        const shape = ownShapeOf(question(QuizQuestionType.MULTIPLE_CHOICE, {options: [
            {text: 'A', correct: true}, {text: 'B', correct: false},
        ]}))

        expect(shape.right).toEqual({min: 1, max: 1})
        expect(shape.wrong).toEqual({min: 2, max: 2})
        expect(shapeFits(QuizQuestionType.MULTIPLE_CHOICE, shape)).toBe(true)
    })

    it('reads the expected and accepted answers of an enumeration and the word list of a gap text', () => {
        expect(ownShapeOf(question(QuizQuestionType.ENUMERATION, {answers: ['a', 'b', 'c', 'd'], requiredCount: 3, orderedRequired: true})))
            .toEqual({expected: {min: 3, max: 3}, accepted: {min: 4, max: 4}, ordered: true})
        const typed = ownShapeOf(question(QuizQuestionType.FILL_IN_THE_BLANK, {text: 'Der [Helm].', distractors: []}))
        expect(typed.wrongWords).toBe(false)
        expect(typed.sentences).toEqual({min: 1, max: 5})
        expect(ownShapeOf(question(QuizQuestionType.FILL_IN_THE_BLANK, {text: '[a] [b] [c] [d]'})).gaps).toEqual({min: 1, max: 4})
    })
})
