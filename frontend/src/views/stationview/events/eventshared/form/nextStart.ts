/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {needsDayOfWeek} from '@/api/events'
import {EventType} from '@/api/generated/schema'
import {stationToday} from '@/util/format'
import {nextSeriesDay, placedOn} from '../../eventeditview/copyDates'

/**
 * The start of the date a deadline preview refers to: the start entered, or for a series whose start has
 * passed the next day its pattern falls on, at the same time of day. Null where no start is entered.
 */
export function nextStartOf(
    startTime: string | undefined,
    eventType: string | undefined,
    dayOfWeek: string | undefined,
    timeZone: string | null | undefined,
): string | null {
    if (!startTime || !eventType || eventType === EventType.ONE_TIME) return startTime || null
    const today = stationToday(timeZone)
    const firstDay = startTime.slice(0, 10)
    if (firstDay >= today) return startTime
    const weekday = needsDayOfWeek(eventType) ? Number(dayOfWeek) : null
    return placedOn(startTime, '', nextSeriesDay(eventType, weekday, firstDay, today)).startTime
}
