/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {computed, inject, provide, type ComputedRef, type InjectionKey} from 'vue'
import type {DifficultyRange} from '@/api/generated/schema'
import {NO_DIFFICULTY} from './difficultyRange'

const CATALOG_ID: InjectionKey<ComputedRef<number | null>> = Symbol('quizCatalogId')
const CATALOG_DIFFICULTY: InjectionKey<ComputedRef<DifficultyRange>> = Symbol('quizCatalogDifficulty')

/**
 * Makes the catalog a page shows known to the question editors inside it, so their AI suggestions can take the
 * catalog's context and difficulty along without every level in between passing it on.
 */
export function provideQuizCatalog(catalogId: ComputedRef<number | null>, difficulty?: ComputedRef<DifficultyRange>): void {
    provide(CATALOG_ID, catalogId)
    provide(CATALOG_DIFFICULTY, difficulty ?? computed(() => NO_DIFFICULTY))
}

/** The difficulty range of the catalog the surrounding page shows, open when it has none or there is no catalog. */
export function useQuizCatalogDifficulty(): ComputedRef<DifficultyRange> {
    return inject(CATALOG_DIFFICULTY, computed(() => NO_DIFFICULTY))
}

/** The catalog the surrounding page shows, or null outside a catalog. */
export function useQuizCatalog(): ComputedRef<number | null> {
    return inject(CATALOG_ID, computed(() => null))
}
