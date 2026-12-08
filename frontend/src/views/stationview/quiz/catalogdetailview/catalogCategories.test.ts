/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it} from 'vitest'
import {splitCategories} from './catalogCategories'
import type {QuizCategory, QuizQuestion} from '@/api/generated/schema'

function category(id: number, name: string): QuizCategory {
    return {id, name} as unknown as QuizCategory
}

function question(categoryId: number | null): QuizQuestion {
    return {categoryId} as unknown as QuizQuestion
}

describe('splitCategories', () => {
    it('counts the questions of each used category and keeps the unused ones apart in their order', () => {
        const categories = [category(1, 'Atemschutz'), category(2, 'Knoten'), category(3, 'Funk'), category(4, 'Erste Hilfe')]
        const questions = [question(3), question(1), question(3), question(null)]

        const split = splitCategories(categories, questions)

        expect(split.used.map(entry => [entry.category.name, entry.count])).toEqual([['Atemschutz', 1], ['Funk', 2]])
        expect(split.unused.map(entry => entry.name)).toEqual(['Knoten', 'Erste Hilfe'])
    })
})
