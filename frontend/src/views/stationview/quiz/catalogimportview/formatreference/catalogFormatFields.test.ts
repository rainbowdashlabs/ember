/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {describe, expect, it} from 'vitest'
import {QuizQuestionType} from '@/api/generated/schema'
import {QUESTION_TYPE_FORMATS} from './catalogFormatFields'

describe('QUESTION_TYPE_FORMATS', () => {
    it('lists every question type once', () => {
        const listed = QUESTION_TYPE_FORMATS.map(entry => entry.type).sort()
        expect(listed).toEqual(Object.values(QuizQuestionType).sort())
    })

    it('shows configs that read as JSON', () => {
        for (const entry of QUESTION_TYPE_FORMATS) {
            expect(() => JSON.parse(entry.config)).not.toThrow()
        }
    })
})
