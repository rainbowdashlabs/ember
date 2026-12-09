/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it} from 'vitest'
import {QuizQuestionType, type QuizQuestion} from '@/api/generated/schema'
import {initialRightParts, pointsOfParts} from './reviewParts'

function question(quizQuestionType: QuizQuestionType, config: Record<string, unknown>, points: number): QuizQuestion {
    return {quizQuestionType, config, points} as unknown as QuizQuestion
}

const agents = question(QuizQuestionType.ENUMERATION, {answers: ['Wasser', 'Schaum', 'Pulver', 'Sand'], requiredCount: 3}, 3)

describe('reviewParts', () => {
    it('finds the enumeration lines the grader counts, blank lines left out', () => {
        expect([...initialRightParts(agents, '{"items":["wasser","","Pulver","Erde"]}')]).toEqual([0, 1])
    })

    it('counts a line of an ordered enumeration only in its own place', () => {
        const chain = question(QuizQuestionType.ENUMERATION, {answers: ['Notruf', 'Erste Hilfe', 'Rettungsdienst'], orderedRequired: true}, 3)
        expect([...initialRightParts(chain, '{"items":["Notruf","Rettungsdienst","Erste Hilfe"]}')]).toEqual([0])
    })

    it('counts every accepted answer as expected when no number is set', () => {
        const all = question(QuizQuestionType.ENUMERATION, {answers: ['A', 'B'], requiredCount: 0}, 2)
        expect([...initialRightParts(all, '{"items":["A","B"]}')]).toEqual([0, 1])
        expect(pointsOfParts(all, 2)).toBe(2)
    })

    it('turns right parts into points the way the grader does', () => {
        expect(pointsOfParts(agents, 2)).toBe(2)
        expect(pointsOfParts(agents, 5)).toBe(3)
        expect(pointsOfParts(question(QuizQuestionType.FILL_IN_THE_BLANK, {pointsPerCorrect: 0.5}, 2), 3)).toBe(1.5)
    })
})
