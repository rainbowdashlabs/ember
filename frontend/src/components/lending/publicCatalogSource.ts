/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import type {CartLineCheck, CartView} from '@/api/generated/schema'
import {catalogEndpoints, type CatalogBases} from '@/api/lendingCatalogEndpoints'
import {RENTAL_AVAILABILITY_MAX_DAYS, rentalAvailability, rentalTarget, type RentalAvailability} from '@/api/publicRental'
import {isStorageAllowed} from '@/api/storage'
import {createDraftStore} from '@/util/browserDrafts'
import {shiftIsoDate, todayIsoDate} from '@/util/format'
import type {CatalogCart, CatalogListLabels, CatalogSource} from './catalogSource'
import {draftCatalogCart} from './draftCart'

/** Where the browser keeps the guest's lists, one per station, under the station's uid. */
export const RENTAL_LISTS_KEY = 'rental_lists'

/** The pages of a station's public rental. */
export const PUBLIC_RENTAL_ROUTES = {
    catalog: 'public-station-rental',
    product: 'public-station-rental-product',
    list: 'public-station-rental-list',
} as const

/** The names of the same pages inside a frame on another site, where every link stays in the frame. */
export const EMBED_RENTAL_ROUTES = {
    catalog: 'embed-station-rental',
    product: 'embed-station-rental-product',
    list: 'embed-station-rental-list',
} as const

/** The names of the catalog, a product and the list, either the full pages or the framed ones. */
export type RentalRouteNames = typeof PUBLIC_RENTAL_ROUTES | typeof EMBED_RENTAL_ROUTES

/** A guest's list of gear to rent. */
const PUBLIC_LIST_LABELS: CatalogListLabels = {
    add: 'publicRentalList.add',
    addPiece: 'publicRentalList.addPiece',
    inCart: 'publicRentalList.inCart',
    pieceInCart: 'publicRentalList.pieceInCart',
    setsInCartOne: 'publicRentalList.setsInCartOne',
    setsInCart: 'publicRentalList.setsInCart',
    stationInCart: 'publicRentalList.stationInCart',
    empty: 'publicRentalList.empty',
    remove: 'publicRentalList.remove',
    groupTitle: 'publicRentalList.groupTitle',
}

function publicBases(stationUid: string): CatalogBases {
    const base = `/public/station/${stationUid}/rental`
    return {
        products: `${base}/products`,
        product: (_stationId, inventoryId) => `${base}/products/${inventoryId}`,
        picture: (_stationId, pictureKey) => `${base}/pictures/${encodeURIComponent(pictureKey)}`,
    }
}

const DAY_MS = 24 * 60 * 60 * 1000

/** How long the browser keeps a list nobody touches. */
const LIST_LIFETIME_DAYS = 28

/** How long the browser keeps a list after its last day. */
const DAYS_KEPT_AFTER_LAST_DAY = 14

/** The browser keeps a list per station, at most this many, the ones touched last. */
const MAX_LISTS = 10

const lists = createDraftStore<{list: CartView}>({
    storageKey: RENTAL_LISTS_KEY,
    lifetimeMs: LIST_LIFETIME_DAYS * DAY_MS,
    maxDrafts: MAX_LISTS,
})

/**
 * The list the browser keeps for a station, or none where it keeps nothing, cannot read it, or the list's last day
 * lies more than two weeks back; such a list is forgotten.
 */
function keptList(stationUid: string, today: string): CartView | undefined {
    const list = lists.read(stationUid)?.list
    if (!list || !Array.isArray(list.lines)) return undefined
    const lastDay = list.dateTo ?? list.dateFrom
    if (lastDay && lastDay < shiftIsoDate(today, -DAYS_KEPT_AFTER_LAST_DAY)) {
        lists.clear(stationUid)
        return undefined
    }
    return list
}

function keepList(stationUid: string, list: CartView) {
    if (list.lines.length === 0 && !list.dateFrom) lists.clear(stationUid)
    else lists.save(stationUid, {list})
}

/** Whether the browser keeps the guest's list beyond the open page, which takes the visitor's consent. */
export function keepsLists(): boolean {
    return isStorageAllowed(RENTAL_LISTS_KEY)
}

/**
 * Whether a list's days are more than a rental may span: by default more than the availability can be asked for at
 * once, otherwise more than the given number of days.
 *
 * @param list        the list's days
 * @param longestDays the days a rental lasts at most
 */
export function windowTooLong(list: Pick<CartView, 'dateFrom' | 'dateTo'>, longestDays = RENTAL_AVAILABILITY_MAX_DAYS): boolean {
    if (!list.dateFrom || !list.dateTo) return false
    return list.dateTo > shiftIsoDate(list.dateFrom, longestDays - 1)
}

/**
 * How each line of a list stands over its days, from the public availability: free where its number fits every day,
 * otherwise short with the fewest any day allows. A day the station does not rent on allows none.
 */
export function checksOf(list: CartView, availability: RentalAvailability, from: string, to: string): CartLineCheck[] {
    const days: string[] = []
    for (let day = from; day <= to; day = shiftIsoDate(day, 1)) days.push(day)
    const byDay = new Map(availability.days.map(entry => [entry.day, entry]))
    return list.lines.map(line => {
        const target = rentalTarget(line)
        let free = line.quantity
        for (const day of days) {
            const entry = byDay.get(day)
            const fit = entry && !entry.closed ? entry.lines.find(candidate => candidate.target === target) : undefined
            free = Math.min(free, fit ? (fit.fits ? line.quantity : fit.upTo) : 0)
        }
        return {lineId: line.id, free, state: free >= line.quantity ? 'FREE' : 'SHORT'}
    })
}

/**
 * A guest's list, kept in the browser per station so it outlives a reload, and working without it where the
 * browser keeps nothing. Its check asks the public availability over the list's days, and checks nothing over days
 * too many to ask about at once, which the list page shows as too long instead.
 *
 * @param stationUid the station
 * @param held       the list as the open page still holds it, for a browser that keeps nothing, so the list
 *                   survives moving from page to page
 */
export function browserCart(stationUid: string, held?: CartView): CatalogCart {
    const initial = keptList(stationUid, todayIsoDate()) ?? held
    const cart = draftCatalogCart(stationUid, {initial, saved: list => keepList(stationUid, list)})
    const fetchAvailability = rentalAvailability(stationUid)
    return {
        ...cart,
        check: async () => {
            const list = await cart.read()
            if (!list.dateFrom || list.lines.length === 0 || windowTooLong(list)) return []
            const to = list.dateTo ?? list.dateFrom
            const asked = list.lines.map(line => ({target: rentalTarget(line), quantity: line.quantity}))
            return checksOf(list, await fetchAvailability(list.dateFrom, to, asked), list.dateFrom, to)
        },
        // TODO: send the list as a guest request once the public request route exists.
        checkout: () => Promise.reject(new Error('A guest request cannot be sent yet.')),
    }
}

/**
 * What a station rents out to the public: its public catalog with the public prices and capped numbers, and a
 * guest's list kept in the browser. Sets are left out, since a guest cannot ask for a set.
 *
 * @param stationUid the station
 * @param address    how the station's public pages name it, its slug or its uid
 * @param routeNames the pages its links lead to: the full public pages, or the framed ones inside an embed
 */
export function publicCatalogSource(
    stationUid: string,
    address: string,
    routeNames: RentalRouteNames = PUBLIC_RENTAL_ROUTES,
): CatalogSource {
    const endpoints = catalogEndpoints(publicBases(stationUid))
    return {
        ...endpoints,
        listProducts: async filter => {
            const list = await endpoints.listProducts(filter)
            return {...list, products: list.products.map(entry => ({...entry, product: {...entry.product, sets: []}}))}
        },
        getProduct: async (stationId, inventoryId, window) => {
            const detail = await endpoints.getProduct(stationId, inventoryId, window)
            return {...detail, product: {...detail.product, sets: []}}
        },
        key: `public-${stationUid}`,
        stationUid,
        cart: browserCart(stationUid),
        routes: {
            catalog: query => ({name: routeNames.catalog, params: {stationUid: address}, query}),
            product: (_stationId, inventoryId, query) => ({name: routeNames.product, params: {stationUid: address, inventoryId}, query}),
            cart: query => ({name: routeNames.list, params: {stationUid: address}, query}),
        },
        labels: {
            title: 'publicRental.title',
            subtitle: 'publicRental.subtitle',
            productSubtitle: 'publicRental.productSubtitle',
            cartTitle: 'publicRental.listTitle',
            cartSubtitle: 'publicRental.listSubtitle',
            cartButton: 'publicRental.listButton',
            nothingShared: 'publicRental.nothingOffered',
            list: PUBLIC_LIST_LABELS,
        },
        showsStations: false,
        showsDistance: false,
        showsPrices: true,
    }
}
