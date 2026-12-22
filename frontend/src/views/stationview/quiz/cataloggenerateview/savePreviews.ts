/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {ai as aiApi, quiz} from '@/api'
import {QuizQuestionSource, QuizQuestionType, type QuizQuestion} from '@/api/generated/schema'
import type {GenPreview} from './GenerationReviewPanel.vue'

/**
 * Saves the accepted questions into a catalog as written by an AI, each with the wiki sources it rests on. A saved
 * question is taken out of the selection and marked saved at once, so a save that fails halfway and is tried again
 * does not save the first ones a second time.
 *
 * @param fallbackDifficulty the level a question without its own is saved with, none to leave it unrated
 */
export async function saveAcceptedPreviews(
    catalogId: number, previews: readonly GenPreview[], fallbackDifficulty: number | null,
): Promise<void> {
    for (const preview of previews.filter(each => each.accepted)) {
        await quiz.createQuestion(catalogId, {
            quizQuestionType: preview.quizQuestionType,
            title: preview.title,
            config: aiApi.generatedConfig(preview.config),
            categoryId: preview.categoryId,
            source: QuizQuestionSource.AI_GENERATED,
            difficulty: preview.difficulty ?? fallbackDifficulty,
            sources: preview.sources ?? [],
        })
        preview.accepted = false
        preview.saved = true
    }
}

function nameOf(type: QuizQuestionType, title: string, config: unknown): string {
    const text = type === QuizQuestionType.FILL_IN_THE_BLANK && typeof config === 'object' && config !== null
        ? (config as {text?: unknown}).text
        : null
    return (typeof text === 'string' ? text : title).trim().toLowerCase().replace(/\s+/g, ' ')
}

/**
 * Marks the proposals the catalog holds already as saved and takes them out of the selection, so a review opened a
 * second time does not save them again. A gap text is told apart by its sentence, since its title is always the same.
 */
export function markSaved(previews: readonly GenPreview[], held: readonly QuizQuestion[]): void {
    const names = new Set(held.map(question => nameOf(question.quizQuestionType, question.title, question.config)))
    for (const preview of previews) {
        if (!names.has(nameOf(preview.quizQuestionType, preview.title, aiApi.generatedConfig(preview.config)))) continue
        preview.accepted = false
        preview.saved = true
    }
}
