/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {beforeEach, describe, expect, it, vi} from 'vitest'
import {flushPromises, mount} from '@vue/test-utils'
import TrainingView from './TrainingView.vue'
import {QuizQuestionSource, QuizQuestionType, TrainingOutcome, type QuizQuestion} from '@/api/generated/schema'

const api = vi.hoisted(() => ({
    listTrainingCatalogs: vi.fn(),
    getTrainingProgress: vi.fn(),
    getTrainingQuestions: vi.fn(),
    answerInTraining: vi.fn(),
    questionImageUrl: vi.fn(() => ''),
    reportQuestion: vi.fn(),
}))

vi.mock('vue-i18n', () => ({useI18n: () => ({t: (key: string) => key})}))
vi.mock('@/api', () => ({quiz: api}))

function question(id: number, type: QuizQuestionType, config: Record<string, unknown>): QuizQuestion {
    return {
        id, catalogId: 2, categoryId: null, quizQuestionType: type, title: `Frage ${id}`, description: '', imageUrl: null,
        points: 1, autoPoints: true, position: id, source: QuizQuestionSource.HUMAN, config, difficulty: null,
    } as unknown as QuizQuestion
}

async function startWith(questions: QuizQuestion[]) {
    api.listTrainingCatalogs.mockResolvedValue([{id: 2, name: 'Grundwissen', description: ''}])
    api.getTrainingProgress.mockResolvedValue([])
    api.getTrainingQuestions.mockResolvedValue(questions)
    const view = mount(TrainingView, {global: {stubs: {ViewContent: {template: '<div><slot/></div>'}}}})
    await flushPromises()
    await view.find('[role="checkbox"]').trigger('click')
    await view.find('[data-onboarding="quiz.start"]').trigger('click')
    await flushPromises()
    return view
}

beforeEach(() => vi.resetAllMocks())

/** Training grades each answer on reveal, lets free answers be judged by the learner, and sums up at the end. */
describe('TrainingView', () => {
    it('asks for the due questions and grades the answer when it is revealed', async () => {
        api.answerInTraining.mockResolvedValue({outcome: TrainingOutcome.WRONG, share: 0, boxBefore: 1, boxAfter: 1, waitDays: 0})
        const view = await startWith([question(7, QuizQuestionType.TRUE_FALSE, {correctAnswer: true})])

        expect(api.getTrainingQuestions).toHaveBeenCalledWith(2, 'DUE', expect.objectContaining({categoryIds: []}))
        await view.get('[data-testid="training-next"]').trigger('click')
        await flushPromises()

        expect(api.answerInTraining).toHaveBeenCalledWith(7, {answer: null, known: null})
        expect(view.get('[data-testid="training-verdict"]').attributes('data-outcome')).toBe('WRONG')
    })

    it('lets the learner judge a free answer and moves on to the summary', async () => {
        api.answerInTraining.mockResolvedValue({outcome: TrainingOutcome.RIGHT, share: 1, boxBefore: 1, boxAfter: 2, waitDays: 3})
        const view = await startWith([question(8, QuizQuestionType.FREE_ANSWER, {answers: ['x'], lines: 1})])

        await view.get('[data-testid="training-next"]').trigger('click')
        await flushPromises()
        expect(api.answerInTraining).not.toHaveBeenCalled()
        await view.get('[data-testid="training-known"]').trigger('click')
        await flushPromises()

        expect(api.answerInTraining).toHaveBeenCalledWith(8, {answer: null, known: true})
        expect(view.find('[data-testid="training-summary"]').exists()).toBe(true)
    })

    it('shows the solution all the same when grading fails', async () => {
        api.answerInTraining.mockRejectedValue(new Error('offline'))
        const view = await startWith([question(7, QuizQuestionType.TRUE_FALSE, {correctAnswer: true})])

        await view.get('[data-testid="training-next"]').trigger('click')
        await flushPromises()

        expect(view.find('[data-testid="training-verdict"]').exists()).toBe(false)
        expect(view.find('[data-testid="training-next"]').exists()).toBe(true)
    })
    it('skips a question without grading it', async () => {
        api.answerInTraining.mockResolvedValue({outcome: TrainingOutcome.RIGHT, share: 1, boxBefore: 1, boxAfter: 2, waitDays: 3})
        const view = await startWith([
            question(7, QuizQuestionType.TRUE_FALSE, {correctAnswer: true}),
            question(9, QuizQuestionType.TRUE_FALSE, {correctAnswer: false}),
        ])

        await view.get('[data-testid="training-next"]').trigger('click')
        await flushPromises()
        await view.get('[data-testid="training-next"]').trigger('click')
        await flushPromises()
        await view.get('[data-testid="training-skip"]').trigger('click')
        await flushPromises()
        expect(view.find('[data-testid="training-summary"]').exists()).toBe(true)
        expect(api.answerInTraining).toHaveBeenCalledTimes(1)
    })

    it('goes back to the revealed question without grading it again', async () => {
        api.answerInTraining.mockResolvedValue({outcome: TrainingOutcome.RIGHT, share: 1, boxBefore: 1, boxAfter: 2, waitDays: 3})
        const view = await startWith([
            question(7, QuizQuestionType.TRUE_FALSE, {correctAnswer: true}),
            question(9, QuizQuestionType.TRUE_FALSE, {correctAnswer: false}),
        ])

        await view.get('[data-testid="training-next"]').trigger('click')
        await flushPromises()
        await view.get('[data-testid="training-next"]').trigger('click')
        await flushPromises()
        await view.get('[data-testid="training-previous"]').trigger('click')
        await flushPromises()

        expect(view.get('[data-testid="training-verdict"]').attributes('data-outcome')).toBe('RIGHT')
        expect(view.find('[data-testid="training-skip"]').exists()).toBe(false)
        expect(api.answerInTraining).toHaveBeenCalledTimes(1)
    })
})
