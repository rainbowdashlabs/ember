/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import type {DifficultyRange, GenerationShape, QuizQuestionType} from '@/api/generated/schema'
import {NO_DIFFICULTY} from '@/components/quiz/difficultyRange'
import type {GenEntry} from './GenerationConfigForm.vue'
import type {GenPreview} from './GenerationReviewPanel.vue'

/** One entry as the server takes it: a type, a count, at most one category, the parts and the range it spreads over. */
export interface AskedEntry {
    quizQuestionType: QuizQuestionType
    count: number
    categoryId: number | null
    shape: GenerationShape
    difficulty: DifficultyRange
}

/**
 * The entries as the server takes them: one per category chosen, each with the whole count, and one without a
 * category where none was chosen. Entries asking for nothing are left out.
 */
export function perCategory(entries: readonly GenEntry[]): AskedEntry[] {
    return entries.filter(entry => entry.count > 0).flatMap(entry =>
        (entry.categoryIds.length > 0 ? entry.categoryIds.map(Number) : [null]).map(categoryId => ({
            quizQuestionType: entry.quizQuestionType,
            count: entry.count,
            categoryId,
            shape: entry.shape,
            difficulty: entry.difficulty,
        })))
}

/**
 * The parts a written question was asked with, found by its type and category. Two entries of the same type and
 * category share the first one's parts here, since a written question carries no more than those two.
 */
export function shapeOf(asked: readonly AskedEntry[], type: QuizQuestionType, categoryId: number | null | undefined): GenerationShape | null {
    return asked.find(entry => entry.quizQuestionType === type && entry.categoryId === (categoryId ?? null))?.shape ?? null
}

/** The one entry that writes a preview again: its type, its category, the parts it was asked with and its level. */
export function rewriteEntry(preview: GenPreview) {
    const difficulty = preview.difficulty == null ? NO_DIFFICULTY : {min: preview.difficulty, max: preview.difficulty}
    return {quizQuestionType: preview.quizQuestionType, count: 1, categoryId: preview.categoryId, shape: preview.shape, difficulty}
}
