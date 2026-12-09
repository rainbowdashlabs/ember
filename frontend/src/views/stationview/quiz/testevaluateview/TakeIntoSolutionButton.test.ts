/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {beforeEach, describe, expect, it, vi} from 'vitest'
import {flushPromises, mount} from '@vue/test-utils'
import {createI18n} from 'vue-i18n'
import {QuizQuestionType, type QuizQuestion, type QuizTestAnswer} from '@/api/generated/schema'
import FillBlankAnswerReview from './FillBlankAnswerReview.vue'
import EnumerationAnswerReview from './EnumerationAnswerReview.vue'

const api = vi.hoisted(() => ({addSampleAnswer: vi.fn()}))
const session = vi.hoisted(() => ({canEdit: true}))
vi.mock('@/api', () => ({quiz: api}))
vi.mock('@/composables/useSession', () => ({useSession: () => ({hasPermission: () => session.canEdit})}))

const i18n = createI18n({legacy: false, locale: 'de-DE', messages: {'de-DE': {}, en: {}}, missingWarn: false, fallbackWarn: false})

const question = {
    id: 4,
    quizQuestionType: QuizQuestionType.FILL_IN_THE_BLANK,
    points: 2,
    config: {text: 'Die Feuerwehr löscht [Brände] und rettet [Menschen].', answers: ['Brände', 'Menschen']},
} as unknown as QuizQuestion
const answer = {id: 9, answer: '{"gaps":{"0":"Feuer","1":"Menschen"}}'} as unknown as QuizTestAnswer

function review() {
    return mount(FillBlankAnswerReview, {
        props: {question, answer, isPartRight: () => true},
        global: {plugins: [i18n]},
    })
}

describe('TakeIntoSolutionButton', () => {
    beforeEach(() => {
        api.addSampleAnswer.mockReset().mockResolvedValue(undefined)
        session.canEdit = true
    })

    it('offers a gap counted right with a new word for its solution and takes it in as a variant of that gap', async () => {
        const view = review()

        const plus = view.findAll('[data-testid="take-into-solution"]')
        expect(plus).toHaveLength(1)
        await plus[0]!.trigger('click')
        await flushPromises()

        expect(api.addSampleAnswer).toHaveBeenCalledWith(4, 'Feuer', 0)
        expect(view.find('[data-testid="taken-into-solution"]').exists()).toBe(true)
    })

    it('offers nothing to someone who may not edit catalogs', () => {
        session.canEdit = false
        expect(review().find('[data-testid="take-into-solution"]').exists()).toBe(false)
    })

    it('offers nothing for a word its gap holds already or one that cannot stand in a gap', () => {
        const held = mount(FillBlankAnswerReview, {
            props: {question, answer: {id: 9, answer: '{"gaps":{"0":"brände","1":"Men]schen"}}'} as unknown as QuizTestAnswer, isPartRight: () => true},
            global: {plugins: [i18n]},
        })
        expect(held.find('[data-testid="take-into-solution"]').exists()).toBe(false)
    })

    it('offers a right enumeration line not yet accepted, but none for an enumeration counted in order', async () => {
        const enumeration = (ordered: boolean) => mount(EnumerationAnswerReview, {
            props: {
                question: {id: 5, quizQuestionType: QuizQuestionType.ENUMERATION, points: 2, config: {answers: ['Wasser'], orderedRequired: ordered}} as unknown as QuizQuestion,
                answer: {id: 3, answer: '{"items":["Wasser","Sand"]}'} as unknown as QuizTestAnswer,
                isPartRight: () => true,
            },
            global: {plugins: [i18n]},
        })

        const plus = enumeration(false).findAll('[data-testid="take-into-solution"]')
        expect(plus).toHaveLength(1)
        await plus[0]!.trigger('click')
        await flushPromises()
        expect(api.addSampleAnswer).toHaveBeenCalledWith(5, 'Sand', null)
        expect(enumeration(true).find('[data-testid="take-into-solution"]').exists()).toBe(false)
    })
})
