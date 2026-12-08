/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {computed, inject, provide, type ComputedRef, type InjectionKey} from 'vue'

const CATALOG_ID: InjectionKey<ComputedRef<number | null>> = Symbol('quizCatalogId')

/**
 * Makes the catalog a page shows known to the question editors inside it, so their AI suggestions can take the
 * catalog's context and difficulty along without every level in between passing it on.
 */
export function provideQuizCatalog(catalogId: ComputedRef<number | null>): void {
    provide(CATALOG_ID, catalogId)
}

/** The catalog the surrounding page shows, or null outside a catalog. */
export function useQuizCatalog(): ComputedRef<number | null> {
    return inject(CATALOG_ID, computed(() => null))
}
