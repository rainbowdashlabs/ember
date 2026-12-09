/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it, vi} from 'vitest'
import {ref} from 'vue'
import {useRegenerationReview} from './useRegenerationReview'
import {QuizQuestionSource, QuizQuestionType, type QuizQuestion} from '@/api/generated/schema'

const api = vi.hoisted(() => ({
    updateQuestion: vi.fn(),
    generatedConfig: (config: string) => JSON.parse(config) as Record<string, unknown>,
}))

vi.mock('vue-i18n', () => ({useI18n: () => ({t: (key: string) => key})}))
vi.mock('@/api', () => ({quiz: {updateQuestion: api.updateQuestion}, ai: {generatedConfig: api.generatedConfig}}))

function question(id: number): QuizQuestion {
    return {
        id, catalogId: 2, categoryId: 4, quizQuestionType: QuizQuestionType.TRUE_FALSE, title: `Frage ${id}`,
        description: 'Hinweis', imageUrl: id === 1 ? 'uploaded' : null, points: 1, autoPoints: true, position: id,
        source: QuizQuestionSource.HUMAN, config: {correctAnswer: true},
    } as unknown as QuizQuestion
}

function proposal(id: number) {
    return {questionId: id, quizQuestionType: QuizQuestionType.TRUE_FALSE, title: `Neu ${id}`, config: '{"correctAnswer":false}', explanation: null, difficulty: null}
}

/** A batch the AI wrote again is reviewed, and only what is taken is saved, as written by an AI. */
describe('useRegenerationReview', () => {
    it('lists the proposals taken by default and names the failures', () => {
        const review = useRegenerationReview(ref([question(1), question(2)]), () => {})

        review.receive([{questionId: 1, proposal: proposal(1), failure: null}, {questionId: 2, proposal: null, failure: 'offline'}])

        expect(review.items.value.map(item => [item.question.id, item.accepted])).toEqual([[1, true]])
        expect(review.failures.value).toEqual([{questionId: 2, title: 'Frage 2', reason: 'offline'}])
        expect(review.showReview.value).toBe(true)
    })

    it('saves only the accepted proposals with what the question keeps, then ends the review', async () => {
        api.updateQuestion.mockResolvedValue({})
        const saved = vi.fn()
        const review = useRegenerationReview(ref([question(1), question(2)]), saved)
        review.receive([{questionId: 1, proposal: proposal(1), failure: null}, {questionId: 2, proposal: proposal(2), failure: null}])
        review.items.value = review.items.value.map(item => ({...item, accepted: item.question.id === 1}))

        await review.apply()

        expect(api.updateQuestion).toHaveBeenCalledTimes(1)
        expect(api.updateQuestion).toHaveBeenCalledWith(1, {
            title: 'Neu 1', description: 'Hinweis', categoryId: 4, imageUrl: 'uploaded', quizQuestionType: QuizQuestionType.TRUE_FALSE,
            points: 1, autoPoints: true, config: {correctAnswer: false}, rewrittenByAi: true, resolvesReports: null, difficulty: null, explanation: null,
        })
        expect(review.items.value).toEqual([])
        expect(saved).toHaveBeenCalled()
    })

    it('keeps what could not be saved in the review', async () => {
        api.updateQuestion.mockReset()
        api.updateQuestion.mockResolvedValueOnce({}).mockRejectedValueOnce(new Error('refused'))
        const review = useRegenerationReview(ref([question(1), question(2)]), () => {})
        review.receive([{questionId: 1, proposal: proposal(1), failure: null}, {questionId: 2, proposal: proposal(2), failure: null}])

        const applied = await review.apply()

        expect(applied).toBeFalsy()
        expect(review.items.value.map(item => item.question.id)).toEqual([2])
    })

    it('takes a proposal out to edit it and closes the review', () => {
        const review = useRegenerationReview(ref([question(1), question(2)]), () => {})
        review.receive([{questionId: 1, proposal: proposal(1), failure: null}, {questionId: 2, proposal: proposal(2), failure: null}])

        const taken = review.takeOut(review.items.value[0]!)

        expect(taken?.question.id).toBe(1)
        expect(review.items.value.map(item => item.question.id)).toEqual([2])
        expect(review.showReview.value).toBe(false)
    })

    it('adds a later batch, a newer proposal replacing the older one', () => {
        const review = useRegenerationReview(ref([question(1), question(2)]), () => {})
        review.receive([{questionId: 1, proposal: proposal(1), failure: null}])

        review.receive([{questionId: 1, proposal: {...proposal(1), title: 'Neuer'}, failure: null}, {questionId: 2, proposal: proposal(2), failure: null}])

        expect(review.items.value.map(item => [item.question.id, item.proposal.title])).toEqual([[1, 'Neuer'], [2, 'Neu 2']])
    })

    it('drops an old failure once a later batch writes the question', () => {
        const review = useRegenerationReview(ref([question(1)]), () => {})
        review.receive([{questionId: 1, proposal: null, failure: 'offline'}])

        review.receive([{questionId: 1, proposal: proposal(1), failure: null}])

        expect(review.failures.value).toEqual([])
    })

    it('saves onto the question as it is now and lists one deleted meanwhile as failed', async () => {
        api.updateQuestion.mockReset()
        api.updateQuestion.mockResolvedValue({})
        const questions = ref([question(1), question(2)])
        const saved = vi.fn()
        const review = useRegenerationReview(questions, saved, 'gelöscht')
        review.receive([{questionId: 1, proposal: proposal(1), failure: null}, {questionId: 2, proposal: proposal(2), failure: null}])
        questions.value = [{...question(1), categoryId: 9, points: 3}]

        await review.apply()

        expect(api.updateQuestion).toHaveBeenCalledTimes(1)
        expect(api.updateQuestion).toHaveBeenCalledWith(1, expect.objectContaining({categoryId: 9, points: 3}))
        expect(review.failures.value).toEqual([{questionId: 2, title: 'Frage 2', reason: 'gelöscht'}])
        expect(saved).toHaveBeenCalled()
    })

    it('lists a proposal for a question no longer there as failed', () => {
        const review = useRegenerationReview(ref([question(2)]), () => {}, 'gelöscht')

        review.receive([{questionId: 1, proposal: proposal(1), failure: null}])

        expect(review.items.value).toEqual([])
        expect(review.failures.value).toEqual([{questionId: 1, title: '#1', reason: 'gelöscht'}])
    })

    it('closes the reports a proposal answers when it is taken', async () => {
        api.updateQuestion.mockReset()
        api.updateQuestion.mockResolvedValue({})
        const review = useRegenerationReview(ref([question(1)]), () => {})
        review.receive([{questionId: 1, proposal: proposal(1), failure: null}], new Map([[1, [31, 32]]]))

        await review.apply()

        expect(api.updateQuestion).toHaveBeenCalledWith(1, expect.objectContaining({resolvesReports: [31, 32]}))
    })

    it('gives a taken proposal the catalog difficulty it was written for', async () => {
        api.updateQuestion.mockReset()
        api.updateQuestion.mockResolvedValue({})
        const review = useRegenerationReview(ref([question(1)]), () => {}, '', ref(6))
        review.receive([{questionId: 1, proposal: proposal(1), failure: null}])

        await review.apply()

        expect(api.updateQuestion).toHaveBeenCalledWith(1, expect.objectContaining({difficulty: 6}))
    })

    it('gives a taken proposal the level it was written at before the catalog difficulty', async () => {
        api.updateQuestion.mockReset()
        api.updateQuestion.mockResolvedValue({})
        const review = useRegenerationReview(ref([question(1)]), () => {}, '', ref(6))
        review.receive([{questionId: 1, proposal: {...proposal(1), difficulty: 3}, failure: null}])

        await review.apply()

        expect(api.updateQuestion).toHaveBeenCalledWith(1, expect.objectContaining({difficulty: 3}))
    })

    it('saves a new explanation only as corrected and taken, and keeps the old one when it is left out', async () => {
        api.updateQuestion.mockResolvedValue({})
        const review = useRegenerationReview(ref([question(1), question(2)]), () => {})
        review.receive([
            {questionId: 1, proposal: {...proposal(1), explanation: 'Neu eins'}, failure: null},
            {questionId: 2, proposal: {...proposal(2), explanation: 'Neu zwei'}, failure: null},
        ])
        expect(review.items.value.every(item => item.takeExplanation)).toBe(true)
        review.items.value = review.items.value.map(item => item.question.id === 1
            ? {...item, explanation: ' Korrigiert eins '}
            : {...item, takeExplanation: false})

        await review.apply()

        expect(api.updateQuestion).toHaveBeenCalledWith(1, expect.objectContaining({explanation: 'Korrigiert eins'}))
        expect(api.updateQuestion).toHaveBeenCalledWith(2, expect.objectContaining({explanation: null}))
    })
})
