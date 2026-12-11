/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** What a position needs for its amount: how many units, the net price of one, and its VAT rate in percent. */
export interface PricedPosition {
    quantity: number | string
    unitPriceCents: number
    vatRate: number
}

/** The VAT of one rate: the net amounts at that rate and the VAT on them, in euro cents. */
export interface VatShare {
    rate: number
    netCents: number
    vatCents: number
}

/** What an invoice's positions add up to, in euro cents. */
export interface InvoiceTotals {
    /** The net amount of every position, in the order of the invoice. */
    lines: number[]
    /** The VAT per rate that occurs, the lowest rate first, 0 % included. */
    vat: VatShare[]
    netCents: number
    vatCents: number
    grossCents: number
}

const THOUSAND = 1000n
const HUNDRED = 100n

/**
 * A quantity in thousandths of a unit, read from its decimal digits so no binary fraction creeps in, or null where it
 * is no number above zero with at most three decimals.
 *
 * @param quantity the quantity as entered or as the server sends it
 */
export function thousandthsOf(quantity: number | string): bigint | null {
    const text = String(quantity).trim().replace(',', '.')
    const match = /^(\d+)(?:\.(\d{0,3}))?$/.exec(text)
    if (!match) return null
    const whole = match[1] ?? '0'
    const fraction = (match[2] ?? '').padEnd(3, '0')
    return BigInt(whole) * THOUSAND + BigInt(fraction)
}

/** Divides a non-negative amount and rounds half up, as the server does. */
function halfUp(dividend: bigint, divisor: bigint): bigint {
    return (dividend * 2n + divisor) / (divisor * 2n)
}

/**
 * The net amount of one position: its quantity times its unit price, rounded half up to the cent.
 *
 * @param position the position
 */
export function netOf(position: PricedPosition): number {
    const thousandths = thousandthsOf(position.quantity) ?? 0n
    return Number(halfUp(thousandths * BigInt(Math.max(0, Math.trunc(position.unitPriceCents))), THOUSAND))
}

/**
 * What an invoice's positions add up to, worked out as the server issues the invoice: each position's net amount
 * rounded half up to the cent, the VAT of a rate rounded half up once on the net sum of that rate, and the gross as
 * net plus VAT.
 *
 * @param positions the positions in the order of the invoice
 */
export function invoiceTotals(positions: readonly PricedPosition[]): InvoiceTotals {
    const lines = positions.map(netOf)
    const byRate = new Map<number, bigint>()
    positions.forEach((position, index) => {
        byRate.set(position.vatRate, (byRate.get(position.vatRate) ?? 0n) + BigInt(lines[index] ?? 0))
    })
    const vat = [...byRate.entries()]
        .sort(([first], [second]) => first - second)
        .map(([rate, net]) => ({rate, netCents: Number(net), vatCents: Number(halfUp(net * BigInt(rate), HUNDRED))}))
    const netCents = lines.reduce((sum, line) => sum + line, 0)
    const vatCents = vat.reduce((sum, share) => sum + share.vatCents, 0)
    return {lines, vat, netCents, vatCents, grossCents: netCents + vatCents}
}
