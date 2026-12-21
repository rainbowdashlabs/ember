/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it, vi} from 'vitest'
import {flushPromises, mount} from '@vue/test-utils'
import {QuizQuestionType, type TestQuestionStatistics, type TestStatistics} from '@/api/generated/schema'
import TestEvaluation from './TestEvaluation.vue'

const api = vi.hoisted(() => ({getTestStatistics: vi.fn()}))

vi.mock('vue-i18n', () => ({useI18n: () => ({t: (key: string) => key})}))
vi.mock('@/api', () => ({quiz: api}))

function question(id: number, categoryId: number | null, share: number | null, graded: number): TestQuestionStatistics {
    return {
        question: {id, categoryId, title: `Frage ${id}`, quizQuestionType: QuizQuestionType.FREE_ANSWER, config: {}},
        statistics: {
            questionId: id, since: null, answers: graded, gradedAnswers: graded, shareRight: share,
            choices: [], wrongEntries: [], training: {right: 0, partly: 0, wrong: 0},
        },
        outcomes: {right: Math.min(1, graded), partly: 0, wrong: Math.max(0, graded - 1)},
    } as unknown as TestQuestionStatistics
}

const statistics: TestStatistics = {
    handedIn: 6, graded: 5, averageShare: 0.62, leftOut: 2,
    categories: [
        {categoryId: 10, name: 'Brandlehre', questions: 1, gradedAnswers: 6, shareRight: 0.2, outcomes: {right: 1, partly: 0, wrong: 5}},
        {categoryId: null, name: null, questions: 1, gradedAnswers: 2, shareRight: 0.9, outcomes: {right: 1, partly: 0, wrong: 1}},
    ],
    questions: [question(1, 10, 0.2, 6), question(2, null, 0.9, 2)],
}

async function view(loaded: TestStatistics) {
    api.getTestStatistics.mockResolvedValue(loaded)
    const wrapper = mount(TestEvaluation, {props: {testId: 4}})
    await flushPromises()
    return wrapper
}

/** The evaluation shows the figures, the categories worst first and the questions, narrowed by a picked category. */
describe('TestEvaluation', () => {
    it('lists categories and questions in the order they come and marks a question with few answers', async () => {
        const wrapper = await view(statistics)

        expect(api.getTestStatistics).toHaveBeenCalledWith(4)
        expect(wrapper.text()).toContain('62 %')
        expect(wrapper.find('[data-testid="evaluation-left-out"]').exists()).toBe(true)
        const categories = wrapper.findAll('[data-testid="evaluation-category"]')
        expect(categories.map(row => row.text())).toEqual([
            expect.stringContaining('Brandlehre'),
            expect.stringContaining('quiz.evaluation.noCategory'),
        ])
        const questions = wrapper.findAll('[data-testid="evaluation-question"]')
        expect(questions.map(row => row.text())).toEqual([expect.stringContaining('Frage 1'), expect.stringContaining('Frage 2')])
        expect(questions[0]!.find('[data-testid="evaluation-few-answers"]').exists()).toBe(false)
        expect(questions[1]!.find('[data-testid="evaluation-few-answers"]').exists()).toBe(true)
    })

    it('narrows the questions to a picked category and shows all again when it is picked once more', async () => {
        const wrapper = await view(statistics)
        const uncategorised = wrapper.findAll('[data-testid="evaluation-category"]')[1]!.find('button')

        await uncategorised.trigger('click')
        expect(wrapper.findAll('[data-testid="evaluation-question"]').map(row => row.text()))
            .toEqual([expect.stringContaining('Frage 2')])

        await uncategorised.trigger('click')
        expect(wrapper.findAll('[data-testid="evaluation-question"]')).toHaveLength(2)
    })

    it('narrows the questions to a numbered category', async () => {
        const wrapper = await view(statistics)

        await wrapper.findAll('[data-testid="evaluation-category"]')[0]!.find('button').trigger('click')

        expect(wrapper.findAll('[data-testid="evaluation-question"]').map(row => row.text()))
            .toEqual([expect.stringContaining('Frage 1')])
    })

    it('shows an empty hint while no answer is handed in', async () => {
        const wrapper = await view({handedIn: 0, graded: 0, averageShare: null, leftOut: 0, categories: [], questions: []})

        expect(wrapper.find('[data-testid="evaluation-empty"]').exists()).toBe(true)
        expect(wrapper.find('[data-testid="evaluation-category"]').exists()).toBe(false)
        expect(wrapper.text()).toContain('–')
    })

    it('shows why nothing is listed when every answer was left out', async () => {
        const wrapper = await view({handedIn: 3, graded: 3, averageShare: 0.5, leftOut: 3, categories: [], questions: []})

        expect(wrapper.find('[data-testid="evaluation-left-out"]').exists()).toBe(true)
        expect(wrapper.find('[data-testid="evaluation-empty"]').exists()).toBe(false)
    })

    it('lists the questions but ranks no category while nothing is graded', async () => {
        const ungraded = {
            ...statistics,
            graded: 0,
            averageShare: null,
            questions: [question(1, 10, null, 0), question(2, null, null, 0)],
        }
        const wrapper = await view(ungraded)

        expect(wrapper.find('[data-testid="evaluation-grading-pending"]').exists()).toBe(true)
        expect(wrapper.find('[data-testid="evaluation-category"]').exists()).toBe(false)
        expect(wrapper.findAll('[data-testid="evaluation-question"]')).toHaveLength(2)
    })

    it('ranks no category when all questions share one', async () => {
        const wrapper = await view({...statistics, categories: statistics.categories.slice(0, 1)})

        expect(wrapper.find('[data-testid="evaluation-category"]').exists()).toBe(false)
    })
})
