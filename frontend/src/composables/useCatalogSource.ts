/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {computed, inject, provide, shallowRef, watch, type ComputedRef, type InjectionKey} from 'vue'
import {StationPermission} from '@/api/generated/schema'
import {mergedCatalogSource, ownCatalogSource, partnerCatalogSource, type CatalogSource} from '@/components/lending/catalogSource'
import {useSession} from '@/composables/useSession'
import {useHeldLists} from '@/composables/useCatalogCart'
import {usePublicStationAddress} from '@/composables/usePublicStationAddress'
import {browserCart, EMBED_RENTAL_ROUTES, PUBLIC_RENTAL_ROUTES, publicCatalogSource, type RentalRouteNames} from '@/components/lending/publicCatalogSource'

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

/** Which catalog a page shows: what partner stations lend, or the station's own gear for its members. */
export type CatalogPage = 'partners' | 'own'

/**
 * Hands the catalog of a page to the parts below it.
 *
 * <p>The members' pages read the station's own gear. The partner pages read what partner stations lend; a lending
 * manager, who may borrow from the station as well, sees the station's own gear there beside it, and the list then
 * holds the lines of both, grouped by station.
 *
 * @param page which catalog the page shows
 */
export function provideCatalogSource(page: CatalogPage): ComputedRef<CatalogSource> {
    const {sessionInfo, hasPermission} = useSession()
    const source = computed(() => {
        const stationUid = sessionInfo.value?.stationId ?? ''
        if (page === 'own') return ownCatalogSource(stationUid)
        const partners = partnerCatalogSource()
        if (!stationUid || !hasPermission(StationPermission.INVENTORY_LENDING_MANAGER)) return partners
        return mergedCatalogSource(partners, ownCatalogSource(stationUid))
    })
    provide(CATALOG_SOURCE, source)
    return source
}

/**
 * Hands a station's public rental to the parts of a public page below it: the station of the page's address, its
 * catalog read without a session, and the guest's list kept in the browser. Where the browser keeps nothing, the
 * list the open page already holds carries over to the next page, so it lasts as long as the visit.
 */
export function providePublicCatalogSource(): ComputedRef<CatalogSource> {
    const {stationAddress} = usePublicStationAddress()
    return provideRentalSource(() => stationAddress.value, PUBLIC_RENTAL_ROUTES)
}

/**
 * Hands a station's public rental to a page shown inside a frame on another site. The frame names the station by its
 * uid, and every link of the catalog stays inside the frame; the guest's list is kept as on the full pages.
 */
export function provideEmbedCatalogSource(): ComputedRef<CatalogSource> {
    const {stationUid} = usePublicStationAddress()
    return provideRentalSource(() => stationUid.value, EMBED_RENTAL_ROUTES)
}

/**
 * The rental of the page's station, built once per station and address, outside any tracking, so a change of the list
 * never builds the source anew. The guest's list starts from what the browser kept, otherwise from the list the open
 * pages hold.
 *
 * @param address    how the pages name the station
 * @param routeNames the pages the catalog's links lead to
 */
function provideRentalSource(address: () => string, routeNames: RentalRouteNames): ComputedRef<CatalogSource> {
    const {stationUid} = usePublicStationAddress()
    const held = useHeldLists()

    function build(): CatalogSource {
        const rental = publicCatalogSource(stationUid.value, address(), routeNames)
        return {...rental, cart: browserCart(stationUid.value, held.value[rental.key])}
    }

    const built = shallowRef(build())
    watch([stationUid, address], () => { built.value = build() })
    const source = computed(() => built.value)
    provide(CATALOG_SOURCE, source)
    return source
}
