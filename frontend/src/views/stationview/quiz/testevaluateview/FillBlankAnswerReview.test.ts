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
import FillBlankAnswerReview from './FillBlankAnswerReview.vue'

vi.mock('@/composables/useSession', () => ({useSession: () => ({hasPermission: () => true})}))

const i18n = createI18n({legacy: false, locale: 'de-DE', messages: {'de-DE': {}, en: {}}, missingWarn: false, fallbackWarn: false})

const question = {
    id: 4,
    quizQuestionType: QuizQuestionType.FILL_IN_THE_BLANK,
    points: 2,
    config: {text: 'Die Feuerwehr löscht [Brände] und rettet [Menschen].', answers: ['Brände', 'Menschen']},
} as unknown as QuizQuestion

const answer = {id: 9, answer: '{"gaps":{"0":"Feuer","1":"menschen"}}'} as unknown as QuizTestAnswer

function review(right: number[] = []) {
    return mount(FillBlankAnswerReview, {
        props: {question, answer, isPartRight: (_: number, gap: number) => right.includes(gap)},
        global: {plugins: [i18n]},
    })
}

describe('FillBlankAnswerReview', () => {
    it('shows the sentence with the given words, the wrong ones beside the expected word', () => {
        const view = review()

        expect(view.get('[data-testid="gap-review"]').text()).toContain('Die Feuerwehr löscht')
        expect(view.findAll('[data-testid="gap-review-gap"]').map(gap => gap.text())).toEqual(['Feuer', 'menschen'])
        expect(view.findAll('[data-testid="gap-review-expected"]').map(gap => gap.text())).toEqual(['Brände'])
        expect(view.findAll('[data-testid="gap-review-gap"]').map(gap => gap.attributes('data-mark'))).toEqual(['wrong', 'right'])
    })

    it('marks a gap the reviewer ticked as right and reports a click on a gap', async () => {
        const view = review([0])
        expect(view.find('[data-testid="gap-review-expected"]').exists()).toBe(false)

        await view.findAll('[data-testid="gap-review-gap"]')[1]!.trigger('click')
        expect(view.emitted('toggle-part')).toEqual([[9, 1, 4]])
    })

    it('shows the marks without any control for somebody who does not grade', async () => {
        const view = mount(FillBlankAnswerReview, {
            props: {question, answer, isPartRight: (_: number, gap: number) => gap === 0, readOnly: true},
            global: {plugins: [i18n]},
        })

        const gaps = view.findAll('[data-testid="gap-review-gap"]')
        expect(gaps.map(gap => gap.element.tagName)).toEqual(['SPAN', 'SPAN'])
        expect(gaps.map(gap => gap.attributes('data-mark'))).toEqual(['right', 'right'])
        expect(view.find('[data-testid="take-into-solution"]').exists()).toBe(false)
        await gaps[1]!.trigger('click')
        expect(view.emitted('toggle-part')).toBeUndefined()
    })
})
