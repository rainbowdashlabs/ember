/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it, vi} from 'vitest'
import {mount} from '@vue/test-utils'
import {createI18n} from 'vue-i18n'
import {QuizQuestionType, type QuizQuestion, type QuizTestAnswer} from '@/api/generated/schema'
import EnumerationAnswerReview from './EnumerationAnswerReview.vue'
import FreeAnswerReview from './FreeAnswerReview.vue'

vi.mock('@/composables/useSession', () => ({useSession: () => ({hasPermission: () => true})}))

const i18n = createI18n({legacy: false, locale: 'de-DE', messages: {'de-DE': {}, en: {}}, missingWarn: false, fallbackWarn: false})

const question = {id: 4, quizQuestionType: QuizQuestionType.ENUMERATION, points: 3, config: {answers: ['Wasser', 'Schaum', 'Pulver'], requiredCount: 2}} as unknown as QuizQuestion
const answer = {id: 9, answer: '{"items":["Wasser","Erde"]}'} as unknown as QuizTestAnswer

describe('EnumerationAnswerReview', () => {
    it('shows the lines handed in with their marks, the unnamed answers, and reports a click on a line', async () => {
        const view = mount(EnumerationAnswerReview, {
            props: {question, answer, isPartRight: (_: number, index: number) => index === 0},
            global: {plugins: [i18n]},
        })

        const lines = view.findAll('[data-testid="enumeration-review-line"]')
        expect(lines.map(line => [line.text(), line.attributes('data-mark')])).toEqual([['Wasser', 'right'], ['Erde', 'wrong']])
        expect(view.get('[data-testid="enumeration-review-unnamed"]').text()).toContain('Schaum, Pulver')

        await lines[1]!.trigger('click')
        expect(view.emitted('toggle-part')).toEqual([[9, 1, 4]])
    })
})

describe('FreeAnswerReview', () => {
    const free = {id: 3, quizQuestionType: QuizQuestionType.FREE_ANSWER, points: 2, config: {answers: ['PSA']}} as unknown as QuizQuestion

    function review(points: number | undefined) {
        return mount(FreeAnswerReview, {props: {question: free, answer: {id: 1, answer: '{"text":"PSA"}'} as unknown as QuizTestAnswer, points}, global: {plugins: [i18n]}})
    }

    it('outlines the check at full points, the cross at none and neither in between', () => {
        const pressed = (points: number | undefined) => ['review-mark-correct', 'review-mark-wrong']
            .map(id => review(points).get(`[data-testid="${id}"]`).attributes('aria-pressed'))
        expect(pressed(2)).toEqual(['true', 'false'])
        expect(pressed(0)).toEqual(['false', 'true'])
        expect(pressed(1)).toEqual(['false', 'false'])
        expect(pressed(undefined)).toEqual(['false', 'false'])
    })

    it('leaves out the check and the cross for somebody who does not grade', () => {
        const view = mount(FreeAnswerReview, {
            props: {question: free, answer: {id: 1, answer: '{"text":"PSA"}'} as unknown as QuizTestAnswer, points: 2, readOnly: true},
            global: {plugins: [i18n]},
        })

        expect(view.find('[data-testid="review-mark-correct"]').exists()).toBe(false)
        expect(view.find('[data-testid="review-mark-wrong"]').exists()).toBe(false)
        expect(view.find('[data-testid="review-sample"]').exists()).toBe(true)
    })
})

describe('EnumerationAnswerReview read only', () => {
    it('shows the lines with their marks as text, without taking one into the solution', async () => {
        const view = mount(EnumerationAnswerReview, {
            props: {question, answer, isPartRight: (_: number, index: number) => index === 0, readOnly: true},
            global: {plugins: [i18n]},
        })

        const lines = view.findAll('[data-testid="enumeration-review-line"]')
        expect(lines.map(line => [line.element.tagName, line.attributes('data-mark')])).toEqual([['SPAN', 'right'], ['SPAN', 'wrong']])
        expect(view.find('[data-testid="take-into-solution"]').exists()).toBe(false)
        await lines[0]!.trigger('click')
        expect(view.emitted('toggle-part')).toBeUndefined()
    })
})
