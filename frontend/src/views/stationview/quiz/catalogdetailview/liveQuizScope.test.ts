/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it} from 'vitest'
import {QuizQuestionType, type QuizQuestion} from '@/api/generated/schema'
import {liveQuizQuestions} from './liveQuizScope'

function question(id: number, quizQuestionType: QuizQuestionType, categoryId: number | null = null): QuizQuestion {
    return {id, quizQuestionType, categoryId} as QuizQuestion
}

const QUESTIONS = [
    question(1, QuizQuestionType.TRUE_FALSE),
    question(2, QuizQuestionType.FREE_ANSWER),
    question(3, QuizQuestionType.MULTIPLE_CHOICE, 9),
    question(4, QuizQuestionType.IMAGE_TEXT, 9),
]

/** A live quiz asks the gradable questions of its scope and counts the others it leaves out. */
describe('liveQuizQuestions', () => {
    it('asks every gradable question of the catalog', () => {
        const chosen = liveQuizQuestions(QUESTIONS, [], 'all', null)

        expect(chosen.asked.map(entry => entry.id)).toEqual([1, 3])
        expect(chosen.leftOut).toBe(2)
    })

    it('narrows to one category', () => {
        const chosen = liveQuizQuestions(QUESTIONS, [], 'category', 9)

        expect(chosen.asked.map(entry => entry.id)).toEqual([3])
        expect(chosen.leftOut).toBe(1)
    })

    it('takes only the selected questions', () => {
        const chosen = liveQuizQuestions(QUESTIONS, [QUESTIONS[1]!, QUESTIONS[0]!], 'selection', null)

        expect(chosen.asked.map(entry => entry.id)).toEqual([1])
        expect(chosen.leftOut).toBe(1)
    })
})
