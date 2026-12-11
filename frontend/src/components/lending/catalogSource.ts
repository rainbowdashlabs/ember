/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {isAxiosError} from 'axios'
import type {LocationQuery, RouteLocationRaw} from 'vue-router'
import {listKindOffers} from '@/api/lending'
import {ownOffers} from '@/api/equipment'
import {pictureUrl as ownPictureUrl} from '@/api/inventoryPictures'
import * as carts from '@/api/lendingCart'
import {catalogEndpoints, OWN_CATALOG, PARTNER_CATALOG, type CatalogEndpoints, type CatalogFilter, type CatalogWindow} from '@/api/lendingCatalogEndpoints'
import type {
    CartDetails,
    CartLineCheck,
    CartView,
    CheckoutView,
    KindOffers,
    NewCartLine,
    OwnLoanView,
    ProductList,
} from '@/api/generated/schema'
import * as own from '@/api/lendingOwn'
import {OWN_LENDING_ROUTES} from '@/composables/useInventoryRoutes'

/**
 * The list a borrower collects gear in before asking for it. Every change answers with the whole list.
 *
 * <p>The list of a merged source is the exception: putting a line in, changing one and removing one answer with
 * the list of the part changed only. Pages change lists through {@code useCatalogCart}, which shows the parts'
 * lists as one.
 */
export interface CatalogCart {
    read(): Promise<CartView>
    /** Puts gear in the list; the same count adds up, the same piece stays one. */
    add(line: NewCartLine): Promise<CartView>
    setQuantity(lineId: number, quantity: number): Promise<CartView>
    remove(lineId: number): Promise<CartView>
    /** Sets the days, the occasion and the note the list asks with. */
    setDetails(details: CartDetails): Promise<CartView>
    /** What of the list is free on its days. */
    check(): Promise<CartLineCheck[]>
    /** Sends the list: as one request per partner station, or as a loan of the member's own station. */
    checkout(): Promise<CatalogCheckout>
}

/**
 * What sending a list did: the requests to partner stations with what could not be sent, and the loans of the own
 * station it became.
 */
export interface CatalogCheckout {
    outcome: CheckoutView
    loans: OwnLoanView[]
}

/** Nothing sent to any partner station, for a list that became a loan of the own station. */
function noRequests(): CheckoutView {
    return {sent: [], failed: [], notesMissing: []}
}

/** Where the pages of a catalog are, each carrying the catalog's days and filters along in the query. */
export interface CatalogRoutes {
    catalog(query?: LocationQuery): RouteLocationRaw
    product(stationId: string, inventoryId: number, query?: LocationQuery): RouteLocationRaw
    cart(query?: LocationQuery): RouteLocationRaw
}

/** The translation keys of the texts that read differently depending on who borrows from the catalog. */
export interface CatalogLabels {
    title: string
    subtitle: string
    productSubtitle: string
    cartTitle: string
    cartSubtitle: string
    /** The button leading to the list, with its number of lines. */
    cartButton: string
    /** Shown when nothing at all is offered to the reader. */
    nothingShared: string
    /** What putting gear in the list and holding it there are called. */
    list: CatalogListLabels
}

/** The texts of a catalog's list where the catalog and the product page show it, as i18n keys. */
export interface CatalogListLabels {
    add: string
    /** The add button's accessible name for one piece, with `{name}`. */
    addPiece: string
    /** How many of a row the list holds, with `{count}`. */
    inCart: string
    pieceInCart: string
    setsInCartOne: string
    setsInCart: string
    /** On a product of a station the list already asks something of. */
    stationInCart: string
    /** The list page while the list is empty. */
    empty: string
    /** A line's remove button, with `{name}`. */
    remove: string
    /** The heading above the lines the list asks of one station. */
    groupTitle: string
}

/** The list of a station asking its partners. */
const PARTNER_LIST_LABELS: CatalogListLabels = {
    add: 'lendingCart.add',
    addPiece: 'lendingCart.addPiece',
    inCart: 'lendingCart.inCart',
    pieceInCart: 'lendingCart.pieceInCart',
    setsInCartOne: 'lendingCart.setsInCartOne',
    setsInCart: 'lendingCart.setsInCart',
    stationInCart: 'lendingCart.stationInCart',
    empty: 'lendingCartPage.empty',
    remove: 'lendingCartPage.remove',
    groupTitle: 'lendingCartPage.requestTo',
}

/** A member's own list of the station's gear. */
const OWN_LIST_LABELS: CatalogListLabels = {
    add: 'lendingOwnList.add',
    addPiece: 'lendingOwnList.addPiece',
    inCart: 'lendingOwnList.inCart',
    pieceInCart: 'lendingOwnList.pieceInCart',
    setsInCartOne: 'lendingOwnList.setsInCartOne',
    setsInCart: 'lendingOwnList.setsInCart',
    stationInCart: 'lendingOwnList.stationInCart',
    empty: 'lendingOwnList.empty',
    remove: 'lendingOwnList.remove',
    groupTitle: 'lendingOwnList.groupTitle',
}

/** One source or more, the first leading. */
export type CatalogSources = readonly [CatalogSource, ...CatalogSource[]]

/**
 * Where the gear a catalog shows comes from, and where what is picked from it goes. The catalog, the product page,
 * its calendar and the list are the same for every borrower; the source carries what differs: the calls, the list,
 * the addresses, the texts and what the pages show.
 *
 * <p>Every call names the station a product belongs to, because a catalog of partner stations reaches many. A source
 * of one station's own gear serves that station whatever is named.
 */
export interface CatalogSource extends CatalogEndpoints {
    /** Distinguishes sources, so each keeps a list of its own. */
    key: string
    /** The one station whose gear the source offers, or null where it offers several stations' gear. */
    stationUid: string | null
    /** What is free per kind and as whole sets over some days, today's when none are given; missing where nothing asks. */
    listKindOffers?: (window?: CatalogWindow) => Promise<KindOffers>
    cart: CatalogCart
    routes: CatalogRoutes
    labels: CatalogLabels
    /** Whether products come from several stations, which the pages then name and filter by. */
    showsStations: boolean
    /** Whether the distance to the lending station is shown. */
    showsDistance: boolean
    /** Whether the products carry prices. */
    showsPrices: boolean
    /** The sources a merged source shows as one, each keeping its own list; missing for a source of its own. */
    parts?: CatalogSources
}

/** The page names of the station's catalog of partner gear. */
const PARTNER_PAGES = {
    catalog: 'inventory-lending-catalog',
    product: 'inventory-lending-product',
    cart: 'inventory-lending-cart',
} as const

/** What partner stations lend to this station, collected in the station's request list. */
export function partnerCatalogSource(): CatalogSource {
    return {
        ...catalogEndpoints(PARTNER_CATALOG),
        key: 'partners',
        stationUid: null,
        listKindOffers: window => listKindOffers(window),
        cart: {
            read: () => carts.getCart(),
            add: line => carts.addCartLine(line),
            setQuantity: (lineId, quantity) => carts.setCartQuantity(lineId, quantity),
            remove: lineId => carts.removeCartLine(lineId),
            setDetails: details => carts.setCartDetails(details),
            check: () => carts.checkCart(),
            checkout: async () => ({outcome: await carts.checkoutCart(), loans: []}),
        },
        routes: {
            catalog: query => ({name: PARTNER_PAGES.catalog, query}),
            product: (stationId, inventoryId, query) => ({name: PARTNER_PAGES.product, params: {stationId, inventoryId}, query}),
            cart: query => ({name: PARTNER_PAGES.cart, query}),
        },
        labels: {
            title: 'pages.inventory-lending-catalog.title',
            subtitle: 'pages.inventory-lending-catalog.subtitle',
            productSubtitle: 'pages.inventory-lending-product.subtitle',
            cartTitle: 'pages.inventory-lending-cart.title',
            cartSubtitle: 'pages.inventory-lending-cart.subtitle',
            cartButton: 'lendingCatalog.cart',
            nothingShared: 'lending.nothingShared',
            list: PARTNER_LIST_LABELS,
        },
        showsStations: true,
        showsDistance: true,
        showsPrices: false,
    }
}

/**
 * What the station lends its own members, with the members' prices, collected in the member's own list. Sending the
 * list makes it a loan of the station, which the member follows on their loans page.
 *
 * @param stationUid the member's own station
 */
export function ownCatalogSource(stationUid: string): CatalogSource {
    return {
        ...catalogEndpoints(OWN_CATALOG),
        key: 'own',
        stationUid,
        cart: {
            read: () => own.getOwnCart(),
            add: line => own.addOwnCartLine(line),
            setQuantity: (lineId, quantity) => own.setOwnCartQuantity(lineId, quantity),
            remove: lineId => own.removeOwnCartLine(lineId),
            setDetails: details => own.setOwnCartDetails(details),
            check: () => own.checkOwnCart(),
            checkout: async () => ({outcome: noRequests(), loans: [await own.checkoutOwnCart()]}),
        },
        routes: {
            catalog: query => ({name: OWN_LENDING_ROUTES.lendingOwn, query}),
            product: (_stationId, inventoryId, query) => ({name: OWN_LENDING_ROUTES.lendingOwnProduct, params: {inventoryId}, query}),
            cart: query => ({name: OWN_LENDING_ROUTES.lendingOwnCart, query}),
        },
        labels: {
            title: 'pages.inventory-lending-own.title',
            subtitle: 'pages.inventory-lending-own.subtitle',
            productSubtitle: 'pages.inventory-lending-own-product.subtitle',
            cartTitle: 'pages.inventory-lending-own-cart.title',
            cartSubtitle: 'pages.inventory-lending-own-cart.subtitle',
            cartButton: 'lendingOwn.cartButton',
            nothingShared: 'lendingOwn.nothingShared',
            list: OWN_LIST_LABELS,
        },
        showsStations: false,
        showsDistance: false,
        showsPrices: true,
    }
}

/**
 * The station's own gear free on one date of an appointment, for the page that collects the appointment's
 * equipment. Only the offers and their photos are read from it there; the list, the pages and the product
 * calls stay the partners', since picking own gear reserves it at once rather than collecting it in a list.
 *
 * @param eventId the appointment
 * @param date    the date
 */
export function ownStockForAppointment(eventId: number, date: string): CatalogSource {
    return {
        ...partnerCatalogSource(),
        key: `own-appointment-${eventId}-${date}`,
        listKindOffers: () => ownOffers(eventId, date),
        pictureUrl: (_stationId, pictureKey, size) => ownPictureUrl(pictureKey, size),
        showsStations: false,
        showsDistance: false,
    }
}

/**
 * The lists of several sources as one: the lines of all of them, the days, the occasion and the note taken from the
 * first list there is. Null where none of them is known.
 */
export function mergedCartView(views: readonly (CartView | null | undefined)[]): CartView | null {
    const [lead, ...rest] = views.filter((view): view is CartView => view != null)
    return lead ? joinedCarts(lead, ...rest) : null
}

/**
 * Lists joined into one, the days, the occasion and the note taken from the first. The estimate adds up those of the
 * lists that have one, and there is none where no list has one. The longest the joined list may last is the shortest
 * bound of those that have one.
 */
function joinedCarts(lead: CartView, ...rest: CartView[]): CartView {
    const views = [lead, ...rest]
    const estimates = views.flatMap(view => view.estimateCents == null ? [] : [view.estimateCents])
    const bounds = views.flatMap(view => view.longestDays == null ? [] : [view.longestDays])
    return {
        ...lead,
        lines: views.flatMap(view => view.lines),
        estimateCents: estimates.length === 0 ? null : estimates.reduce((sum, cents) => sum + cents, 0),
        longestDays: bounds.length === 0 ? null : Math.min(...bounds),
    }
}

/**
 * The source among several that serves a station: the one offering that station's gear alone, otherwise the one
 * offering several stations' gear, otherwise the first.
 *
 * @param sources   the sources to choose from, at least one
 * @param stationId the station a product or a line belongs to
 */
export function servingSource(sources: CatalogSources, stationId: string): CatalogSource {
    return sources.find(source => source.stationUid === stationId)
        ?? sources.find(source => source.stationUid === null)
        ?? sources[0]
}

/** Why empty answers are empty: the first reason any gives. */
function firstEmptyReason(answers: {emptyReason: ProductList['emptyReason']}[]): ProductList['emptyReason'] {
    return answers.find(answer => answer.emptyReason)?.emptyReason ?? null
}

/** The kind offers of several sources as one answer. */
function mergedKindOffers(answers: KindOffers[]): KindOffers {
    const offers = answers.flatMap(answer => answer.offers)
    const sets = answers.flatMap(answer => answer.sets)
    const empty = offers.length === 0 && sets.length === 0
    return {offers, sets, emptyReason: empty ? firstEmptyReason(answers) : null}
}

/**
 * The answers of every source that answered, or the first failure where none did. One source failing, such as the
 * station's own catalog refusing a reader, leaves what the others offer in place.
 */
export async function answersOfAny<T>(calls: readonly Promise<T>[]): Promise<[T, ...T[]]> {
    const settled = await Promise.allSettled(calls)
    const answers = settled.flatMap(result => result.status === 'fulfilled' ? [result.value] : [])
    if (answers.length === 0) throw settled.find(result => result.status === 'rejected')?.reason ?? new Error('Nothing was asked')
    return answers as [T, ...T[]]
}

/** Whether a list refused a change because it holds no line of that id, which is answered with a 404. */
function holdsNoSuchLine(e: unknown): boolean {
    return isAxiosError(e) && e.response?.status === 404
}

/** The lending stations a list asks, by name, which a failed sending of that list names. */
function stationNamesOf(view: CartView | null): string[] {
    return [...new Set(view?.lines.map(line => line.stationName) ?? [])]
}

/**
 * Sends the lists of several sources and reports what came of all of them. A list that could not be sent at all
 * counts its stations as failed, beside what the others sent; only where every list failed does the failure stand.
 */
async function checkoutAll(sources: CatalogSources): Promise<CatalogCheckout> {
    const before = await Promise.allSettled(sources.map(source => source.cart.read()))
    const settled = await Promise.allSettled(sources.map(source => source.cart.checkout()))
    const rejected = settled.find(result => result.status === 'rejected')
    if (rejected && settled.every(result => result.status === 'rejected')) throw rejected.reason
    const outcome = noRequests()
    const loans: OwnLoanView[] = []
    settled.forEach((result, index) => {
        if (result.status === 'fulfilled') {
            outcome.sent.push(...result.value.outcome.sent)
            outcome.failed.push(...result.value.outcome.failed)
            outcome.notesMissing.push(...result.value.outcome.notesMissing)
            loans.push(...result.value.loans)
            return
        }
        const read = before[index]
        outcome.failed.push(...stationNamesOf(read?.status === 'fulfilled' ? read.value : null))
    })
    return {outcome, loans}
}

/**
 * Two sources shown as one catalog: the tiles of both in one list, each product, photo, document and line served by
 * the source it came from, and one list holding the lines of both, which the list page groups by station.
 *
 * <p>A product or a line belongs to the source {@link servingSource} picks for its station. The addresses and texts
 * are the first source's. The merged source keeps no list of its own: each part keeps its list. Pages change the
 * lists through {@code useCatalogCart}, which routes each line to its part by station and shows the parts' lists as
 * one. The merged list calls themselves only delegate: reading and setting the details reach every part and answer
 * with their lists joined, putting a line in reaches the part serving its station, and a change to a line, named
 * by its id alone, reaches the first part that takes it; each of these answers with the list of the part changed.
 *
 * @param first  the source whose pages, texts and list details lead
 * @param second the source shown beside it
 */
export function mergedCatalogSource(first: CatalogSource, second: CatalogSource): CatalogSource {
    const sources: CatalogSources = [first, second]
    const serving = (stationId: string) => servingSource(sources, stationId)

    async function changeAll(change: (cart: CatalogCart) => Promise<CartView>): Promise<CartView> {
        const [lead, ...rest] = await answersOfAny(sources.map(source => change(source.cart)))
        return joinedCarts(lead, ...rest)
    }

    async function firstTaking(change: (cart: CatalogCart) => Promise<CartView>): Promise<CartView> {
        try {
            return await change(first.cart)
        } catch (e) {
            if (!holdsNoSuchLine(e)) throw e
            return change(second.cart)
        }
    }

    async function listProducts(filter?: CatalogFilter): Promise<ProductList> {
        const answers = await answersOfAny(sources.map(source => source.listProducts(filter)))
        const products = answers.flatMap(answer => answer.products)
        return {products, emptyReason: products.length > 0 ? null : firstEmptyReason(answers)}
    }

    const asking = sources.flatMap(source => source.listKindOffers ? [source.listKindOffers] : [])
    return {
        key: `${first.key}+${second.key}`,
        stationUid: null,
        parts: sources,
        listProducts,
        getProduct: (stationId, inventoryId, window) => serving(stationId).getProduct(stationId, inventoryId, window),
        getProductDays: (stationId, inventoryId, month, itemId) => serving(stationId).getProductDays(stationId, inventoryId, month, itemId),
        listProductDocuments: (stationId, inventoryId) => serving(stationId).listProductDocuments(stationId, inventoryId),
        productDocumentUrl: (stationId, inventoryId, documentId) => serving(stationId).productDocumentUrl(stationId, inventoryId, documentId),
        pictureUrl: (stationId, pictureKey, size) => serving(stationId).pictureUrl(stationId, pictureKey, size),
        listKindOffers: asking.length === 0 ? undefined
            : async window => mergedKindOffers(await answersOfAny(asking.map(offers => offers(window)))),
        cart: {
            read: () => changeAll(cart => cart.read()),
            add: line => serving(line.lendingStationUid ?? '').cart.add(line),
            setQuantity: (lineId, quantity) => firstTaking(cart => cart.setQuantity(lineId, quantity)),
            remove: lineId => firstTaking(cart => cart.remove(lineId)),
            setDetails: details => changeAll(cart => cart.setDetails(details)),
            check: async () => (await answersOfAny(sources.map(source => source.cart.check()))).flat(),
            checkout: () => checkoutAll(sources),
        },
        routes: first.routes,
        labels: first.labels,
        showsStations: sources.some(source => source.showsStations),
        showsDistance: sources.some(source => source.showsDistance),
        showsPrices: sources.some(source => source.showsPrices),
    }
}
