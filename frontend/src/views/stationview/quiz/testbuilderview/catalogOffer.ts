/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import type {QuestionLevelCount, QuizCategory} from '@/api/generated/schema'

/** What a catalog offers a question source: its categories that hold questions, and how many each holds. */
export interface CatalogOffer {
    categories: QuizCategory[]
    counts: Record<string, number>
    total: number
    /** How many questions share each pair of category and difficulty. */
    levels: QuestionLevelCount[]
}

/** A range of difficulty a source draws from; either bound may be open. */
export interface LevelRange {
    min: number | null
    max: number | null
}

/** The offer of a catalog read from its detail; categories without questions in it are left out. */
export function offerOf(detail: {
    categories: QuizCategory[]
    categoryQuestionCounts?: Record<string, number> | null
    questionLevels?: QuestionLevelCount[] | null
    questionCount: number
}): CatalogOffer {
    const counts = detail.categoryQuestionCounts ?? {}
    return {
        categories: detail.categories.filter(category => (counts[String(category.id)] ?? 0) > 0),
        counts,
        total: detail.questionCount,
        levels: detail.questionLevels ?? [],
    }
}

/**
 * How many questions a source can draw: those of its categories, or the whole catalog without any, and with a range
 * of difficulty set only the rated questions inside it. Unknown while the catalog's offer has not been read.
 */
export function availableQuestions(offer: CatalogOffer | undefined, categoryIds: number[], range: LevelRange = {min: null, max: null}): number | null {
    if (!offer) return null
    if (range.min === null && range.max === null) {
        if (categoryIds.length === 0) return offer.total
        return categoryIds.reduce((sum, id) => sum + (offer.counts[String(id)] ?? 0), 0)
    }
    return offer.levels
        .filter(level => categoryIds.length === 0 || (level.categoryId !== null && categoryIds.includes(level.categoryId)))
        .filter(level => level.difficulty !== null
            && (range.min === null || level.difficulty >= range.min)
            && (range.max === null || level.difficulty <= range.max))
        .reduce((sum, level) => sum + level.count, 0)
}

/** The picked categories the catalog still offers; others can no longer be seen or unticked, so they go. */
export function offeredCategoryIds(offer: CatalogOffer | undefined, categoryIds: number[]): number[] {
    if (!offer) return categoryIds
    const offered = new Set(offer.categories.map(category => category.id))
    return categoryIds.filter(id => offered.has(id))
}
