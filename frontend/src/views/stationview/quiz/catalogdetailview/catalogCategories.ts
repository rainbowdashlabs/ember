/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {computed, inject, provide, type ComputedRef, type InjectionKey} from 'vue'
import type {QuizCategory, QuizQuestion} from '@/api/generated/schema'

/** A category the catalog uses, with how many of its questions carry it. */
export interface UsedCategory {
    category: QuizCategory
    count: number
}

/** The station's categories split into those the catalog's questions carry and the rest. */
export interface CatalogCategories {
    used: UsedCategory[]
    unused: QuizCategory[]
}

const NO_CATALOG: CatalogCategories = {used: [], unused: []}

const CATALOG_CATEGORIES: InjectionKey<ComputedRef<CatalogCategories>> = Symbol('quizCatalogCategories')

/** Splits the categories by whether a question of the catalog carries them, keeping their order. */
export function splitCategories(categories: QuizCategory[], questions: QuizQuestion[]): CatalogCategories {
    const counts = new Map<number, number>()
    for (const question of questions) {
        if (question.categoryId != null) counts.set(question.categoryId, (counts.get(question.categoryId) ?? 0) + 1)
    }
    const used: UsedCategory[] = []
    const unused: QuizCategory[] = []
    for (const category of categories) {
        const count = counts.get(category.id)
        if (count) used.push({category, count})
        else unused.push(category)
    }
    return {used, unused}
}

/** Makes the split of the catalog's categories known to the editors inside the page. */
export function provideCatalogCategories(split: ComputedRef<CatalogCategories>): void {
    provide(CATALOG_CATEGORIES, split)
}

/** The split of the catalog's categories, empty outside a catalog page. */
export function useCatalogCategories(): ComputedRef<CatalogCategories> {
    return inject(CATALOG_CATEGORIES, computed(() => NO_CATALOG))
}
