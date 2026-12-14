/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {describe, expect, it} from 'vitest'
import {QuizQuestionType} from '@/api/generated/schema'
import {isAnswered} from './answeredQuestions'

/** A question counts as answered once its payload holds something the person put there. */
describe('isAnswered', () => {
    it('reads every empty starting payload as unanswered', () => {
        const empty: [QuizQuestionType, string][] = [
            [QuizQuestionType.MULTIPLE_CHOICE, '{"selected":[]}'],
            [QuizQuestionType.TRUE_FALSE, '{"value":null}'],
            [QuizQuestionType.CONNECT, '{"pairs":{}}'],
            [QuizQuestionType.FILL_IN_THE_BLANK, '{"gaps":{"0":"  "}}'],
            [QuizQuestionType.IMAGE_LABEL, '{"placements":{}}'],
            [QuizQuestionType.IMAGE_MATCH, '{"matches":{}}'],
            [QuizQuestionType.ENUMERATION, '{"items":["",""]}'],
            [QuizQuestionType.FREE_ANSWER, '{"text":""}'],
        ]
        for (const [type, answer] of empty) expect(isAnswered(type, answer, true)).toBe(false)
    })

    it('reads a given answer as answered', () => {
        expect(isAnswered(QuizQuestionType.MULTIPLE_CHOICE, '{"selected":[0]}', false)).toBe(true)
        expect(isAnswered(QuizQuestionType.TRUE_FALSE, '{"value":false}', false)).toBe(true)
        expect(isAnswered(QuizQuestionType.CONNECT, '{"pairs":{"0":"B"}}', false)).toBe(true)
        expect(isAnswered(QuizQuestionType.FREE_ANSWER, '{"text":"Wasser"}', false)).toBe(true)
    })

    it('reads steps to order as answered once they were seen', () => {
        expect(isAnswered(QuizQuestionType.ORDERING, '{"order":[0,1,2]}', false)).toBe(false)
        expect(isAnswered(QuizQuestionType.ORDERING, '{"order":[0,1,2]}', true)).toBe(true)
    })

    it('reads a missing or broken payload as unanswered', () => {
        expect(isAnswered(QuizQuestionType.FREE_ANSWER, undefined, true)).toBe(false)
        expect(isAnswered(QuizQuestionType.FREE_ANSWER, '{', true)).toBe(false)
    })
})
