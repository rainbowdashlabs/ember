/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it, vi} from 'vitest'
import {defineComponent, computed, h} from 'vue'
import {mount} from '@vue/test-utils'
import QuestionStatisticsPanel from './QuestionStatisticsPanel.vue'
import {provideQuestionStatistics} from '@/components/quiz/questionStatistics'
import {QuizQuestionType, type QuestionStatistics, type QuizQuestion} from '@/api/generated/schema'

vi.mock('vue-i18n', () => ({useI18n: () => ({t: (key: string) => key})}))

const choice = {
    id: 7, quizQuestionType: QuizQuestionType.MULTIPLE_CHOICE,
    config: {options: [{text: 'Wasser', correct: true}, {text: 'Öl', correct: false}, {text: 'Sand', correct: false}], pointsPerCorrect: 1},
} as unknown as QuizQuestion

function panel(statistics: QuestionStatistics) {
    const host = defineComponent({
        setup() {
            provideQuestionStatistics(computed(() => new Map([[statistics.questionId, statistics]])))
            return () => h(QuestionStatisticsPanel, {question: choice})
        },
    })
    return mount(host)
}

/** The panel shows the share, the chosen options with the unpicked wrong ones marked, and the training counts. */
describe('QuestionStatisticsPanel', () => {
    it('marks a question nearly everybody gets right and a wrong option nobody picks', () => {
        const view = panel({
            questionId: 7, since: '2026-12-01T10:00:00Z', answers: 6, gradedAnswers: 6, shareRight: 0.95,
            choices: [{choice: '0', count: 6}, {choice: '1', count: 1}], wrongEntries: [],
            training: {right: 3, partly: 0, wrong: 1},
        })

        expect(view.find('[data-testid="question-share"]').text()).toContain('95 %')
        expect(view.find('[data-testid="question-statistics-easy"]').exists()).toBe(true)
        expect(view.find('[data-testid="question-statistics-unpicked"]').exists()).toBe(true)
        expect(view.find('.text-error').text()).toContain('Sand')
        expect(view.find('[data-testid="question-statistics-training"]').exists()).toBe(true)
    })

    it('leaves out the date where the answers count without one, as in a test evaluation', () => {
        const view = panel({
            questionId: 7, since: null, answers: 6, gradedAnswers: 6, shareRight: 0.5,
            choices: [{choice: '0', count: 6}], wrongEntries: [], training: {right: 0, partly: 0, wrong: 0},
        })

        expect(view.find('[data-testid="question-statistics"]').exists()).toBe(true)
        expect(view.text()).not.toContain('quiz.statistics.since')
    })

    it('shows no share before five graded answers and nothing without any answer', () => {
        const few = panel({
            questionId: 7, since: '2026-12-01T10:00:00Z', answers: 2, gradedAnswers: 2, shareRight: 1,
            choices: [{choice: '0', count: 2}], wrongEntries: [], training: {right: 0, partly: 0, wrong: 0},
        })
        expect(few.find('[data-testid="question-share"]').exists()).toBe(false)
        expect(few.find('[data-testid="question-statistics-unpicked"]').exists()).toBe(false)

        const none = panel({
            questionId: 7, since: '2026-12-01T10:00:00Z', answers: 0, gradedAnswers: 0, shareRight: null,
            choices: [], wrongEntries: [], training: {right: 0, partly: 0, wrong: 0},
        })
        expect(none.find('[data-testid="question-statistics"]').exists()).toBe(false)
    })
})
