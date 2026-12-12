/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {PriceUnit, type LinePrice, type PriceCover} from '@/api/generated/schema'
import {formatCents} from '@/util/price'

/** The units a row can be priced in, in the order a price tag lists them: the shortest first, the flat price last. */
export const PRICE_UNITS = [PriceUnit.PER_DAY, PriceUnit.PER_WEEKEND, PriceUnit.PER_WEEK, PriceUnit.PER_RENTAL] as const

const FIELD_OF = {
    PER_DAY: 'dayCents',
    PER_WEEKEND: 'weekendCents',
    PER_WEEK: 'weekCents',
    PER_RENTAL: 'rentalCents',
} as const satisfies Record<PriceUnit, keyof LinePrice>

/** The field of a price that holds the cents of a unit. */
export function priceField(unit: PriceUnit): (typeof FIELD_OF)[PriceUnit] {
    return FIELD_OF[unit]
}

/** The cents a price asks for one unit, or null where it has no price in that unit. */
export function centsIn(price: LinePrice | null | undefined, unit: PriceUnit): number | null {
    return price?.[FIELD_OF[unit]] ?? null
}

/** A price with nothing set, for a row that has none. */
export const NO_PRICE: LinePrice = {dayCents: null, weekendCents: null, weekCents: null, rentalCents: null, note: null}

/**
 * Each price that is set as one short text, such as "3,00 € pro Tag", in the order of {@link PRICE_UNITS}.
 *
 * @param price     the row's price
 * @param unitLabel the label of a unit, such as "pro Tag"
 */
export function priceTexts(price: LinePrice | null | undefined, unitLabel: (unit: PriceUnit) => string): string[] {
    return PRICE_UNITS.flatMap(unit => {
        const cents = centsIn(price, unit)
        return cents == null ? [] : [`${formatCents(cents)} ${unitLabel(unit)}`]
    })
}

/** Every price that is set as one text, such as "3,00 € pro Tag, 15,00 € pro Woche", or empty where none is. */
export function priceText(price: LinePrice | null | undefined, unitLabel: (unit: PriceUnit) => string): string {
    return priceTexts(price, unitLabel).join(', ')
}

/**
 * The combination a loan of one piece is priced at, such as "1 Woche, 2 Tage", or empty where there is none.
 *
 * @param cover     the cheapest combination of units for the days
 * @param partLabel how a number of one unit reads, such as "2 Tage"
 */
export function coverText(cover: PriceCover | null | undefined, partLabel: (unit: PriceUnit, count: number) => string): string {
    return (cover?.parts ?? []).map(part => partLabel(part.unit, part.count)).join(', ')
}
