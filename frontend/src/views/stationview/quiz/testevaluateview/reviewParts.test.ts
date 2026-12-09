/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it} from 'vitest'
import {QuizQuestionType, type QuizQuestion} from '@/api/generated/schema'
import {ORDER_PART, initialRightParts, pointsOfParts} from './reviewParts'

function question(quizQuestionType: QuizQuestionType, config: Record<string, unknown>, points: number): QuizQuestion {
    return {quizQuestionType, config, points} as unknown as QuizQuestion
}

const agents = question(QuizQuestionType.ENUMERATION, {answers: ['Wasser', 'Schaum', 'Pulver', 'Sand'], requiredCount: 3}, 3)

describe('reviewParts', () => {
    it('finds the enumeration lines the grader counts, blank lines left out', () => {
        expect([...initialRightParts(agents, '{"items":["wasser","","Pulver","Erde"]}')]).toEqual([0, 1])
    })

    it('counts the answers of an ordered enumeration anywhere and adds the order part when all stand in order', () => {
        const chain = question(QuizQuestionType.ENUMERATION, {answers: ['Notruf', 'Erste Hilfe', 'Rettungsdienst'], requiredCount: 3, orderedRequired: true}, 4)
        const mixed = '{"items":["Notruf","Rettungsdienst","Erste Hilfe"]}'
        expect([...initialRightParts(chain, mixed)]).toEqual([0, 1, 2])
        expect(pointsOfParts(chain, mixed, initialRightParts(chain, mixed))).toBe(3)
        const ordered = '{"items":["Notruf","Erste Hilfe","Rettungsdienst"]}'
        expect([...initialRightParts(chain, ordered)]).toEqual([0, 1, 2, ORDER_PART])
        expect(pointsOfParts(chain, ordered, initialRightParts(chain, ordered))).toBe(4)
    })

    it('counts a field as often as it names answers', () => {
        const chain = question(QuizQuestionType.ENUMERATION, {answers: ['Sofortmaßnahmen', 'Notruf', 'Erste Hilfe', 'Rettungsdienst', 'Krankenhaus'], requiredCount: 5}, 5)
        const given = '{"items":["Eigenschutz und Absichern, Erste Hilfe und Sofortmaßnahmen, Weitere erste Hilfe, Übergabe an den Rettungsdienst und das KRankenhaus"]}'
        const right = initialRightParts(chain, given)
        expect([...right]).toEqual([0])
        expect(pointsOfParts(chain, given, right)).toBe(4)
    })

    it('counts every accepted answer as expected when no number is set', () => {
        const all = question(QuizQuestionType.ENUMERATION, {answers: ['A', 'B'], requiredCount: 0}, 2)
        expect([...initialRightParts(all, '{"items":["A","B"]}')]).toEqual([0, 1])
        expect(pointsOfParts(all, '{"items":["A","B"]}', new Set([0, 1]))).toBe(2)
    })

    it('turns right parts into points the way the grader does', () => {
        const five = '{"items":["Wasser","Schaum","Pulver","Sand","Erde"]}'
        expect(pointsOfParts(agents, five, new Set([0, 1]))).toBe(2)
        expect(pointsOfParts(agents, five, new Set([0, 1, 2, 3, 4]))).toBe(3)
        expect(pointsOfParts(question(QuizQuestionType.FILL_IN_THE_BLANK, {pointsPerCorrect: 0.5}, 2), null, new Set([0, 1, 2]))).toBe(1.5)
    })
})
