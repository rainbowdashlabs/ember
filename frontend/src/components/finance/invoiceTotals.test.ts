/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment node */
import {readFileSync} from 'node:fs'
import {join} from 'node:path'
import {describe, expect, it} from 'vitest'
import {invoiceTotals, thousandthsOf, type PricedPosition, type VatShare} from './invoiceTotals'

interface SharedCase {
    name: string
    positions: PricedPosition[] | null
    repeat?: {count: number, position: PricedPosition}
    lines?: number[]
    vat: VatShare[]
    netCents: number
    vatCents: number
    grossCents: number
}

const CASES: SharedCase[] = JSON.parse(
    readFileSync(join(__dirname, '../../../../src/test/resources/finance/invoice-totals.json'), 'utf8'))

function positionsOf(shared: SharedCase): PricedPosition[] {
    if (shared.positions) return shared.positions
    const repeat = shared.repeat
    return repeat ? Array.from({length: repeat.count}, () => repeat.position) : []
}

/** The dialog's live total, held to the very cases the server's totals are tested with. */
describe('invoiceTotals', () => {
    it.each(CASES.map(shared => [shared.name, shared] as const))('adds up %s as the server does', (_, shared) => {
        const totals = invoiceTotals(positionsOf(shared))

        expect(totals.netCents).toBe(shared.netCents)
        expect(totals.vatCents).toBe(shared.vatCents)
        expect(totals.grossCents).toBe(shared.grossCents)
        expect(totals.vat).toEqual(shared.vat)
        if (shared.lines) expect(totals.lines).toEqual(shared.lines)
    })

    it('reads quantities digit by digit, with a decimal comma too, and refuses more than three decimals', () => {
        expect(thousandthsOf('2,5')).toBe(2500n)
        expect(thousandthsOf(0.333)).toBe(333n)
        expect(thousandthsOf('1.0005')).toBeNull()
        expect(thousandthsOf('-1')).toBeNull()
        expect(thousandthsOf('')).toBeNull()
    })
})
