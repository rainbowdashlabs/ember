/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it, vi} from 'vitest'
import {mount} from '@vue/test-utils'
import AiProposal from './AiProposal.vue'
import {QuizQuestionType, type QuizQuestion, type QuizTestAnswer} from '@/api/generated/schema'

const session = vi.hoisted(() => ({canEdit: true}))

vi.mock('vue-i18n', () => ({useI18n: () => ({t: (key: string) => key})}))
vi.mock('@/composables/useSession', () => ({useSession: () => ({hasPermission: () => session.canEdit})}))
vi.mock('@/api', () => ({quiz: {addSampleAnswer: vi.fn()}}))

const question = {id: 7, quizQuestionType: QuizQuestionType.FREE_ANSWER, points: 2} as unknown as QuizQuestion

function answer(beyond: boolean): QuizTestAnswer {
    return {
        id: 1, attemptId: 1, questionId: 7, sectionId: null, position: 0, answer: '{"text":"Schutzkleidung"}',
        points: null, graded: false, aiPoints: 1.5, aiReason: 'Richtig, aber nicht in der Musterlösung.',
        aiBeyondSamples: beyond, aiProposedAt: '2026-12-08T10:00:00Z', aiParts: null,
    }
}

/** A proposal is taken by a button, marked once the field holds it, and offers to join the sample answers. */
describe('AiProposal', () => {
    it('takes the proposed points into the field', async () => {
        const view = mount(AiProposal, {props: {question, answer: answer(false), points: 0}})

        await view.get('[data-testid="ai-proposal-take"]').trigger('click')

        expect(view.emitted('take')).toEqual([[1.5]])
        expect(view.text()).toContain('Richtig, aber nicht in der Musterlösung.')
        expect(view.find('[data-testid="ai-proposal-sample"]').exists()).toBe(false)
    })

    it('marks a taken proposal and offers a missing sample answer to catalog editors only', async () => {
        const view = mount(AiProposal, {props: {question, answer: answer(true), points: 1.5}})

        expect(view.find('[data-testid="ai-proposal-taken"]').exists()).toBe(true)
        expect(view.find('[data-testid="ai-proposal-take"]').exists()).toBe(false)
        expect(view.find('[data-testid="ai-proposal-sample"]').exists()).toBe(true)

        session.canEdit = false
        const reviewer = mount(AiProposal, {props: {question, answer: answer(true), points: 1.5}})
        expect(reviewer.find('[data-testid="ai-proposal-sample"]').exists()).toBe(false)
        session.canEdit = true
    })

    it('takes the marks of each part with the points of a proposal made part by part', async () => {
        const gapQuestion = {id: 8, quizQuestionType: QuizQuestionType.FILL_IN_THE_BLANK, points: 3} as unknown as QuizQuestion
        const view = mount(AiProposal, {props: {question: gapQuestion, answer: {...answer(false), aiPoints: 2, aiParts: [true, false, true]}, points: 0}})

        expect(view.get('[data-testid="ai-proposal-parts"]').text()).toBeTruthy()
        await view.get('[data-testid="ai-proposal-take"]').trigger('click')

        expect(view.emitted('takeParts')).toEqual([[[0, 2]]])
        expect(view.emitted('take')).toEqual([[2]])
    })
})
