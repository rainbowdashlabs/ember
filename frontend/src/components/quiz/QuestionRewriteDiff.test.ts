/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it, vi} from 'vitest'
import {mount} from '@vue/test-utils'
import QuestionRewriteDiff from './QuestionRewriteDiff.vue'
import {answerLinesOf, RIGHT_MARK} from './answerLines'
import {QuizQuestionType} from '@/api/generated/schema'

vi.mock('vue-i18n', () => ({useI18n: () => ({t: (key: string) => key})}))

const before = {options: [{text: 'Wasser', correct: true}, {text: 'Sand', correct: false}]}

/** The changes of a rewrite are marked per answer, compared by their place. */
describe('QuestionRewriteDiff', () => {
    it('reads the answers of a question as lines with the right ones marked', () => {
        expect(answerLinesOf(QuizQuestionType.MULTIPLE_CHOICE, before)).toEqual([`${RIGHT_MARK} Wasser`, 'Sand'])
        expect(answerLinesOf(QuizQuestionType.CONNECT, {pairs: [{left: 'LF', right: 'Löschfahrzeug'}], distractors: ['ELW']}))
            .toEqual(['LF → Löschfahrzeug', 'ELW'])
    })

    it('marks a changed answer word by word and a new one whole', () => {
        const diff = mount(QuestionRewriteDiff, {
            props: {
                type: QuizQuestionType.MULTIPLE_CHOICE,
                beforeTitle: 'Was löscht?',
                beforeConfig: before,
                afterTitle: 'Was löscht?',
                afterConfig: {options: [{text: 'Wasser', correct: true}, {text: 'Erde', correct: false}, {text: 'Öl', correct: false}]},
            },
        })

        const rows = diff.findAll('[data-testid="question-rewrite-answer"]')
        expect(rows).toHaveLength(3)
        expect(rows[1]!.find('[data-kind="removed"]').text()).toBe('Sand')
        expect(rows[1]!.find('[data-kind="added"]').text()).toBe('Erde')
        expect(rows[2]!.find('[data-kind="added"]').text()).toBe('Öl')
    })

    it('says so when nothing changed', () => {
        const diff = mount(QuestionRewriteDiff, {
            props: {type: QuizQuestionType.MULTIPLE_CHOICE, beforeTitle: 'A', beforeConfig: before, afterTitle: 'A', afterConfig: before},
        })

        expect(diff.text()).toContain('quiz.regenerate.unchanged')
    })
})
