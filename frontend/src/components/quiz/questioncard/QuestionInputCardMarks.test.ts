/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it, vi} from 'vitest'
import {mount} from '@vue/test-utils'
import QuestionInputCard from './QuestionInputCard.vue'
import {QuizQuestionType, type QuizQuestion} from '@/api/generated/schema'

vi.mock('vue-i18n', () => ({useI18n: () => ({t: (key: string) => key})}))
vi.mock('@/api', () => ({quiz: {questionImageUrl: () => ''}}))

function card(type: QuizQuestionType, config: Record<string, unknown>, answers: Record<string, unknown> = {}) {
    return mount(QuestionInputCard, {
        props: {
            question: {id: 1, title: 'Frage', description: '', quizQuestionType: type, imageUrl: null} as unknown as QuizQuestion,
            config,
            disabled: true,
            solutionShown: true,
            tfAnswer: null,
            freeAnswer: '',
            mcSelections: new Set<number>(),
            fillGaps: {},
            orderItems: [],
            connectPairs: {},
            ...answers,
        },
    })
}

function marksOf(view: ReturnType<typeof card>, selector: string): (string | undefined)[] {
    return view.findAll(selector).map(element => element.attributes('data-mark'))
}

/** Once the solution is shown, the own answer stays where it was given and each part carries its mark. */
describe('QuestionInputCard marks', () => {
    it('marks chosen options and outlines a right one left out', () => {
        const view = card(QuizQuestionType.MULTIPLE_CHOICE,
            {options: [{text: 'Wasser', correct: true}, {text: 'Schaum', correct: true}, {text: 'Öl', correct: false}]},
            {mcSelections: new Set([0, 2])})

        expect(marksOf(view, '[role="checkbox"]')).toEqual(['right', 'missed', 'wrong'])
    })

    it('marks the chosen button of a true or false question and the right one', () => {
        const view = card(QuizQuestionType.TRUE_FALSE, {correctAnswer: true}, {tfAnswer: false})

        expect(marksOf(view, '[data-testid="true-false-choice"]')).toEqual(['missed', 'wrong'])
    })

    it('marks gaps in place and shows the right word beside a wrong one', () => {
        const view = card(QuizQuestionType.FILL_IN_THE_BLANK,
            {text: 'Ein C-Schlauch ist [15 Meter] lang und [52] mm dick.', answers: ['15 Meter', '52']},
            {fillGaps: {'0': '15 meter', '1': '42'}})

        expect(marksOf(view, '[data-testid="marked-gap"]')).toEqual(['right', 'wrong'])
        expect(view.findAll('[data-testid="marked-gap"]')[1]!.text()).toContain('52')
    })

    it('marks ordered items and names the place a wrong one belongs to', () => {
        const view = card(QuizQuestionType.ORDERING, {items: ['Erkunden', 'Retten', 'Löschen']}, {orderItems: [0, 2, 1]})

        expect(marksOf(view, '[data-testid="ordering-item"]')).toEqual(['right', 'wrong', 'wrong'])
        expect(view.findAll('[data-testid="ordering-place"]').map(place => place.text())).toEqual(['3', '2'])
    })

    it('marks the entries of an enumeration and lists what was missing', () => {
        const view = card(QuizQuestionType.ENUMERATION, {answers: ['Mastwurf', 'Ankerstich'], requiredCount: 2}, {freeAnswer: 'mastwurf\nPalstek'})

        expect(marksOf(view, '[data-testid="marked-enumeration"] li')).toEqual(['right', 'wrong'])
        expect(view.text()).toContain('Ankerstich')
    })
})
