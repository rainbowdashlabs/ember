/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {describe, expect, it} from 'vitest'
import type {EventBreak} from '@/api/generated/schema'
import {breaksBetween, isInBreak} from './eventBreaks'

function pause(name: string, startDate: string, endDate: string): EventBreak {
    return {id: 1, name, startDate, endDate, stationId: 's'}
}

function names(breaks: EventBreak[], days: string[]) {
    return breaksBetween(breaks, days).map(entries => entries.map(entry => entry.name))
}

describe('eventBreaks', () => {
    it('counts the first and the last day of a break', () => {
        const breaks = [pause('Herbst', '2030-10-10', '2030-10-16')]

        expect(['2030-10-09', '2030-10-10', '2030-10-16', '2030-10-17'].map(day => isInBreak(breaks, day)))
            .toEqual([false, true, true, false])
    })

    it('puts a break where its dates were skipped and before the dates inside it', () => {
        const breaks = [pause('Winter', '2030-12-20', '2031-01-03'), pause('Herbst', '2030-10-10', '2030-10-16')]

        expect(names(breaks, ['2030-10-04', '2030-10-18', '2030-12-27'])).toEqual([[], ['Herbst'], ['Winter']])
    })

    it('leaves out breaks before the first and after the last date', () => {
        const breaks = [pause('Sommer', '2030-07-01', '2030-08-10'), pause('Winter', '2030-12-20', '2031-01-03')]

        expect(names(breaks, ['2030-10-18', '2030-10-04'])).toEqual([[], []])
        expect(names(breaks, [])).toEqual([])
    })
})
