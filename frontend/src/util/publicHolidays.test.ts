/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {describe, expect, it} from 'vitest'
import {easterSunday, publicHolidays, type GermanState} from './publicHolidays'

function dates(state: GermanState, year: number) {
    return publicHolidays(state, year).map(holiday => holiday.date)
}

describe('publicHolidays', () => {
    it('finds Easter', () => {
        expect([2024, 2025, 2026, 2027, 2028].map(easterSunday))
            .toEqual(['2024-03-31', '2025-04-20', '2026-04-05', '2027-03-28', '2028-04-16'])
    })

    it('lists the holidays of Berlin, Whit Monday among them', () => {
        expect(dates('BE', 2027)).toEqual([
            '2027-01-01', '2027-03-08', '2027-03-26', '2027-03-29', '2027-05-01', '2027-05-06', '2027-05-17',
            '2027-10-03', '2027-12-25', '2027-12-26',
        ])
        expect(publicHolidays('BE', 2027).find(holiday => holiday.date === '2027-05-17')?.key).toBe('whitMonday')
    })

    it('keeps the holidays of single states and single years to them', () => {
        expect(dates('BE', 2028)).toContain('2028-06-17')
        expect(dates('BE', 2027)).not.toContain('2027-06-17')
        expect(dates('SN', 2026)).toContain('2026-11-18')
        expect(dates('SN', 2028)).toContain('2028-11-22')
        expect(dates('NW', 2027)).toContain('2027-05-27')
        expect(dates('NW', 2027)).not.toContain('2027-10-31')
    })
})
