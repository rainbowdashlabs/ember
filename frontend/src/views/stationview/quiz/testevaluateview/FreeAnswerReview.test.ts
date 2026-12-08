/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it} from 'vitest'
import {mount} from '@vue/test-utils'
import {createI18n} from 'vue-i18n'
import {QuizQuestionType, type QuizQuestion, type QuizTestAnswer} from '@/api/generated/schema'
import FreeAnswerReview from './FreeAnswerReview.vue'

const i18n = createI18n({legacy: false, locale: 'de-DE', messages: {'de-DE': {}, en: {}}, missingWarn: false, fallbackWarn: false})

function review(type: QuizQuestionType, config: Record<string, unknown>) {
    return mount(FreeAnswerReview, {
        props: {
            question: {id: 3, quizQuestionType: type, points: 2, config} as unknown as QuizQuestion,
            answer: {id: 9, answer: '{"text":"BCBC Verteiler"}'} as unknown as QuizTestAnswer,
        },
        global: {plugins: [i18n]},
    })
}

describe('FreeAnswerReview', () => {
    it('shows the solution a picture question was written with', () => {
        const view = review(QuizQuestionType.IMAGE_TEXT, {answer: 'Ein Verteiler mit B-Eingang.'})

        expect(view.get('[data-testid="review-sample"]').text()).toBe('Ein Verteiler mit B-Eingang.')
    })

    it('leaves the solution out for a picture question written without one', () => {
        expect(review(QuizQuestionType.IMAGE_TEXT, {}).find('[data-testid="review-sample"]').exists()).toBe(false)
    })
})
