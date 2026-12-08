/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it} from 'vitest'
import {QuizQuestionType} from '@/api/generated/schema'
import {SELF_GRADED, trainingAnswer, type TrainingInput} from './trainingAnswer'

const input: TrainingInput = {
    text: 'Mastwurf\n\n Ankerstich ',
    trueFalse: true,
    mcSelections: new Set([2, 0]),
    order: [1, 0],
    pairs: {'0': 'Löschfahrzeug'},
    gaps: {'0': '15 Meter'},
    imageLabel: {placements: {}},
    imageMatch: {matches: {}},
}

/** Training sends its answers in the shape a test sends them, so the server grades both alike. */
describe('trainingAnswer', () => {
    it('builds the answer of each type a test would send', () => {
        expect(trainingAnswer(QuizQuestionType.MULTIPLE_CHOICE, input)).toBe('{"selected":[0,2]}')
        expect(trainingAnswer(QuizQuestionType.TRUE_FALSE, input)).toBe('{"value":true}')
        expect(trainingAnswer(QuizQuestionType.ORDERING, input)).toBe('{"order":[1,0]}')
        expect(trainingAnswer(QuizQuestionType.CONNECT, input)).toBe('{"pairs":{"0":"Löschfahrzeug"}}')
        expect(trainingAnswer(QuizQuestionType.FILL_IN_THE_BLANK, input)).toBe('{"gaps":{"0":"15 Meter"}}')
        expect(trainingAnswer(QuizQuestionType.ENUMERATION, input)).toBe('{"items":["Mastwurf","Ankerstich"]}')
        expect(trainingAnswer(QuizQuestionType.IMAGE_MATCH, input)).toBe('{"matches":{}}')
    })

    it('sends nothing for what the learner grades by their own word, and no answer for an untouched true or false', () => {
        expect(SELF_GRADED.has(QuizQuestionType.FREE_ANSWER)).toBe(true)
        expect(trainingAnswer(QuizQuestionType.FREE_ANSWER, input)).toBeNull()
        expect(trainingAnswer(QuizQuestionType.TRUE_FALSE, {...input, trueFalse: null})).toBeNull()
    })
})
