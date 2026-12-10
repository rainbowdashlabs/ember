/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {computed, toValue, type MaybeRefOrGetter, type Ref} from 'vue'
import type {CartDetails, CartLineView, CartView, NewCartLine} from '@/api/generated/schema'
import {answersOfAny, mergedCartView, servingSource, type CatalogCart, type CatalogSource, type CatalogSources} from '@/components/lending/catalogSource'

/** What the cart holds of one product: its lines and how many pieces they ask for together. */
export interface CartProductShare {
    lines: CartLineView[]
    quantity: number
}

function productKey(stationId: string, inventoryId: number): string {
    return `${stationId}:${inventoryId}`
}

/** The lists the open pages hold, by the key of the catalog they belong to, as the last read or change left them. */
export function useHeldLists(): Ref<Record<string, CartView>> {
    return useState<Record<string, CartView>>('useCatalogCart', () => ({}))
}

/**
 * The list of a catalog source, shared by its catalog, its product pages and its list page, so a line put in on
 * one shows on the others and the sidebar count follows. Each source keeps a list of its own. A merged source keeps
 * none: it shows the lists of its parts as one and changes each line in the list of the part serving its station, so
 * a part's own pages and the merged ones always show the same lines. A change reaching several parts holds where one
 * of them fails and fails only where all do. Every change answers with the whole list.
 *
 * @param source the catalog the list belongs to
 */
export function useCatalogCart(source: MaybeRefOrGetter<CatalogSource>) {
    const carts = useHeldLists()
    const parts = (): CatalogSources => toValue(source).parts ?? [toValue(source)]
    const cart = computed(() => mergedCartView(parts().map(part => carts.value[part.key])))

    function current(): CartView {
        return cart.value ?? {dateFrom: null, dateTo: null, occasion: '', note: '', estimateCents: null, lines: []}
    }

    async function applyTo(part: CatalogSource, change: (list: CatalogCart) => Promise<CartView>): Promise<void> {
        const next = await change(part.cart)
        carts.value = {...carts.value, [part.key]: next}
    }

    async function apply(part: CatalogSource, change: (list: CatalogCart) => Promise<CartView>): Promise<CartView> {
        await applyTo(part, change)
        return current()
    }

    async function applyToEach(chosen: readonly CatalogSource[], change: (list: CatalogCart) => Promise<CartView>): Promise<CartView> {
        await answersOfAny(chosen.map(part => applyTo(part, change)))
        return current()
    }

    const applyToAll = (change: (list: CatalogCart) => Promise<CartView>) => applyToEach(parts(), change)

    /** The part holding a line, by the station the line asks. */
    function holding(lineId: number): CatalogSource {
        const line = cart.value?.lines.find(entry => entry.id === lineId)
        return servingSource(parts(), line?.stationId ?? '')
    }

    /**
     * Reads the list where it was not read yet. For the badges of the catalog and the product pages,
     * which show without them where the list cannot be read; the list page reads it with load.
     */
    function ensureLoaded(): void {
        const unread = parts().filter(part => !carts.value[part.key])
        if (unread.length === 0) return
        applyToEach(unread, list => list.read()).catch(() => {})
    }

    function load(): Promise<CartView> {
        return applyToAll(list => list.read())
    }

    const lines = computed(() => cart.value?.lines ?? [])
    const stations = computed(() => new Set(lines.value.map(line => line.stationId)))
    const byProduct = computed(() => {
        const shares = new Map<string, CartProductShare>()
        for (const line of lines.value) {
            const key = productKey(line.stationId, line.inventoryId)
            const share = shares.get(key) ?? {lines: [], quantity: 0}
            share.lines.push(line)
            share.quantity += line.quantity
            shares.set(key, share)
        }
        return shares
    })

    /** What the list holds of a product, or nothing. */
    function shareOf(stationId: string, inventoryId: number): CartProductShare | undefined {
        return byProduct.value.get(productKey(stationId, inventoryId))
    }

    return {
        cart,
        lines,
        stations,
        shareOf,
        load,
        ensureLoaded,
        add: (line: NewCartLine) => apply(servingSource(parts(), line.lendingStationUid ?? ''), list => list.add(line)),
        setQuantity: (lineId: number, quantity: number) => apply(holding(lineId), list => list.setQuantity(lineId, quantity)),
        remove: (lineId: number) => apply(holding(lineId), list => list.remove(lineId)),
        setDetails: (details: CartDetails) => applyToAll(list => list.setDetails(details)),
        /** Reads the list again after a change made elsewhere, such as sending. */
        reload: load,
    }
}
