/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {computed, provide, ref, watch} from 'vue'
import type {ProductSummary} from '@/api/generated/schema'
import type {CatalogSource} from '@/components/lending/catalogSource'
import {useAsyncLoader} from '@/composables/useAsyncLoader'
import {useCatalogCart} from '@/composables/useCatalogCart'
import {CATALOG_SOURCE} from '@/composables/useCatalogSource'

/**
 * A loan a manager puts together in a dialog: the days and the occasion, the products of the catalog it draws on,
 * read again for the days chosen, and the list the add-to-cart parts below fill. The catalog is handed to those
 * parts, so they put their lines in this list and nowhere else.
 *
 * @param source         the catalog the gear comes from, with a list held only in the dialog
 * @param startProduct   the product the dialog opens on, where it opens from one
 * @param alsoLoad       more to read with the products, such as the members to pick from
 */
export function useLoanDraft(source: CatalogSource, startProduct?: number, alsoLoad?: () => Promise<void>) {
    provide(CATALOG_SOURCE, computed(() => source))
    const cart = useCatalogCart(source)
    const product = ref(startProduct != null ? String(startProduct) : '')
    const dateFrom = ref('')
    const dateTo = ref('')
    const occasion = ref('')
    const products = ref<ProductSummary[]>([])
    const window = computed(() => dateFrom.value ? {from: dateFrom.value, to: dateTo.value || dateFrom.value} : {})

    const {loading, failure, reload} = useAsyncLoader(async (isCurrent) => {
        const [list] = await Promise.all([source.listProducts(window.value), cart.load(), alsoLoad?.()])
        if (isCurrent()) products.value = list.products
    })

    watch(window, () => { void reload() })

    const hasDaysAndLines = computed(() => !!dateFrom.value && cart.lines.value.length > 0)

    return {cart, product, dateFrom, dateTo, occasion, products, window, loading, failure, hasDaysAndLines}
}
