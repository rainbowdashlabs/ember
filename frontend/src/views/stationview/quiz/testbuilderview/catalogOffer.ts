/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import type {QuizCategory} from '@/api/generated/schema'

/** What a catalog offers a question source: its categories that hold questions, and how many each holds. */
export interface CatalogOffer {
    categories: QuizCategory[]
    counts: Record<string, number>
    total: number
}

/** The offer of a catalog read from its detail; categories without questions in it are left out. */
export function offerOf(detail: {
    categories: QuizCategory[]
    categoryQuestionCounts?: Record<string, number> | null
    questionCount: number
}): CatalogOffer {
    const counts = detail.categoryQuestionCounts ?? {}
    return {
        categories: detail.categories.filter(category => (counts[String(category.id)] ?? 0) > 0),
        counts,
        total: detail.questionCount,
    }
}

/**
 * How many questions a source can draw: those of its categories, or the whole catalog without any. Unknown
 * while the catalog's offer has not been read.
 */
export function availableQuestions(offer: CatalogOffer | undefined, categoryIds: number[]): number | null {
    if (!offer) return null
    if (categoryIds.length === 0) return offer.total
    return categoryIds.reduce((sum, id) => sum + (offer.counts[String(id)] ?? 0), 0)
}

/** The picked categories the catalog still offers; others can no longer be seen or unticked, so they go. */
export function offeredCategoryIds(offer: CatalogOffer | undefined, categoryIds: number[]): number[] {
    if (!offer) return categoryIds
    const offered = new Set(offer.categories.map(category => category.id))
    return categoryIds.filter(id => offered.has(id))
}
