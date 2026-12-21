/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it, vi} from 'vitest'
import {flushPromises, mount} from '@vue/test-utils'
import {QuizQuestionType, type QuizResultDetail} from '@/api/generated/schema'
import ResultDetailView from './ResultDetailView.vue'

const api = vi.hoisted(() => ({getResult: vi.fn()}))

vi.mock('vue-i18n', () => ({useI18n: () => ({t: (key: string) => key})}))
vi.mock('vue-router', () => ({useRoute: () => ({params: {attemptId: '9'}}), useRouter: () => ({push: vi.fn()})}))
vi.mock('@/api', () => ({quiz: api}))

const question = (id: number) => ({
    id, catalogId: 2, categoryId: null, quizQuestionType: QuizQuestionType.TRUE_FALSE, title: `Frage ${id}`, description: '',
    imageUrl: null, points: 1, autoPoints: true, config: {correctAnswer: true}, position: id, explanation: '',
})

const result = {
    attempt: {
        id: 9, testId: 6, memberId: 40, status: 'GRADED', startedAt: '2026-12-01T10:00:00Z', submittedAt: '2026-12-01T10:30:00Z',
        gradedAt: null, gradedBy: null, totalPoints: 1, maxPoints: 2, onPaper: false, backgroundCount: 0, linkBound: false,
    },
    testTitle: 'Grundlehrgang',
    result: {
        theory: 1, theoryMax: 2, theoryGraded: true, practical: null, practicalMax: null, total: null, max: null,
        practicalOpen: false, passed: null, offeredEntry: null,
    },
    places: [
        {id: 1, attemptId: 9, questionId: 1, sectionId: null, position: 0},
        {id: 2, attemptId: 9, questionId: 2, sectionId: null, position: 1},
    ],
    answers: [
        {id: 11, attemptId: 9, questionId: 1, sectionId: null, answer: '{"value":true}', points: 1, graded: true, position: 0},
        {id: 12, attemptId: 9, questionId: 2, sectionId: null, answer: '{"value":false}', points: 0, graded: true, position: 1},
    ],
    questions: [question(1), question(2)],
    orders: [],
    changedQuestionIds: [2],
} as unknown as QuizResultDetail

/** A result shows its points, every question with its answer and solution, and marks the ones changed since. */
describe('ResultDetailView', () => {
    it('shows the result head and each question, marking a question changed after the hand-in', async () => {
        api.getResult.mockResolvedValue(result)
        const view = mount(ResultDetailView, {global: {stubs: {ViewContent: {template: '<div><slot/></div>'}}}})
        await flushPromises()

        expect(api.getResult).toHaveBeenCalledWith(9)
        expect(view.find('[data-testid="quiz-result-header"]').text()).toContain('50 %')
        expect(view.text()).toContain('Frage 1')
        expect(view.text()).toContain('Frage 2')
        expect(view.findAll('[data-testid="question-changed-after-hand-in"]')).toHaveLength(1)
        expect(view.find('[data-testid="quiz-result-changed"]').exists()).toBe(true)
    })
})
