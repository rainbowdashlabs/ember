/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {afterEach, beforeEach, describe, expect, it, vi} from 'vitest'
import {ref} from 'vue'
import {EventType, type EventBreak, type EventSummary} from '@/api/generated/schema'
import {useEventCalendarGrid} from './useEventCalendarGrid'

const HOLIDAYS: EventBreak = {id: 1, name: 'Herbstferien', startDate: '2030-10-10', endDate: '2030-10-16', stationId: 's'}

function appointment(id: number, fields: Partial<EventSummary>): EventSummary {
    return {id, name: `Termin ${id}`, eventType: EventType.ONE_TIME, categoryId: null, dayOfWeek: null, ...fields} as EventSummary
}

function weeksOf(allEvents: EventSummary[], eventBreaks: EventBreak[], searchQuery = '') {
    return useEventCalendarGrid(ref({allEvents, eventBreaks, selectedCategoryId: '', searchQuery})).weeks.value
}

/** October 2030 starts on a Tuesday, so the holidays run from a Thursday into the next Wednesday. */
describe('useEventCalendarGrid with breaks', () => {
    beforeEach(() => {
        vi.useFakeTimers()
        vi.setSystemTime(new Date(2030, 9, 1, 12))
    })

    afterEach(() => {
        vi.useRealTimers()
    })

    it('draws a break across both weeks it reaches into and marks its days', () => {
        const weeks = weeksOf([], [HOLIDAYS], 'something else')

        expect(weeks.map(week => week.breakBars.length)).toEqual([0, 1, 1, 0, 0])
        expect(weeks[1]!.breakBars[0]).toMatchObject({startCol: 4, endCol: 7, continuesLeft: false, continuesRight: true})
        expect(weeks[2]!.breakBars[0]).toMatchObject({startCol: 1, endCol: 3, continuesLeft: true, continuesRight: false})
        const marked = weeks.flatMap(week => week.days).filter(day => day.inBreak).map(day => day.iso)
        expect(marked).toHaveLength(7)
        expect(marked[0]).toBe('2030-10-10')
        expect(marked[6]).toBe('2030-10-16')
    })

    it('suspends repeating appointments in a break and keeps one-time ones', () => {
        const weeks = weeksOf([
            appointment(1, {eventType: EventType.RECURRING, dayOfWeek: 5, startTime: '2030-01-04T12:00:00Z', endTime: '2030-01-04T13:00:00Z'}),
            appointment(2, {startTime: '2030-10-11T12:00:00Z', endTime: '2030-10-11T13:00:00Z'}),
        ], [HOLIDAYS])

        const shown = weeks.flatMap(week => week.days).flatMap(day => day.events)
        expect(shown.filter(entry => entry.event.id === 1).map(entry => entry.date))
            .toEqual(['2030-10-04', '2030-10-18', '2030-10-25', '2030-11-01'])
        expect(shown.filter(entry => entry.event.id === 2).map(entry => entry.date)).toEqual(['2030-10-11'])
    })

    it('places a trip during the break below the break', () => {
        const week = weeksOf([
            appointment(3, {startTime: '2030-10-11T12:00:00Z', endTime: '2030-10-13T12:00:00Z'}),
        ], [HOLIDAYS])[1]!

        expect(week.breakBars[0]!.lane).toBe(0)
        expect(week.bars[0]).toMatchObject({lane: 1, startCol: 5, endCol: 7})
        expect(week.laneCount).toBe(2)
    })
})
