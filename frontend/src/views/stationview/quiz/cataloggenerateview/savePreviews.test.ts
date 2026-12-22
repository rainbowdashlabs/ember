/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {beforeEach, describe, expect, it, vi} from 'vitest'
import {QuizQuestionType, type QuizQuestion} from '@/api/generated/schema'
import type {GenPreview} from './GenerationReviewPanel.vue'
import {markSaved, saveAcceptedPreviews} from './savePreviews'

const quiz = vi.hoisted(() => ({createQuestion: vi.fn()}))
vi.mock('@/api', () => ({quiz, ai: {generatedConfig: (config: string) => JSON.parse(config) as Record<string, unknown>}}))

function preview(title: string, overrides: Partial<GenPreview> = {}): GenPreview {
    return {
        title, config: '{"correctAnswer":true}', quizQuestionType: QuizQuestionType.TRUE_FALSE, categoryId: null,
        shape: null, difficulty: null, accepted: true, ...overrides,
    }
}

/** Saving takes each saved question out of the selection, and questions the catalog holds are marked as saved. */
describe('savePreviews', () => {
    beforeEach(() => quiz.createQuestion.mockReset())

    it('saves the accepted questions with their sources and the fallback level', async () => {
        quiz.createQuestion.mockResolvedValue({})
        const source = {fileId: 1, partnerStationUid: null, partnerFileId: null, title: 'T', version: null, stationName: null, excerpt: 'E'}
        const previews = [preview('A', {sources: [source]}), preview('B', {accepted: false}), preview('C', {difficulty: 7})]

        await saveAcceptedPreviews(5, previews, 4)

        expect(quiz.createQuestion).toHaveBeenCalledTimes(2)
        expect(quiz.createQuestion.mock.calls[0]).toEqual([5, expect.objectContaining({title: 'A', difficulty: 4, sources: [source]})])
        expect(quiz.createQuestion.mock.calls[1]).toEqual([5, expect.objectContaining({title: 'C', difficulty: 7, sources: []})])
        expect(previews.map(each => [each.accepted, each.saved ?? false])).toEqual([[false, true], [false, false], [false, true]])
    })

    it('keeps the questions saved before a failure out of a second save', async () => {
        quiz.createQuestion.mockResolvedValueOnce({}).mockRejectedValueOnce(new Error('offline'))
        const previews = [preview('A'), preview('B')]

        await expect(saveAcceptedPreviews(5, previews, null)).rejects.toThrow('offline')

        expect(previews.map(each => each.accepted)).toEqual([false, true])
    })

    it('marks proposals the catalog holds, gap texts by their sentence', () => {
        const held = [
            {title: 'a', quizQuestionType: QuizQuestionType.TRUE_FALSE, config: {}},
            {title: 'Ergänze den Lückentext.', quizQuestionType: QuizQuestionType.FILL_IN_THE_BLANK, config: {text: 'Der [Helm] schützt.'}},
        ] as unknown as QuizQuestion[]
        const gap = {quizQuestionType: QuizQuestionType.FILL_IN_THE_BLANK, config: '{"text":"Der [Helm] schützt."}'}
        const otherGap = {quizQuestionType: QuizQuestionType.FILL_IN_THE_BLANK, config: '{"text":"Ein [Schlauch] rollt."}'}
        const previews = [preview(' A '), preview('B'), preview('Ergänze den Lückentext.', gap), preview('Ergänze den Lückentext.', otherGap)]

        markSaved(previews, held)

        expect(previews.map(each => each.saved ?? false)).toEqual([true, false, true, false])
        expect(previews.map(each => each.accepted)).toEqual([false, true, false, true])
    })
})
