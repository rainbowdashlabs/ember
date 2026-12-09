/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {beforeEach, describe, expect, it, vi} from 'vitest'
import {AiVendor, QuizQuestionType, type QuizQuestion} from '@/api/generated/schema'
import {proposeWrongAnswers, saveWrongAnswers, takesWrongAnswers} from './wrongAnswerFill'

const api = vi.hoisted(() => ({
    ai: {generate: vi.fn(), connectDistractors: vi.fn()},
    quiz: {updateQuestion: vi.fn()},
}))
vi.mock('@/api', () => api)

const credentials = {provider: AiVendor.CLAUDE, model: '', available: true}
const request = {mode: 'fillWrongTo' as const, count: 3, catalogId: 5}

function question(type: QuizQuestionType, config: Record<string, unknown>): QuizQuestion {
    return {id: 7, title: 'Frage', description: '', categoryId: null, imageUrl: null, quizQuestionType: type, points: 2, autoPoints: true, config} as unknown as QuizQuestion
}

const matching = question(QuizQuestionType.CONNECT, {
    pairs: [{left: 'Helm', right: 'Kopfschutz'}, {left: 'Leiter', right: ''}],
    distractors: ['Fußschutz'],
    distractorSide: 'RIGHT',
})

describe('wrongAnswerFill', () => {
    beforeEach(() => {
        api.ai.generate.mockReset()
        api.ai.connectDistractors.mockReset()
        api.quiz.updateQuestion.mockReset()
    })

    it('takes multiple-choice questions with a right option and matching questions with a whole pair', () => {
        expect(takesWrongAnswers(question(QuizQuestionType.MULTIPLE_CHOICE, {options: [{text: 'A', correct: true}]}))).toBe(true)
        expect(takesWrongAnswers(question(QuizQuestionType.MULTIPLE_CHOICE, {options: [{text: 'A', correct: false}]}))).toBe(false)
        expect(takesWrongAnswers(matching)).toBe(true)
        expect(takesWrongAnswers(question(QuizQuestionType.TRUE_FALSE, {}))).toBe(false)
    })

    it('fills the distractors of a matching question up and saves them as edited by an AI', async () => {
        api.ai.connectDistractors.mockResolvedValue(['Handschutz', 'Atemschutz'])

        const review = await proposeWrongAnswers(matching, request, credentials)

        expect(api.ai.connectDistractors).toHaveBeenCalledWith(expect.objectContaining({
            pairs: [{left: 'Helm', right: 'Kopfschutz'}], distractors: ['Fußschutz'], distractorSide: 'RIGHT', count: 2,
        }))
        expect(review?.right).toEqual(['Helm → Kopfschutz'])
        await saveWrongAnswers(review!)
        expect(api.quiz.updateQuestion).toHaveBeenCalledWith(7, expect.objectContaining({
            config: expect.objectContaining({distractors: ['Fußschutz', 'Handschutz', 'Atemschutz']}),
            editedByAi: true,
        }))
    })

    it('asks nothing for a question that already has enough wrong answers', async () => {
        const full = question(QuizQuestionType.MULTIPLE_CHOICE, {options: [
            {text: 'A', correct: true}, {text: 'B', correct: false}, {text: 'C', correct: false}, {text: 'D', correct: false},
        ]})

        expect(await proposeWrongAnswers(full, request, credentials)).toBeNull()
        expect(api.ai.generate).not.toHaveBeenCalled()
    })
})
