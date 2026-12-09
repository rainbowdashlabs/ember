/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it, vi} from 'vitest'
import {mount} from '@vue/test-utils'
import AnswerReviewSwitch from './AnswerReviewSwitch.vue'
import {QuizQuestionType, type QuizQuestion, type QuizTestAnswer} from '@/api/generated/schema'

vi.mock('@/composables/useSession', () => ({useSession: () => ({hasPermission: () => true})}))

vi.mock('vue-i18n', () => ({useI18n: () => ({t: (key: string) => key})}))

function review(type: QuizQuestionType, config: Record<string, unknown>, answer: unknown, isPartRight: (answerId: number, index: number) => boolean = () => false) {
    return mount(AnswerReviewSwitch, {
        props: {
            question: {id: 7, quizQuestionType: type, config, points: 2} as unknown as QuizQuestion,
            answer: {id: 1, attemptId: 1, questionId: 7, answer: JSON.stringify(answer)} as unknown as QuizTestAnswer,
            order: null,
            isPartRight,
        },
    })
}

function marksOf(view: ReturnType<typeof review>): (string | undefined)[] {
    return view.findAll('[data-mark]').map(element => element.attributes('data-mark'))
}

/** The test review keeps its layout and takes the marks training shows. */
describe('AnswerReviewSwitch marks', () => {
    it('marks choices like training does', () => {
        const view = review(QuizQuestionType.MULTIPLE_CHOICE,
            {options: [{text: 'Wasser', correct: true}, {text: 'Schaum', correct: true}, {text: 'Öl', correct: false}]},
            {selected: [0, 2]})

        expect(marksOf(view)).toEqual(['right', 'missed', 'wrong'])
    })

    it('marks a wrong gap red until the reviewer ticks it', () => {
        const view = review(QuizQuestionType.FILL_IN_THE_BLANK, {text: 'Ein C-Schlauch ist [15 Meter] lang, ein B-Schlauch hat [52] mm.', answers: ['15 Meter', '52']}, {gaps: {'0': '15 meter', '1': '42'}})
        expect(marksOf(view)).toEqual(['right', 'wrong'])

        const ticked = review(QuizQuestionType.FILL_IN_THE_BLANK, {text: 'Ein C-Schlauch ist [15 Meter] lang, ein B-Schlauch hat [52] mm.', answers: ['15 Meter', '52']}, {gaps: {'0': '15 meter', '1': '42'}}, () => true)
        expect(marksOf(ticked)).toEqual(['right', 'right'])
    })

    it('marks the entries of an enumeration as the review holds them and lists what was not named', () => {
        const view = review(QuizQuestionType.ENUMERATION, {answers: ['Mastwurf', 'Ankerstich']}, {items: ['Mastwurf', 'Palstek']}, (_: number, index: number) => index === 0)

        expect(marksOf(view)).toEqual(['right', 'wrong'])
        expect(view.text()).toContain('Ankerstich')
    })
})
