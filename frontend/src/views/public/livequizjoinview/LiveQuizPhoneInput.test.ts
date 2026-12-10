/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {mount} from '@vue/test-utils'
import {describe, expect, it, vi} from 'vitest'
import LiveQuizPhoneInput from './LiveQuizPhoneInput.vue'
import type {QuestionOrder, QuizQuestionView} from '@/api/generated/schema'

vi.mock('vue-i18n', () => ({useI18n: () => ({t: (key: string) => key})}))
vi.mock('@/views/stationview/quiz/testtakeview/TestQuestionCard.vue', () => ({
    default: {
        props: ['answerParsed'],
        emits: ['reorderItems', 'setFreeAnswer'],
        template: '<div><span data-testid="parsed">{{ JSON.stringify(answerParsed) }}</span>'
            + '<button data-testid="move" @click="$emit(\'reorderItems\', 0, 1)"/></div>',
    },
}))

const ORDERING = {
    id: 31, catalogId: 4, categoryId: null, title: 'Reihenfolge', description: '', imageUrl: null, points: 1,
    position: 0, quizQuestionType: 'ORDERING', config: {items: ['a', 'b', 'c']},
} as unknown as QuizQuestionView

function input(order: QuestionOrder | null) {
    return mount(LiveQuizPhoneInput, {props: {question: ORDERING, order, busy: false, imageSrc: null, pictureSrcOf: () => ''}})
}

/** A question without tiles starts from the order the quiz shows and sends what the input made of it. */
describe('LiveQuizPhoneInput', () => {
    it('starts in the order shown and sends the answer as it stands', async () => {
        const view = input({questionId: 31, indices: [2, 0, 1], terms: [], items: [], words: [], left: []})

        expect(view.find('[data-testid="parsed"]').text()).toBe('{"order":[2,0,1]}')
        await view.find('[data-testid="move"]').trigger('click')
        await view.find('[data-testid="live-phone-send"]').trigger('click')

        expect(view.emitted('answer')?.[0]).toEqual(['{"order":[0,2,1]}'])
    })

    it('sends the starting answer when nothing was touched', async () => {
        const view = input(null)

        await view.find('[data-testid="live-phone-send"]').trigger('click')

        expect(view.emitted('answer')?.[0]).toEqual(['{"order":[0,1,2]}'])
    })
})
