/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import type {LendingTerms, PriceUnit, TermsChange} from '@/api/generated/schema'
import {centsOf, formatCents} from '@/util/price'

/** The terms of a row as they are typed: the price in euros, its unit, a note and the maximum per request. */
export interface TermsDraft {
    euros: number | string | undefined
    unit: PriceUnit | ''
    note: string
    maxPerRequest: number | string | undefined
}

/** The draft a row's terms start from: what is stored, or nothing. */
export function draftOf(terms: LendingTerms | undefined): TermsDraft {
    return {
        euros: terms?.priceCents != null ? terms.priceCents / 100 : undefined,
        unit: terms?.priceUnit ?? '',
        note: terms?.priceNote ?? '',
        maxPerRequest: terms?.maxPerRequest ?? undefined,
    }
}

function wholeNumberOf(value: number | string | undefined): number | null {
    if (value === undefined || value === '') return null
    const number = Number(value)
    return Number.isFinite(number) ? Math.trunc(number) : null
}

/** What a draft writes: empty fields as nothing, so a draft with nothing at all removes the row. */
export function changeOf(draft: TermsDraft): TermsChange {
    return {
        priceCents: centsOf(draft.euros),
        priceUnit: draft.unit || null,
        priceNote: draft.note.trim() || null,
        maxPerRequest: wholeNumberOf(draft.maxPerRequest),
    }
}

/** Whether a price is typed without its unit or a unit chosen without a price, which the station refuses. */
export function priceIncomplete(draft: TermsDraft): boolean {
    return (centsOf(draft.euros) === null) !== (draft.unit === '')
}

/** The price of a row's terms as one short text, such as "10,00 € pro Tag", or empty where there is none. */
export function priceText(terms: LendingTerms | undefined, unitLabel: (unit: PriceUnit) => string): string {
    if (terms?.priceCents == null || !terms.priceUnit) return ''
    return `${formatCents(terms.priceCents)} ${unitLabel(terms.priceUnit)}`
}
