/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import type {LendingTerms, PriceUnit, TermsChange} from '@/api/generated/schema'
import {centsIn, PRICE_UNITS, priceField} from '@/components/lending/linePrice'
import {centsOf} from '@/util/price'

/** A number as a field holds it while it is typed: a number, the typed text, or nothing. */
type TypedNumber = number | string | undefined

/**
 * The terms of a row as they are typed: a price in euros per unit, a note, the maximum per request and the longest a
 * loan of the row may last.
 */
export interface TermsDraft {
    euros: Record<PriceUnit, TypedNumber>
    note: string
    maxPerRequest: TypedNumber
    longestDays: TypedNumber
}

function eurosOf(cents: number | null): TypedNumber {
    return cents != null ? cents / 100 : undefined
}

/** The draft a row's terms start from: what is stored, or nothing. */
export function draftOf(terms: LendingTerms | undefined): TermsDraft {
    const euros = Object.fromEntries(PRICE_UNITS.map(unit => [unit, eurosOf(centsIn(terms?.price, unit))])) as Record<PriceUnit, TypedNumber>
    return {
        euros,
        note: terms?.price.note ?? '',
        maxPerRequest: terms?.maxPerRequest ?? undefined,
        longestDays: terms?.longestDays ?? undefined,
    }
}

function wholeNumberOf(value: TypedNumber): number | null {
    if (value === undefined || value === '') return null
    const number = Number(value)
    return Number.isFinite(number) ? Math.trunc(number) : null
}

/** The cents typed for each unit, as the station takes them: an empty field is no price in that unit. */
export function pricesOf(draft: TermsDraft): Pick<TermsChange, 'dayCents' | 'weekendCents' | 'weekCents' | 'rentalCents'> {
    return Object.fromEntries(PRICE_UNITS.map(unit => [priceField(unit), centsOf(draft.euros[unit])]))
}

/** Whether at least one price is typed. */
export function anyPrice(draft: TermsDraft): boolean {
    return PRICE_UNITS.some(unit => centsOf(draft.euros[unit]) !== null)
}

/** What a draft writes: empty fields as nothing, so a draft with nothing at all removes the row. */
export function changeOf(draft: TermsDraft): TermsChange {
    return {
        ...pricesOf(draft),
        priceNote: draft.note.trim() || null,
        maxPerRequest: wholeNumberOf(draft.maxPerRequest),
        longestDays: wholeNumberOf(draft.longestDays),
    }
}
