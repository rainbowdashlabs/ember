/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {activeLocale} from '@/util/locale'
import {translator} from '@/util/translatorState'

function pad2(n: number): string {
    return String(n).padStart(2, '0')
}

const CALENDAR_DATE = /^\d{4}-\d{2}-\d{2}$/
const CLOCK = /^(\d{1,2}):(\d{2})(:\d{2})?(\.\d+)?$/

/**
 * Reads what a value holds about a point on the calendar.
 *
 * <p>A moment and a calendar date look alike and are not. `2026-10-12T18:00:00Z` is a moment, and
 * which day it falls on depends on where the reader stands. `2026-10-12` is a day and stands for
 * that day everywhere; read as a moment it becomes midnight in London, which is the day before
 * anywhere west of it. So a bare date is anchored to the reader's own midnight, and everything
 * that writes a date reads it back through here.
 */
function asDate(value: string): Date {
    return CALENDAR_DATE.test(value) ? new Date(`${value}T00:00:00`) : new Date(value)
}

/**
 * Writes a moment or a calendar date out in the interface language, on a named clock where one is
 * named.
 *
 * <p>A page rendered on the server and then again in the browser is written by two machines, and
 * neither of them is where the reader is. Naming the clock is what lets the two agree, and on a
 * public page the clock worth naming is the station's: an appointment at seven at the station is at
 * seven whoever is reading about it.
 *
 * <p>A bare calendar date is never moved onto another clock. It stands for that day everywhere, and
 * it reaches here as the reader's own midnight, so an hour of a zone either way would make it the
 * day before. A clock it does not have is a clock it cannot be read on.
 *
 * <p>Falls back to the reader's own clock for a zone no runtime knows, the way everything else here
 * that takes a zone does.
 */
function written(
    value: string,
    timezone: string | null | undefined,
    options: Intl.DateTimeFormatOptions,
): string {
    const date = asDate(value)
    if (Number.isNaN(date.getTime())) return ''
    const locale = activeLocale()
    if (!timezone || CALENDAR_DATE.test(value)) return date.toLocaleString(locale, options)
    try {
        return date.toLocaleString(locale, {...options, timeZone: timezone})
    } catch {
        return date.toLocaleString(locale, options)
    }
}

/**
 * Formats a moment, or a plain clock reading such as `18:00:00`, as `HH:mm`. Returns an empty
 * string when the input is missing.
 *
 * <p>A moment is read in the runtime's own time zone, which is where the reader is: an appointment
 * stored as `17:30Z` is half past seven to somebody in Berlin in summer, and that is what they are
 * shown. A plain clock carries no zone and is simply shortened.
 *
 * @param timezone the clock to read it on instead, for a page written where no reader can be asked
 */
export function formatTime(value?: string | null, timezone?: string | null): string {
    if (!value) return ''
    const clock = CLOCK.exec(value)
    if (clock) return `${pad2(Number(clock[1]))}:${clock[2]}`
    const d = new Date(value)
    if (Number.isNaN(d.getTime())) return ''
    if (!timezone) return `${pad2(d.getHours())}:${pad2(d.getMinutes())}`
    return stationClock(d, timezone)
}

/**
 * Formats a moment or a calendar date as `dd.MM.yyyy`. Returns an empty string when the input is
 * missing or is not a date at all.
 *
 * @param timezone the clock to read a moment on, as {@link written} describes
 */
export function formatDate(value?: string | null, timezone?: string | null): string {
    if (!value) return ''
    return written(value, timezone, {day: '2-digit', month: '2-digit', year: 'numeric'})
}

/**
 * Formats a moment or a calendar date with its weekday in front - `Montag, 12.10.2026` - for the
 * places that name a single day and want it recognised at a glance. Returns an empty string when
 * the input is missing.
 *
 * @param value    the moment or calendar date
 * @param weekday  whether the weekday is written out or shortened
 * @param timezone the clock to read a moment on, as {@link written} describes
 */
export function formatWeekdayDate(
    value?: string | null,
    weekday: 'long' | 'short' = 'long',
    timezone?: string | null,
): string {
    if (!value) return ''
    return written(value, timezone, {weekday, day: '2-digit', month: '2-digit', year: 'numeric'})
}

/**
 * Writes an appointment that runs over more than one day with the clock at each of its ends -
 * `Sonntag, 11.07.2027 08:00 – Samstag, 17.07.2027 16:00` - because the hours written once beside
 * both dates read as though it ran from eight to four on every one of its days.
 *
 * @param startDay   the calendar date it starts on
 * @param startClock the already formatted clock it starts at
 * @param endDay     the calendar date it ends on
 * @param endClock   the already formatted clock it ends at
 */
export function formatDaySpan(startDay: string, startClock: string, endDay: string, endClock: string): string {
    return `${formatWeekdayDate(startDay)} ${startClock} – ${formatWeekdayDate(endDay)} ${endClock}`
}

/**
 * Formats a moment or a calendar date as `dd.MM.` for the narrow places, such as the deadline chip
 * on a board card, where the year would take room the card has not got. Returns an empty string
 * when the input is missing.
 *
 * @param timezone the clock to read a moment on, as {@link written} describes
 */
export function formatDayMonth(value?: string | null, timezone?: string | null): string {
    if (!value) return ''
    return written(value, timezone, {day: '2-digit', month: '2-digit'})
}

/**
 * The name of a weekday given as a number the way the calendar counts them, 1 for Monday through
 * 7 for Sunday, in the interface language. Anything outside that has no name.
 *
 * <p>The name is read off the 3rd to the 9th of January 2000, which ran from a Monday to a Sunday.
 */
export function weekdayName(dayOfWeek: number): string {
    if (!Number.isInteger(dayOfWeek) || dayOfWeek < 1 || dayOfWeek > 7) return ''
    return new Date(2000, 0, 2 + dayOfWeek).toLocaleDateString(activeLocale(), {weekday: 'long'})
}

/**
 * Formats a moment or a calendar date as a long German date - `27. Juli 2026` - for editorial
 * surfaces such as blog posts and release notes. Returns an empty string when the input is missing.
 *
 * @param timezone the clock to read a moment on, as {@link written} describes
 */
export function formatDateLong(value?: string | null, timezone?: string | null): string {
    if (!value) return ''
    return written(value, timezone, {year: 'numeric', month: 'long', day: 'numeric'})
}

/**
 * Formats a moment as `dd.MM.yyyy, HH:mm` in the reader's own time zone. Returns an empty string
 * when the input is missing. Mirrors the most common date and time display used across views.
 *
 * @param timezone the clock to read it on instead, as {@link written} describes
 */
export function formatDateTime(value?: string | null, timezone?: string | null): string {
    if (!value) return ''
    return written(value, timezone, {
        day: '2-digit', month: '2-digit', year: 'numeric',
        hour: '2-digit', minute: '2-digit',
    })
}

/**
 * Formats a moment as `dd.MM., HH:mm:ss` in the reader's own time zone, for a list that distinguishes
 * requests a second apart. Returns an empty string when the input is missing.
 */
export function formatDayClockSeconds(value?: string | null): string {
    if (!value) return ''
    return written(value, null, {day: '2-digit', month: '2-digit', hour: '2-digit', minute: '2-digit', second: '2-digit'})
}

/**
 * Labels an hour on a chart's axis with its day, month and clock, in the reader's own locale and
 * time zone. A value that is no moment is left as it came.
 */
export function formatHourLabel(iso: string): string {
    const date = new Date(iso)
    if (Number.isNaN(date.getTime())) return iso
    return date.toLocaleString(undefined, {month: '2-digit', day: '2-digit', hour: '2-digit', minute: '2-digit'})
}

/** The name of a month given as a number, 1 for January through 12 for December, in the interface language. */
export function monthName(month: number): string {
    return new Date(2000, month - 1).toLocaleDateString(activeLocale(), {month: 'long'})
}

/**
 * Formats a moment as a long German date and a short clock - `12. Oktober 2026 um 20:00` - for the
 * blocks that give an appointment room enough to read as a sentence. Returns an empty string when
 * the input is missing.
 *
 * @param timezone the clock to read it on, as {@link written} describes
 */
export function formatDateTimeLong(value?: string | null, timezone?: string | null): string {
    if (!value) return ''
    return written(value, timezone, {dateStyle: 'long', timeStyle: 'short'})
}

/**
 * Formats an ISO timestamp as a relative time in the interface language - "gerade eben",
 * "vor 5 Min.", "vor 3 Std.", "vor 2 Tagen" - falling back to the absolute date after 30 days.
 * Returns an empty string when the input is missing.
 */
export function formatRelative(iso?: string | null): string {
    if (!iso) return ''
    const {t} = translator
    const diffMs = Date.now() - new Date(iso).getTime()
    const diffMin = Math.floor(diffMs / 60000)
    if (diffMin < 1) return t('relativeTime.justNow')
    if (diffMin < 60) return t('relativeTime.minutesAgo', {n: diffMin})
    const diffH = Math.floor(diffMin / 60)
    if (diffH < 24) return t('relativeTime.hoursAgo', {n: diffH})
    const diffD = Math.floor(diffH / 24)
    if (diffD <= 30) return t(diffD > 1 ? 'relativeTime.daysAgo' : 'relativeTime.dayAgo', {n: diffD})
    return formatDate(iso)
}

/**
 * Turns what a date field holds (`yyyy-MM-dd`) into the instant an endpoint expecting a timestamp
 * will accept, which is midnight UTC on that day.
 *
 * <p>A date field and a timestamp field look interchangeable and are not: handed a bare `2026-03-17`
 * a backend parsing instants refuses the whole request, so the field silently loses whatever was
 * typed into it. Anything writing a date into a timestamp goes through here.
 *
 * @param date a calendar date, or nothing
 * @return the ISO instant, or null when there was no date
 */
export function dateToInstant(date?: string | null): string | null {
    if (!date) return null
    const parsed = new Date(`${date}T00:00:00Z`)
    return Number.isNaN(parsed.getTime()) ? null : parsed.toISOString()
}

/**
 * The counterpart of {@link dateToInstant}: the day a stored instant falls on in UTC, ready to be
 * put back into a date field. Returns an empty string when there is nothing, which is what an empty
 * date field holds.
 *
 * <p>Not for showing anybody a date, and no longer the day the server names an instant by either:
 * the server reads that off the station's own clock, so ask {@link stationDayOf} wherever a day is
 * used to look something up. What is left here is the plain round trip with {@link dateToInstant},
 * filling a date field from a moment that same field produced.
 */
export function instantToDate(iso?: string | null): string {
    if (!iso) return ''
    const parsed = new Date(iso)
    if (Number.isNaN(parsed.getTime())) return ''
    return utcDayOf(parsed)
}

/**
 * The calendar date a moment falls on in UTC, as `yyyy-MM-dd`.
 *
 * <p>Only right where the moment was made at midnight UTC to stand for a day, as calendar
 * arithmetic and {@link dateToInstant} do. For the day something happens on, ask
 * {@link stationDayOf} or {@link toIsoDate}: between ten and midnight UTC the day in Berlin is
 * already the next one.
 */
export function utcDayOf(moment: Date): string {
    return `${String(moment.getUTCFullYear()).padStart(4, '0')}-${pad2(moment.getUTCMonth() + 1)}-${pad2(moment.getUTCDate())}`
}

/** The ISO weekday of a `YYYY-MM-DD` date, Monday 1 to Sunday 7, read as a calendar day wherever the reader is. */
export function isoWeekday(date: string): number {
    return ((new Date(`${date}T00:00:00Z`).getUTCDay() + 6) % 7) + 1
}

/**
 * A calendar date moved by a number of days, both as `yyyy-MM-dd`. Negative days move it back.
 *
 * <p>Counted on the calendar alone, so a change to or from summer time in between moves nothing.
 */
export function shiftIsoDate(date: string, days: number): string {
    const day = new Date(`${date}T00:00:00Z`)
    day.setUTCDate(day.getUTCDate() + days)
    return utcDayOf(day)
}

/**
 * The calendar date a moment falls on where the reader stands, as `yyyy-MM-dd`.
 *
 * <p>Not the same as the date part of the stored moment. A drill at half past midnight is stored as
 * half past ten the evening before in London, and a page that took the day off that string put the
 * drill on the wrong day for everybody east of it. Anything that needs the day of a moment, to look
 * something up by it or to hand it back as a date, asks here.
 */
export function toIsoDate(date: Date): string {
    return `${date.getFullYear()}-${pad2(date.getMonth() + 1)}-${pad2(date.getDate())}`
}

/** Today where the reader stands, as `yyyy-MM-dd`. */
export function todayIsoDate(): string {
    return toIsoDate(new Date())
}

/**
 * The calendar date a moment falls on where the station stands, as `yyyy-MM-dd`.
 *
 * <p>This is the day everything filed against an appointment is filed under: the server reads the
 * day off the station's clock, and a reader in another zone, or in the same zone late enough in the
 * evening, is already on the next one. Asking the reader's clock instead puts the page on a day
 * nothing is filed under, and every list made from the appointment comes out empty.
 *
 * <p>Falls back to the reader's own day when the station keeps no timezone, which is what the
 * server falls back to as well.
 */
export function stationDayOf(moment: Date, timezone?: string | null): string {
    if (!timezone) return toIsoDate(moment)
    try {
        return new Intl.DateTimeFormat('en-CA', {
            timeZone: timezone,
            year: 'numeric',
            month: '2-digit',
            day: '2-digit',
        }).format(moment)
    } catch {
        return toIsoDate(moment)
    }
}

/** Today where the station stands, as `yyyy-MM-dd`. */
export function stationToday(timezone?: string | null): string {
    return stationDayOf(new Date(), timezone)
}

/**
 * The time of day a moment shows where the station stands, as `HH:mm`.
 *
 * <p>Sorts and compares as it reads, which is what makes it the thing to ask when the question is
 * whether today's appointment is over yet.
 */
export function stationClock(moment: Date, timezone?: string | null): string {
    if (!timezone) return `${pad2(moment.getHours())}:${pad2(moment.getMinutes())}`
    try {
        return new Intl.DateTimeFormat('en-GB', {
            timeZone: timezone,
            hour: '2-digit',
            minute: '2-digit',
            hour12: false,
        }).format(moment)
    } catch {
        return `${pad2(moment.getHours())}:${pad2(moment.getMinutes())}`
    }
}

/**
 * A moment as a `datetime-local` field holds it, which is `yyyy-MM-ddTHH:mm` on the reader's own
 * clock. Returns an empty string when there is nothing, which is what an empty field holds.
 *
 * <p>The field has no time zone: whatever stands in it is read back as local time. Putting the
 * stored moment in unchanged therefore shows the London clock and, once saved again, moves the
 * value by the difference every single time.
 */
export function instantToLocalInput(iso?: string | null): string {
    if (!iso) return ''
    const parsed = new Date(iso)
    if (Number.isNaN(parsed.getTime())) return ''
    return `${toIsoDate(parsed)}T${pad2(parsed.getHours())}:${pad2(parsed.getMinutes())}`
}

/**
 * The moment a `datetime-local` field holds, as a stored instant. Returns an empty string when the
 * field holds nothing or something no clock could read.
 *
 * <p>The inverse of {@link instantToLocalInput}: what stands in the field is the reader's own clock,
 * so it is read as local time and only then turned into the moment that is stored.
 */
export function localInputToInstant(value?: string | null): string {
    if (!value) return ''
    const parsed = new Date(value)
    if (Number.isNaN(parsed.getTime())) return ''
    return parsed.toISOString()
}

/**
 * The end of a span whose start was moved, moved by as much, so the span stays as long as it was.
 * Each moment may be a stored instant or a `datetime-local` value.
 *
 * <p>A drill moved to the next day still runs three hours, and an end that stayed behind would only
 * ask to be corrected by hand. The length is counted on the clock rather than the calendar, so a span
 * across a change to or from summer time keeps its hours.
 *
 * @param previousStart the start before it was moved
 * @param start         the start now entered
 * @param end           the end that belonged to the previous start
 * @returns the moved end as an instant, or nothing where one of the three cannot be read
 */
export function endFollowingStart(previousStart: string, start: string, end: string): string {
    const before = new Date(previousStart).getTime()
    const after = new Date(start).getTime()
    const ends = new Date(end).getTime()
    if ([before, after, ends].some(Number.isNaN)) return ''
    return new Date(ends + after - before).toISOString()
}

/**
 * A time of day, `HH:mm`, placed on the day another moment falls on, as a stored instant.
 *
 * <p>This is how a time typed beside a member reaches the sheet it belongs to. Reading it onto
 * today instead is what once moved an arrival written on last week's sheet a week forward, and made
 * every hour counted from it wrong.
 */
export function timeOnDayOf(day: string | null | undefined, time: string): string {
    if (!time) return ''
    const base = day ? new Date(day) : new Date()
    if (Number.isNaN(base.getTime())) return ''
    const moment = new Date(`${toIsoDate(base)}T${time}`)
    if (Number.isNaN(moment.getTime())) return ''
    return moment.toISOString()
}

/**
 * Formats a byte count as a compact human-readable size (`B`, `KB`, `MB`), using one decimal
 * place for the kilobyte and megabyte ranges.
 */
export function formatSize(bytes: number): string {
    if (bytes < 1024) return `${bytes} B`
    if (bytes < 1024 * 1024) return `${(bytes / 1024).toFixed(1)} KB`
    return `${(bytes / 1024 / 1024).toFixed(1)} MB`
}

/** The parts of a place, as far as they are known. */
export interface Place {
    addressLine?: string | null
    city?: string | null
    country?: string | null
}

/** A place as one line, from the parts it has: `Hauptstraße 1, Musterstadt, Deutschland`. */
export function placeLine(place: Place): string {
    return [place.addressLine, place.city, place.country].filter(Boolean).join(', ')
}
