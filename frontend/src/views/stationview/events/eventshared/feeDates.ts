/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {stationDayOf} from '@/util/format'

/** An appointment date a fee is asked on, with the name it is shown by, such as the part of an event group. */
export interface EventFeeDate {
    eventId: number
    date: string
    name: string
}

/**
 * The parts of an event group a fee may hang on, earliest first, each with the station's day it starts on. A
 * called-off part asks nothing and is left out.
 *
 * @param parts    the group's parts
 * @param timeZone the station's time zone
 */
export function feeDatesOfParts(
    parts: readonly {eventId: number; name: string; startTime: string; calledOff: boolean}[],
    timeZone: string | null | undefined,
): EventFeeDate[] {
    return parts
        .filter(part => !part.calledOff)
        .toSorted((a, b) => a.startTime.localeCompare(b.startTime))
        .map(part => ({eventId: part.eventId, name: part.name, date: stationDayOf(new Date(part.startTime), timeZone)}))
}
