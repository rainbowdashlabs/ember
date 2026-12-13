/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {PriceUnit, type LendingTerms, type TermsChange} from '@/api/generated/schema'
import {centsIn, PRICE_UNITS, priceField} from '@/components/lending/linePrice'
import {centsOf} from '@/util/price'

/** A number as a field holds it while it is typed: a number, the typed text, or nothing. */
type TypedNumber = number | string | undefined

/** How a loan is priced: by its length, per day, weekend and week, or flat for the whole loan. Never both. */
export type Pricing = 'LENGTH' | 'FLAT'

/** The units a pricing asks for. */
export function unitsOf(pricing: Pricing): readonly PriceUnit[] {
    return pricing === 'FLAT' ? [PriceUnit.PER_RENTAL] : PRICE_UNITS.filter(unit => unit !== PriceUnit.PER_RENTAL)
}

/**
 * The terms of a row as they are typed: how the row is priced, a price in euros per unit, a note, the maximum per
 * request, the longest a loan of the row may last and the deposit one piece asks.
 */
export interface TermsDraft {
    pricing: Pricing
    euros: Record<PriceUnit, TypedNumber>
    note: string
    maxPerRequest: TypedNumber
    longestDays: TypedNumber
    /** The deposit one piece asks, in euros. */
    deposit: TypedNumber
}

function eurosOf(cents: number | null): TypedNumber {
    return cents != null ? cents / 100 : undefined
}

/** The draft a row's terms start from: what is stored, or nothing. */
export function draftOf(terms: LendingTerms | undefined): TermsDraft {
    const euros = Object.fromEntries(PRICE_UNITS.map(unit => [unit, eurosOf(centsIn(terms?.price, unit))])) as Record<PriceUnit, TypedNumber>
    const flat = centsIn(terms?.price, PriceUnit.PER_RENTAL) != null
    return {
        pricing: flat ? 'FLAT' : 'LENGTH',
        euros,
        note: terms?.price.note ?? '',
        maxPerRequest: terms?.maxPerRequest ?? undefined,
        longestDays: terms?.longestDays ?? undefined,
        deposit: eurosOf(terms?.depositCents ?? null),
    }
}

function wholeNumberOf(value: TypedNumber): number | null {
    if (value === undefined || value === '') return null
    const number = Number(value)
    return Number.isFinite(number) ? Math.trunc(number) : null
}

/**
 * The cents typed for each unit of the draft's pricing, as the station takes them: an empty field is no price in that
 * unit, and the units of the other pricing carry none, so switching to a flat price clears the prices by length.
 */
export function pricesOf(draft: TermsDraft): Pick<TermsChange, 'dayCents' | 'weekendCents' | 'weekCents' | 'rentalCents'> {
    const asked = unitsOf(draft.pricing)
    return Object.fromEntries(PRICE_UNITS.map(unit => [priceField(unit), asked.includes(unit) ? centsOf(draft.euros[unit]) : null]))
}

/** Whether at least one price of the draft's pricing is typed. */
export function anyPrice(draft: TermsDraft): boolean {
    return unitsOf(draft.pricing).some(unit => centsOf(draft.euros[unit]) !== null)
}

/** A deposit as the station takes it: nothing typed or nothing at all is no deposit. */
function positiveCentsOf(value: TypedNumber): number | null {
    const cents = centsOf(value)
    return cents != null && cents > 0 ? cents : null
}

/** What a draft writes: empty fields as nothing, so a draft with nothing at all removes the row. */
export function changeOf(draft: TermsDraft): TermsChange {
    return {
        ...pricesOf(draft),
        priceNote: draft.note.trim() || null,
        maxPerRequest: wholeNumberOf(draft.maxPerRequest),
        longestDays: wholeNumberOf(draft.longestDays),
        depositCents: positiveCentsOf(draft.deposit),
    }
}
