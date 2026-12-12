/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {computed, toValue, type MaybeRefOrGetter} from 'vue'
import {useRoute, useRouter} from 'vue-router'
import {useRouteQueryRef} from '@/composables/useRouteQueryRef'
import {withoutKey} from '@/util/record'
import type {CatalogSource} from '@/components/lending/catalogSource'

/** The orders the catalog offers: the partners' own (best match or nearest first) or by name. */
export type CatalogSort = 'best' | 'name'

/**
 * What the catalog is narrowed to, kept in the address so a link to "radios free on the 12th" can be
 * shared and the back button returns to the same catalog. The lending station goes under `partner`,
 * because `org` names the tab's own organisation on every organisation address. It and the filter to the
 * stations in the list are read only where the catalog holds several stations' gear.
 *
 * @param source the catalog narrowed, a catalog of partner stations where none is given
 */
export function useCatalogQuery(source?: MaybeRefOrGetter<CatalogSource>) {
    const dateFrom = useRouteQueryRef('from')
    const dateTo = useRouteQueryRef('to')
    const search = useRouteQueryRef('q')
    const partner = useRouteQueryRef('partner')
    const showsStations = () => !source || toValue(source).showsStations
    const station = computed<string>({
        get: () => (showsStations() ? partner.value : ''),
        set: value => { if (showsStations()) partner.value = value },
    })
    const sortRaw = useRouteQueryRef('sort', 'best')
    const inCartRaw = useRouteQueryRef('incart')
    const onlyInCart = computed<boolean>({
        get: () => showsStations() && inCartRaw.value === '1',
        set: value => { if (showsStations()) inCartRaw.value = value ? '1' : '' },
    })
    const sort = computed<CatalogSort>({
        get: () => (sortRaw.value === 'name' ? 'name' : 'best'),
        set: value => { sortRaw.value = value },
    })
    const route = useRoute()
    const router = useRouter()

    /**
     * Sets both days in one step. Two writes of one tick would each start from the address as it was
     * and the second would undo the first.
     */
    function setDays(from: string, to: string) {
        const others = withoutKey(withoutKey(route.query, 'from'), 'to')
        void router.replace({query: {...others, ...(from ? {from} : {}), ...(to ? {to} : {})}})
    }

    return {dateFrom, dateTo, search, station, sort, onlyInCart, setDays}
}
