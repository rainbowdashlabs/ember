/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import type {InvoicePositionDraft} from '@/api/generated/schema'
import {thousandthsOf, type PricedPosition} from '@/components/finance/invoiceTotals'

/** The VAT rates a position of a holder liable to VAT is charged at, in percent. */
export const VAT_RATES: readonly number[] = [0, 7, 19]

/** One position as the issue dialog holds it while it is written. */
export interface PositionDraft {
    /** Keeps the row apart from the others while rows are moved and removed. */
    key: number
    text: string
    /** The quantity as typed, a decimal comma allowed. */
    quantity: string
    unit: string
    unitPriceCents: number | null
    vatRate: number
}

/**
 * A new position: one unit, no price yet, without VAT.
 *
 * @param key what keeps the row apart from the others
 */
export function emptyPosition(key: number): PositionDraft {
    return {key, text: '', quantity: '1', unit: '', unitPriceCents: null, vatRate: 0}
}

/**
 * Whether a position is complete: a text, a quantity above zero with at most three decimals, and a unit price.
 *
 * @param position the position as written
 */
export function positionComplete(position: PositionDraft): boolean {
    const thousandths = thousandthsOf(position.quantity)
    return position.text.trim() !== '' && thousandths !== null && thousandths > 0n && position.unitPriceCents !== null
}

/**
 * The positions as their total is worked out while they are written: an unreadable quantity or a missing price
 * counts as nothing, and a holder not liable to VAT charges every position at 0 %.
 *
 * @param positions the positions as written
 * @param vatLiable whether the holder is liable to VAT
 */
export function pricedPositions(positions: readonly PositionDraft[], vatLiable: boolean): PricedPosition[] {
    return positions.map(position => ({
        quantity: thousandthsOf(position.quantity) === null ? 0 : position.quantity.trim().replace(',', '.'),
        unitPriceCents: position.unitPriceCents ?? 0,
        vatRate: vatLiable ? position.vatRate : 0,
    }))
}

/**
 * The positions as the server takes them: trimmed, the quantity as a number, an empty unit as none, and every rate at
 * 0 % for a holder not liable to VAT.
 *
 * @param positions the complete positions
 * @param vatLiable whether the holder is liable to VAT
 */
export function positionRequests(positions: readonly PositionDraft[], vatLiable: boolean): InvoicePositionDraft[] {
    return positions.map(position => ({
        text: position.text.trim(),
        quantity: Number(position.quantity.trim().replace(',', '.')),
        unit: position.unit.trim() || null,
        unitPriceCents: position.unitPriceCents ?? 0,
        vatRate: vatLiable ? position.vatRate : 0,
    }))
}
