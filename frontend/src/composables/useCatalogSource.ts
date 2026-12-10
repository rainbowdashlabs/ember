/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {computed, inject, provide, type ComputedRef, type InjectionKey} from 'vue'
import {partnerCatalogSource, type CatalogSource} from '@/components/lending/catalogSource'

/** The source the catalog parts below a page or a dialog read. */
export const CATALOG_SOURCE: InjectionKey<ComputedRef<CatalogSource>> = Symbol('catalogSource')

/**
 * Where the gear of a catalog page, a product page or a list comes from, handed to every catalog part below.
 *
 * <p>A part given a source of its own, such as a dialog that lends from the station's own stock, uses that one;
 * otherwise it uses the one of the page or dialog above it. A page that names none reads what partner stations lend,
 * the only catalog of the station pages so far.
 *
 * @param explicit the source a part was given, which wins over the one above it
 */
export function useCatalogSource(explicit?: () => CatalogSource | undefined): ComputedRef<CatalogSource> {
    const standing = inject(CATALOG_SOURCE, null) ?? computed(partnerCatalogSource)
    const source = computed(() => explicit?.() ?? standing.value)
    provide(CATALOG_SOURCE, source)
    return source
}
