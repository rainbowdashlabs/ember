/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {computed, onBeforeUnmount, ref, watch, type Ref} from 'vue'
import type {CartLineView, CartView, PublicEstimate} from '@/api/generated/schema'
import {getRentalEstimate, rentalTarget} from '@/api/publicRental'
import {quietWriter} from '@/util/browserDrafts'
import {describeFailure, type Failure, type Translate} from '@/util/failure'

/** What the estimate is asked for: the list's days and its lines with their numbers, or nothing for no estimate. */
function askedOf(list: CartView | null, ready: boolean): string {
    if (!ready || !list?.dateFrom) return ''
    const lines = list.lines.map(line => `${rentalTarget(line)}:${line.quantity}`).join(',')
    return `${list.dateFrom}|${list.dateTo ?? list.dateFrom}|${lines}`
}

/**
 * The public prices of a guest's list and its non-binding total, asked once the list and its days have been left
 * alone for a moment, since every question counts against the station's allowance. A list that cannot be asked
 * for has no estimate.
 *
 * @param stationUid the renting station
 * @param list       the guest's list
 * @param ready      whether the list holds lines and days that can be asked for
 * @param t          the translator that describes a failure
 */
export function useRentalEstimate(stationUid: Ref<string>, list: Ref<CartView | null>, ready: Ref<boolean>, t: Translate) {
    const estimate = ref<PublicEstimate | null>(null)
    const failure = ref<Failure | null>(null)
    const asked = computed(() => askedOf(list.value, ready.value))
    let latest = ''

    async function fetch() {
        const key = asked.value
        const current = list.value
        latest = key
        if (!key || !current?.dateFrom) return
        try {
            const read = await getRentalEstimate(stationUid.value, current.dateFrom, current.dateTo ?? current.dateFrom,
                current.lines.map(line => ({target: rentalTarget(line), quantity: line.quantity})))
            if (latest !== key) return
            estimate.value = read
            failure.value = null
        } catch (e) {
            if (latest !== key) return
            estimate.value = null
            failure.value = describeFailure(e, t)
        }
    }

    const writer = quietWriter(() => void fetch())
    watch(asked, key => {
        if (key) {
            writer.schedule()
            return
        }
        writer.cancel()
        latest = ''
        estimate.value = null
        failure.value = null
    }, {immediate: true})
    onBeforeUnmount(() => writer.cancel())

    /** The list's lines with the public price of each, where the estimate has one. */
    function priced(lines: readonly CartLineView[]): CartLineView[] {
        const prices = new Map((estimate.value?.lines ?? []).map(line => [line.target, line]))
        return lines.map(line => {
            const price = prices.get(rentalTarget(line))
            return price ? {...line, priceCents: price.priceCents, priceUnit: price.priceUnit, priceNote: price.priceNote} : line
        })
    }

    return {estimate, failure, priced}
}
