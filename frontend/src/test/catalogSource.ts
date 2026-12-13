/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {vi} from 'vitest'
import type {CartView, ProductList} from '@/api/generated/schema'
import {partnerCatalogSource, type CatalogCart, type CatalogSource} from '@/components/lending/catalogSource'

/** An empty list without days, as a station has it before anything was put in. */
export function emptyCartView(): CartView {
    return {dateFrom: null, dateTo: null, occasion: '', note: '', estimateCents: null, longestDays: null, depositCents: null, lines: []}
}

/** What a stub source is given in place of its calls and its list. */
export type StubCatalogOverrides = Partial<Omit<CatalogSource, 'cart'>> & {cart?: Partial<CatalogCart>}

/**
 * A catalog source for a test: the partner source's addresses, texts and capabilities, with every call a mock that
 * answers with nothing to show, together with the calls a test names. A part under test is given it as its
 * `source` instead of mocking the api modules:
 *
 * ```ts
 * const source = stubCatalogSource({getProductDays: vi.fn(async () => ({days: []}))})
 * mount(AvailabilityCalendar, {props: {source, ...}})
 * ```
 *
 * @param overrides the calls and fields the test sets
 */
export function stubCatalogSource(overrides: StubCatalogOverrides = {}): CatalogSource {
    const partner = partnerCatalogSource()
    const {cart, ...rest} = overrides
    return {
        ...partner,
        key: 'stub',
        listProducts: vi.fn(async (): Promise<ProductList> => ({products: [], emptyReason: null})),
        getProduct: vi.fn(async () => { throw new Error('no product stubbed') }),
        getProductDays: vi.fn(async () => ({days: []})),
        listProductDocuments: vi.fn(async () => []),
        listKindOffers: vi.fn(async () => ({offers: [], sets: [], emptyReason: null})),
        cart: {
            read: vi.fn(async () => emptyCartView()),
            add: vi.fn(async () => emptyCartView()),
            setQuantity: vi.fn(async () => emptyCartView()),
            remove: vi.fn(async () => emptyCartView()),
            setDetails: vi.fn(async () => emptyCartView()),
            check: vi.fn(async () => []),
            checkout: vi.fn(async () => ({outcome: {sent: [], failed: [], notesMissing: []}, loans: []})),
            ...cart,
        },
        ...rest,
    }
}
