/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it} from 'vitest'
import {QuizQuestionType} from '@/api/generated/schema'
import {perCategory, rewriteEntry, shapeOf} from './generationEntries'

const shape = {right: {min: 1, max: 2}}
const none = {min: null, max: null}

describe('perCategory', () => {
    it('asks the whole count once per category, once without any, and leaves empty entries out', () => {
        const asked = perCategory([
            {quizQuestionType: QuizQuestionType.MULTIPLE_CHOICE, count: 5, categoryIds: ['2', '3'], shape, difficulty: {min: 3, max: 4}},
            {quizQuestionType: QuizQuestionType.ORDERING, count: 2, categoryIds: [], shape: {}, difficulty: none},
            {quizQuestionType: QuizQuestionType.TRUE_FALSE, count: 0, categoryIds: ['2'], shape: {}, difficulty: none},
        ])

        expect(asked.map(entry => [entry.quizQuestionType, entry.count, entry.categoryId])).toEqual([
            [QuizQuestionType.MULTIPLE_CHOICE, 5, 2],
            [QuizQuestionType.MULTIPLE_CHOICE, 5, 3],
            [QuizQuestionType.ORDERING, 2, null],
        ])
        expect(shapeOf(asked, QuizQuestionType.MULTIPLE_CHOICE, 3)).toEqual(shape)
        expect(shapeOf(asked, QuizQuestionType.ORDERING, undefined)).toEqual({})
        expect(asked[1]?.difficulty).toEqual({min: 3, max: 4})
    })

    it('writes a preview again with the parts it was asked with, at its own level', () => {
        expect(rewriteEntry({title: 'T', config: '{}', quizQuestionType: QuizQuestionType.ORDERING, categoryId: 4, shape: {steps: {min: 4, max: 4}}, difficulty: 5, accepted: true}))
            .toEqual({quizQuestionType: QuizQuestionType.ORDERING, count: 1, categoryId: 4, shape: {steps: {min: 4, max: 4}}, difficulty: {min: 5, max: 5}})
    })
})
