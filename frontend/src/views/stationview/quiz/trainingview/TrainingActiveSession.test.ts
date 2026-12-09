/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it, vi} from 'vitest'
import {mount} from '@vue/test-utils'
import TrainingActiveSession from './TrainingActiveSession.vue'
import {QuizQuestionSource, QuizQuestionType, TrainingOutcome, type QuizQuestion} from '@/api/generated/schema'

vi.mock('vue-i18n', () => ({useI18n: () => ({t: (key: string) => key})}))
vi.mock('@/api', () => ({quiz: {questionImageUrl: () => '', reportQuestion: vi.fn()}}))

const question = {
    id: 7, catalogId: 2, categoryId: null, quizQuestionType: QuizQuestionType.FREE_ANSWER, title: 'Wofür steht PSA?',
    description: '', imageUrl: null, points: 1, autoPoints: true, position: 0, source: QuizQuestionSource.HUMAN,
    config: {answers: ['Persönliche Schutzausrüstung'], lines: 1}, difficulty: null,
} as unknown as QuizQuestion

function session(props: Record<string, unknown>) {
    return mount(TrainingActiveSession, {
        props: ({
            userAnswer: '', userTfAnswer: null, userImageLabel: {placements: {}}, userImageMatch: {matches: {}},
            currentQuestion: question, currentIndex: 0, questionsTotal: 2, progress: '1 / 2', progressPercent: 50,
            userMcSelections: new Set<number>(), userOrderItems: [], userConnectPairs: {}, userFillGaps: {},
            mcDisplayOrder: [], connectRightOrder: [], connectLeftOrder: [],
            score: {points: 0, streak: 0, bestStreak: 0, lastGain: 0},
            ...props,
        } as unknown as InstanceType<typeof TrainingActiveSession>['$props']),
    })
}

/** After the reveal a self-graded question asks whether it was known; a graded one shows how it went. */
describe('TrainingActiveSession', () => {
    it('asks a self-graded question whether it was known', async () => {
        const view = session({showAnswer: true, grading: {selfGraded: true, verdict: null, failure: null, judging: false}})

        expect(view.find('[data-testid="training-next"]').exists()).toBe(false)
        await view.get('[data-testid="training-known"]').trigger('click')

        expect(view.emitted('judge')).toEqual([[true]])
    })

    it('shows how a graded answer went and the box it moved to', () => {
        const view = session({
            showAnswer: true,
            grading: {selfGraded: false, failure: null, judging: false, verdict: {outcome: TrainingOutcome.WRONG, share: 0, boxBefore: 3, boxAfter: 1, waitDays: 0}},
        })

        expect(view.get('[data-testid="training-verdict"]').attributes('data-outcome')).toBe('WRONG')
        expect(view.find('[data-testid="training-next"]').exists()).toBe(true)
    })

    it('shows the explanation only once the answer is revealed', () => {
        const explained = {...question, explanation: 'PSA schützt die Einsatzkraft.'} as QuizQuestion
        const grading = {selfGraded: false, verdict: null, failure: null, judging: false}

        expect(session({currentQuestion: explained, showAnswer: false, grading}).find('[data-testid="question-explanation-shown"]').exists()).toBe(false)
        expect(session({currentQuestion: explained, showAnswer: true, grading}).text()).toContain('PSA schützt die Einsatzkraft.')
    })
})
