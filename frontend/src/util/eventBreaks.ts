/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import type {EventBreak} from '@/api/generated/schema'
import {formatDate} from '@/util/format'

/** Whether a break, such as school holidays, covers a day given as `yyyy-MM-dd`. */
export function isInBreak(breaks: readonly EventBreak[], day: string): boolean {
    return breaks.some(entry => day >= entry.startDate && day <= entry.endDate)
}

/** The first and the last day of a break as the reader sees them. */
export function breakPeriod(entry: EventBreak): string {
    return `${formatDate(entry.startDate)} - ${formatDate(entry.endDate)}`
}

/**
 * Sorts the breaks in between a list of days: each stands before the first day that lies in it or
 * after it. Breaks outside the span of the days are left out.
 *
 * @returns for each day, in the order given, the breaks standing before it
 */
export function breaksBetween(breaks: readonly EventBreak[], days: readonly string[]): EventBreak[][] {
    const before: EventBreak[][] = days.map(() => [])
    const sorted = [...days].sort()
    const first = sorted[0]
    const last = sorted[sorted.length - 1]
    if (!first || !last) return before
    for (const entry of [...breaks].sort((a, b) => a.startDate.localeCompare(b.startDate))) {
        if (entry.endDate < first || entry.startDate > last) continue
        before[days.findIndex(day => day >= entry.startDate)]?.push(entry)
    }
    return before
}
