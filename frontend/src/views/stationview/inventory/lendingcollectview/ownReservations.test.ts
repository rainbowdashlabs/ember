/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it} from 'vitest'
import type {KindOffer, NeedCoverage, SetOffer} from '@/api/generated/schema'
import {lineAskingFor, offerReservation, setReservation, unreserved} from './ownReservations'

const BENCHES: KindOffer = {
    inventoryId: 2, inventoryName: 'Fest', artId: 9, artName: 'Bierbank', stationId: 'own', stationName: 'Hier',
    availableCount: 6, pictureKey: null, icon: null, color: null, homogeneous: false,
}
const SINGLES: KindOffer = {...BENCHES, artId: null, artName: null, availableCount: 2}

function line(id: number, missing: number, need: {artId?: number | null; inventoryId?: number | null; itemId?: number | null}): NeedCoverage {
    return {
        need: {
            id, eventId: 3, eventDate: null, artId: need.artId ?? null, inventoryId: need.inventoryId ?? null,
            itemId: need.itemId ?? null, quantity: missing, leadMinutes: 0, trailMinutes: 0, position: 0,
        },
        label: `Zeile ${id}`, from: '', to: '', own: 0, reserved: 0, borrowed: 0, outstanding: 0, stock: 0, claimed: 0,
        overClaim: [], covered: missing === 0, missing,
    } as NeedCoverage
}

/** What picking own gear on the collect page sets aside, and for which line. */
describe('ownReservations', () => {
    it('reserves what the line asking for the kind still lacks, at most what is free', () => {
        const open = [line(1, 4, {artId: 9}), line(2, 8, {artId: 5})]

        expect(lineAskingFor(open, BENCHES)?.need.id).toBe(1)
        expect(offerReservation(BENCHES, null, open)).toEqual({inventoryId: 2, artId: 9, quantity: 4, itemIds: null, needId: 1})
        expect(offerReservation(BENCHES, null, [line(1, 10, {artId: 9})]).quantity).toBe(6)
    })

    it('reserves what nothing firm answers yet, the free own stock the line counts included', () => {
        const counted = {...line(1, 0, {artId: 9}), reserved: 2, own: 6, missing: 0}
        counted.need = {...counted.need, quantity: 8}

        expect(unreserved(counted)).toBe(6)
        expect(offerReservation(BENCHES, null, [counted]).quantity).toBe(6)
        expect(lineAskingFor([{...counted, reserved: 8}], BENCHES), 'a fully reserved line is not reserved for again').toBeNull()
    })

    it('reserves a substitute for the line chosen on the page', () => {
        const tables = line(2, 3, {artId: 5})

        expect(offerReservation(BENCHES, tables, [tables])).toEqual({inventoryId: 2, artId: 9, quantity: 3, itemIds: null, needId: 2})
    })

    it('reserves one and names no line where none asks for the gear', () => {
        expect(offerReservation(BENCHES, null, [])).toEqual({inventoryId: 2, artId: 9, quantity: 1, itemIds: null, needId: null})
    })

    it('sends the single pieces of a drawer as a number for the line asking for the inventory', () => {
        const open = [line(4, 1, {inventoryId: 2})]

        expect(offerReservation(SINGLES, null, open)).toEqual({inventoryId: 2, artId: null, quantity: 1, itemIds: null, needId: 4})
    })

    it('reserves every part of a set, each for the line asking for it', () => {
        const set: SetOffer = {
            inventoryId: 2, inventoryName: 'Fest', setId: 1, name: 'Zeltpaket', stationId: 'own', stationName: 'Hier',
            availableCount: 1, pictureKey: null,
            parts: [{artId: 9, itemId: null, quantity: 4, name: 'Bierbank'}, {artId: null, itemId: 14, quantity: 1, name: 'Lampe'}],
        }

        expect(setReservation(set, [line(1, 4, {artId: 9}), line(7, 1, {itemId: 14})])).toEqual([
            {inventoryId: 2, artId: 9, quantity: 4, itemIds: null, needId: 1},
            {inventoryId: 2, artId: null, quantity: null, itemIds: [14], needId: 7},
        ])
    })
})
