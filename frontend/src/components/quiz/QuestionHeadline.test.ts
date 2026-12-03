/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {mount} from '@vue/test-utils'
import {describe, expect, it} from 'vitest'
import {QuizQuestionType, type QuizQuestion} from '@/api/generated/schema'
import QuestionHeadline from './QuestionHeadline.vue'

function question(quizQuestionType: QuizQuestionType, config: Record<string, unknown>): Pick<QuizQuestion, 'title' | 'quizQuestionType' | 'config'> {
    return {title: 'Ergänze den Lückentext.', quizQuestionType, config: config as QuizQuestion['config']}
}

/** A collapsed question names a gap question by its text, its answers highlighted, and any other by its title. */
describe('QuestionHeadline', () => {
    it('shows the text of a gap question with its answers highlighted', () => {
        const wrapper = mount(QuestionHeadline, {
            props: {question: question(QuizQuestionType.FILL_IN_THE_BLANK, {text: 'Ein C-Schlauch ist [15 Meter] lang.'})},
        })

        expect(wrapper.text()).toBe('Ein C-Schlauch ist 15 Meter lang.')
        expect(wrapper.find('[data-testid="gap-answer"]').text()).toBe('15 Meter')
    })

    it('shows the title of any other question', () => {
        const wrapper = mount(QuestionHeadline, {
            props: {question: {...question(QuizQuestionType.MULTIPLE_CHOICE, {options: []}), title: 'Welches Löschmittel?'}},
        })

        expect(wrapper.text()).toBe('Welches Löschmittel?')
    })
})
