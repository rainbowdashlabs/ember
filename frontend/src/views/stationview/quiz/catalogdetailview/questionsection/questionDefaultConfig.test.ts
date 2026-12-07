/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {describe, expect, it} from 'vitest'
import {QuizQuestionType} from '@/api/generated/schema'
import {defaultConfigFor, defaultPointsPerCorrect, pointsPerCorrectOf} from './questionDefaultConfig'

/** A new question earns half a point per item for the types made of many small parts, and one point otherwise. */
describe('default points per correct item', () => {
    it.each([
        [QuizQuestionType.ENUMERATION, 0.5],
        [QuizQuestionType.CONNECT, 0.5],
        [QuizQuestionType.ORDERING, 0.5],
        [QuizQuestionType.MULTIPLE_CHOICE, 1],
        [QuizQuestionType.FILL_IN_THE_BLANK, 1],
        [QuizQuestionType.FREE_ANSWER, 1],
    ])('starts a new %s question at %d', (type, points) => {
        expect(defaultConfigFor(type).pointsPerCorrect).toBe(points)
        expect(defaultPointsPerCorrect(type)).toBe(points)
    })

    it('keeps the points a question sets and falls back to its type otherwise', () => {
        expect(pointsPerCorrectOf({pointsPerCorrect: 2}, QuizQuestionType.CONNECT)).toBe(2)
        expect(pointsPerCorrectOf({}, QuizQuestionType.CONNECT)).toBe(0.5)
        expect(pointsPerCorrectOf({pointsPerCorrect: 0}, QuizQuestionType.MULTIPLE_CHOICE)).toBe(1)
    })
})
