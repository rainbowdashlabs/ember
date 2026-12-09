/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {mount, shallowMount} from '@vue/test-utils'
import {describe, expect, it, vi} from 'vitest'
import {QuizQuestionSource, QuizQuestionType, type QuizQuestion, type QuizTestAnswer} from '@/api/generated/schema'
import ImageMatchReview from '@/components/quiz/picturereview/ImageMatchReview.vue'
import McAnswerReview from './McAnswerReview.vue'
import PictureAnswerReview from './PictureAnswerReview.vue'

vi.mock('@/api', () => ({quiz: {questionImageUrl: () => '/image', questionPictureUrl: () => '/picture'}}))

function question(quizQuestionType: QuizQuestionType, config: Record<string, unknown>): QuizQuestion {
    return {
        id: 7, catalogId: 1, categoryId: null, description: '', imageUrl: null, points: 1, position: 0, autoPoints: true,
        quizQuestionType, title: 'Frage', config: config as QuizQuestion['config'],
        createdAt: '2026-03-02T18:00:00Z', updatedAt: '2026-03-02T18:00:00Z', source: QuizQuestionSource.HUMAN, difficulty: null, explanation: '',
    }
}

function answer(value: unknown): QuizTestAnswer {
    return {
        id: 1, attemptId: 1, questionId: 7, answer: JSON.stringify(value), points: null, graded: false, position: 0, sectionId: null,
        aiPoints: null, aiReason: null, aiBeyondSamples: false, aiProposedAt: null, aiParts: null,
    }
}

const ORDER = {questionId: 7, indices: [2, 0, 1], terms: ['t2', 't1'], items: ['i2', 'i1'], words: [], left: []}

/** The grading page shows every question as the person saw it in their attempt. */
describe('grading in the attempt order', () => {
    it('lists the choices in the attempt order and still marks the ones ticked', () => {
        const wrapper = mount(McAnswerReview, {
            props: {
                question: question(QuizQuestionType.MULTIPLE_CHOICE, {
                    options: [{text: 'Erste', correct: true}, {text: 'Zweite', correct: false}, {text: 'Dritte', correct: false}],
                }),
                answer: answer({selected: [1]}),
                order: ORDER,
            },
        })

        const rows = wrapper.findAll('span').map(span => span.text()).filter(text => ['Erste', 'Zweite', 'Dritte'].includes(text))
        expect(rows).toEqual(['Dritte', 'Erste', 'Zweite'])
        expect(wrapper.html()).toContain('bg-error/10')
    })

    it('hands the pictures and terms of a matching question on in the attempt order', () => {
        const wrapper = shallowMount(PictureAnswerReview, {
            props: {
                question: question(QuizQuestionType.IMAGE_MATCH, {
                    items: [{id: 'i1', termId: 't1'}, {id: 'i2', termId: 't2'}],
                    terms: [{id: 't1', text: 'A'}, {id: 't2', text: 'B'}],
                }),
                answer: answer({matches: {}}),
                order: ORDER,
            },
        })

        const config = wrapper.findComponent(ImageMatchReview).props('config') as Record<string, {id: string}[]>
        expect(config.items!.map(item => item.id)).toEqual(['i2', 'i1'])
        expect(config.terms!.map(term => term.id)).toEqual(['t2', 't1'])
    })
})
