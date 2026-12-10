/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it} from 'vitest'
import {rentalTarget, type RentalDayAvailability} from '@/api/publicRental'
import {daysBetween, firstMisfit, learnDays, lineVerdict, listDayState, needsAsking, nextFreeWindow} from './listAvailability'

const BENCHES = {target: 'art-3', quantity: 20}
const TENT = {target: 'set-5', quantity: 1}

function day(date: string, benchesUpTo: number, tentFits = true, closed = false): RentalDayAvailability {
    return {
        day: date, closed,
        lines: [
            {target: 'art-3', fits: benchesUpTo >= 20, upTo: benchesUpTo},
            {target: 'set-5', fits: tentFits, upTo: tentFits ? 1 : 0},
        ],
    }
}

/** Ten June days: benches short on the 4th, nothing on the 6th, closed on the 8th, the 10th past the horizon. */
function june() {
    const days = [
        day('2030-06-01', 20), day('2030-06-02', 20), day('2030-06-03', 20), day('2030-06-04', 12),
        day('2030-06-05', 20), day('2030-06-06', 0, false), day('2030-06-07', 20), day('2030-06-08', 20, true, true),
        day('2030-06-09', 20),
    ]
    return learnDays(new Map(), '2030-06-01', '2030-06-10', {days}, [BENCHES, TENT])
}

/** The calendar of a list colours each day for exactly the numbers in it. */
describe('listAvailability', () => {
    it('identifies a line by the gear it asks for', () => {
        expect(rentalTarget({inventoryId: 1, artId: 3, itemId: null, setId: null})).toBe('art-3')
        expect(rentalTarget({inventoryId: 1, artId: null, itemId: 9, setId: null})).toBe('item-9')
        expect(rentalTarget({inventoryId: 1, artId: null, itemId: null, setId: 5})).toBe('set-5')
        expect(rentalTarget({inventoryId: 1, artId: null, itemId: null, setId: null})).toBe('inventory-1')
    })

    it('colours a day free, partly free, not free or closed, and a day past the answer as closed', () => {
        const known = june()
        const lines = [BENCHES, TENT]

        expect(listDayState(known.get('2030-06-01'), lines)).toBe('free')
        expect(listDayState(known.get('2030-06-04'), lines)).toBe('partly')
        expect(listDayState(known.get('2030-06-06'), lines)).toBe('none')
        expect(listDayState(known.get('2030-06-08'), lines)).toBe('closed')
        expect(listDayState(known.get('2030-06-10'), lines)).toBe('closed')
        expect(listDayState(known.get('2030-06-11'), lines)).toBe('unknown')
    })

    it('recolours a smaller number from what is known, and asks again only for a larger one that fitted', () => {
        const known = june()

        expect(lineVerdict(known.get('2030-06-04'), {...BENCHES, quantity: 12})).toEqual({kind: 'enough'})
        expect(lineVerdict(known.get('2030-06-04'), {...BENCHES, quantity: 13})).toEqual({kind: 'short', upTo: 12})
        expect(lineVerdict(known.get('2030-06-04'), {...BENCHES, quantity: 30})).toEqual({kind: 'short', upTo: 12})
        expect(lineVerdict(known.get('2030-06-01'), {...BENCHES, quantity: 30})).toEqual({kind: 'unknown'})
        expect(needsAsking(known, [{...BENCHES, quantity: 30}], '2030-06-01', '2030-06-03')).toBe(true)
        expect(needsAsking(known, [{...BENCHES, quantity: 10}], '2030-06-01', '2030-06-03')).toBe(false)
        expect(needsAsking(known, [BENCHES, {target: 'item-9', quantity: 1}], '2030-06-01', '2030-06-01')).toBe(true)
    })

    it('takes a window only where every line fits on every day, and marks the first day that does not', () => {
        const known = june()
        const lines = [BENCHES, TENT]

        expect(firstMisfit(known, lines, '2030-06-01', '2030-06-03')).toBeNull()
        expect(firstMisfit(known, lines, '2030-06-02', '2030-06-07')).toBe('2030-06-04')
        expect(firstMisfit(known, [{...BENCHES, quantity: 10}], '2030-06-02', '2030-06-05')).toBeNull()
    })

    it('finds the nearest window of the same length in which everything fits', () => {
        const known = june()
        const lines = [BENCHES, TENT]

        expect(nextFreeWindow(known, lines, '2030-06-02', '2030-06-10', 2)).toEqual({from: '2030-06-02', to: '2030-06-03'})
        expect(nextFreeWindow(known, lines, '2030-06-03', '2030-06-10', 2)).toBeNull()
        expect(nextFreeWindow(known, lines, '2030-06-04', '2030-06-10', 1)).toEqual({from: '2030-06-05', to: '2030-06-05'})
        expect(daysBetween('2030-06-29', '2030-07-01')).toEqual(['2030-06-29', '2030-06-30', '2030-07-01'])
    })
})
