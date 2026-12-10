/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import type {RentalAvailability, RentalLineRequest} from '@/api/publicRental'
import {shiftIsoDate} from '@/util/format'

/** One line of a list the calendar colours the days for: the gear, how many of it, and its name. */
export interface ListLine extends RentalLineRequest {
    name: string
}

/** What is known of one line on one day: the number it was asked for with, and how it stood then. */
export interface KnownLine {
    asked: number
    fits: boolean
    upTo: number
}

/** What is known of one day. */
export interface KnownDay {
    closed: boolean
    lines: ReadonlyMap<string, KnownLine>
}

/** Every day known so far, by its date. */
export type KnownDays = ReadonlyMap<string, KnownDay>

/** How one line stands on a day: enough, only up to a number, or not known for the number it now has. */
export type LineVerdict = {kind: 'enough'} | {kind: 'short'; upTo: number} | {kind: 'unknown'}

/** How a whole day stands for a list. */
export type ListDayState = 'free' | 'partly' | 'none' | 'closed' | 'unknown'

/** Every day from one to another, both included. */
export function daysBetween(from: string, to: string): string[] {
    const days: string[] = []
    for (let day = from; day <= to; day = shiftIsoDate(day, 1)) days.push(day)
    return days
}

/**
 * What is known once an answer came in for some days: each of those days as the answer gives it, with the numbers
 * the lines were asked for. A day the answer leaves out lies past what can be rented and counts as closed.
 *
 * @param known  what was known before
 * @param from   the first day asked for
 * @param to     the last day asked for
 * @param answer the answer
 * @param asked  the lines and numbers asked for
 */
export function learnDays(known: KnownDays, from: string, to: string, answer: RentalAvailability, asked: readonly RentalLineRequest[]): Map<string, KnownDay> {
    const quantities = new Map(asked.map(line => [line.target, line.quantity]))
    const answered = new Map(answer.days.map(day => [day.day, day]))
    const next = new Map(known)
    for (const day of daysBetween(from, to)) {
        const found = answered.get(day)
        const lines = new Map((found?.lines ?? []).map(line => [line.target, {asked: quantities.get(line.target) ?? 0, fits: line.fits, upTo: line.upTo}]))
        next.set(day, {closed: !found || found.closed, lines})
    }
    return next
}

/**
 * How a line stands on a day. Asked for at least as many as it now has, the answer decides: the most free counts
 * against the number. Asked for fewer, only a line that did not fit then is known not to fit now.
 */
export function lineVerdict(day: KnownDay | undefined, line: RentalLineRequest): LineVerdict {
    const known = day?.lines.get(line.target)
    if (!known) return {kind: 'unknown'}
    if (line.quantity <= known.asked) return known.upTo >= line.quantity ? {kind: 'enough'} : {kind: 'short', upTo: known.upTo}
    return known.fits ? {kind: 'unknown'} : {kind: 'short', upTo: known.upTo}
}

/** How a day stands for a list: free where every line fits, partly where some do, none where none does. */
export function listDayState(day: KnownDay | undefined, lines: readonly RentalLineRequest[]): ListDayState {
    if (!day || lines.length === 0) return 'unknown'
    if (day.closed) return 'closed'
    const verdicts = lines.map(line => lineVerdict(day, line).kind)
    if (verdicts.includes('unknown')) return 'unknown'
    const enough = verdicts.filter(kind => kind === 'enough').length
    if (enough === lines.length) return 'free'
    return enough === 0 ? 'none' : 'partly'
}

/** Whether a day of the span is not known for the list as it now is, so the span has to be asked again. */
export function needsAsking(known: KnownDays, lines: readonly RentalLineRequest[], from: string, to: string): boolean {
    return lines.length > 0 && daysBetween(from, to).some(day => listDayState(known.get(day), lines) === 'unknown')
}

/** The first day of a window on which not every line fits, or null where all do on every day. */
export function firstMisfit(known: KnownDays, lines: readonly RentalLineRequest[], from: string, to: string): string | null {
    return daysBetween(from, to).find(day => listDayState(known.get(day), lines) !== 'free') ?? null
}

/**
 * The first window of a number of days on which every line fits every day, starting on a day of the span.
 *
 * @param known  what is known of the days
 * @param lines  the list
 * @param from   the first day a window may start on
 * @param until  the last day a window may reach
 * @param length how many days the window spans
 */
export function nextFreeWindow(known: KnownDays, lines: readonly RentalLineRequest[], from: string, until: string, length: number): {from: string; to: string} | null {
    for (let start = from; shiftIsoDate(start, length - 1) <= until; start = shiftIsoDate(start, 1)) {
        const end = shiftIsoDate(start, length - 1)
        if (firstMisfit(known, lines, start, end) === null) return {from: start, to: end}
    }
    return null
}
