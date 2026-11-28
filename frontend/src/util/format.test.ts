/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {afterEach, beforeEach, describe, expect, it} from 'vitest'
import {
    dateToInstant,
    endFollowingStart,
    formatDate,
    formatDateLong,
    formatDateTime,
    formatDateTimeLong,
    formatDayMonth,
    formatDaySpan,
    formatTime,
    formatWeekdayDate,
    instantToDate,
    instantToLocalInput,
    localInputToInstant,
    placeLine,
    isoWeekday,
    shiftIsoDate,
    stationClock,
    stationDayOf,
    stationToday,
    timeOnDayOf,
    todayIsoDate,
    toIsoDate,
    utcDayOf,
} from './format'

const originalZone = process.env.TZ

function readingFrom(zone: string) {
    process.env.TZ = zone
}

beforeEach(() => readingFrom('Europe/Berlin'))
afterEach(() => {
    process.env.TZ = originalZone
})

/**
 * A calendar date and an instant look interchangeable and are not. Handed a bare calendar date,
 * an endpoint expecting an instant refuses the whole request, so the due date a person typed never
 * arrives and nothing on the screen shows that. These two carry the value across that seam.
 */
describe('a calendar date and an instant', () => {
    it('turns what a date field holds into a full instant', () => {
        expect(dateToInstant('2026-03-17')).toBe('2026-03-17T00:00:00.000Z')
    })

    it('has nothing to send when the field is empty', () => {
        expect(dateToInstant('')).toBeNull()
        expect(dateToInstant(null)).toBeNull()
        expect(dateToInstant(undefined)).toBeNull()
    })

    it('refuses to invent an instant out of something that is not a date', () => {
        expect(dateToInstant('irgendwann')).toBeNull()
    })

    it('puts a stored instant back into a date field', () => {
        expect(instantToDate('2026-03-17T00:00:00.000Z')).toBe('2026-03-17')
    })

    it('leaves the date field empty when there is nothing stored', () => {
        expect(instantToDate(null)).toBe('')
        expect(instantToDate('kein Datum')).toBe('')
    })

    it('survives the round trip a form makes of it', () => {
        expect(instantToDate(dateToInstant('2026-12-24'))).toBe('2026-12-24')
    })
})

describe('the day a value names', () => {
    it('writes a moment as the day it falls on where the reader stands', () => {
        expect(formatDate('2026-10-12T18:00:00Z')).toBe('12.10.2026')
    })

    /**
     * A calendar date is that date everywhere. Read as a moment it is midnight in London, which is
     * still the day before anywhere west of it, and a birthday shown a day early is the visible end
     * of that.
     */
    it('leaves a plain calendar date alone wherever it is read', () => {
        expect(formatDate('2026-10-12')).toBe('12.10.2026')
        readingFrom('America/New_York')
        expect(formatDate('2026-10-12')).toBe('12.10.2026')
        readingFrom('Pacific/Auckland')
        expect(formatDate('2026-10-12')).toBe('12.10.2026')
    })

    it('drops the year where a card has no room for it', () => {
        expect(formatDayMonth('2026-10-12')).toBe('12.10.')
        expect(formatDayMonth(null)).toBe('')
    })

    it('says nothing about a value that is not a date', () => {
        expect(formatDate('')).toBe('')
        expect(formatDate(null)).toBe('')
        expect(formatDate('irgendwann')).toBe('')
    })

    it('puts the weekday in front where a single day is named', () => {
        expect(formatWeekdayDate('2026-10-12')).toBe('Montag, 12.10.2026')
        expect(formatWeekdayDate('2026-10-12', 'short')).toBe('Mo., 12.10.2026')
    })

    it('writes an appointment over several days with a clock at each end', () => {
        expect(formatDaySpan('2027-07-11', '08:00', '2027-07-17', '16:00'))
            .toBe('Sonntag, 11.07.2027 08:00 – Samstag, 17.07.2027 16:00')
    })

    it('writes a long date for editorial pages', () => {
        expect(formatDateLong('2026-07-27')).toBe('27. Juli 2026')
    })
})

describe('the clock a value shows', () => {
    it('reads a stored moment on the clock of whoever is looking', () => {
        expect(formatTime('2026-10-12T18:00:00Z')).toBe('20:00')
        readingFrom('UTC')
        expect(formatTime('2026-10-12T18:00:00Z')).toBe('18:00')
    })

    it('shortens a plain clock reading that carries no zone at all', () => {
        expect(formatTime('18:00:00')).toBe('18:00')
        expect(formatTime('9:05')).toBe('09:05')
    })

    it('says nothing where there is no time', () => {
        expect(formatTime('')).toBe('')
        expect(formatTime(null)).toBe('')
        expect(formatTime('abends')).toBe('')
    })

    it('writes the day and the clock together', () => {
        expect(formatDateTime('2026-10-12T18:00:00Z')).toBe('12.10.2026, 20:00')
    })
})

/**
 * The evening appointment that has already turned over in London. Everything that asked the stored
 * string for its day put such an appointment on the day before, which is a day out on the calendar,
 * in the list of who signed up, and in every lookup keyed by the date.
 */
describe('an appointment late in the evening', () => {
    const lateInTheEvening = '2026-10-12T22:30:00Z'

    it('falls on the day the reader is living through, not the one in London', () => {
        expect(toIsoDate(new Date(lateInTheEvening))).toBe('2026-10-13')
        expect(formatDate(lateInTheEvening)).toBe('13.10.2026')
        expect(formatWeekdayDate(lateInTheEvening)).toBe('Dienstag, 13.10.2026')
        expect(formatTime(lateInTheEvening)).toBe('00:30')
    })

    it('and on the day before for a reader who is still on the twelfth', () => {
        readingFrom('UTC')
        expect(toIsoDate(new Date(lateInTheEvening))).toBe('2026-10-12')
        expect(formatTime(lateInTheEvening)).toBe('22:30')
    })

    it('goes into an editable field on the reader\'s own clock', () => {
        expect(instantToLocalInput(lateInTheEvening)).toBe('2026-10-13T00:30')
        expect(instantToLocalInput(null)).toBe('')
        expect(instantToLocalInput('irgendwann')).toBe('')
    })

    it('survives the round trip an editable field makes of it', () => {
        const backOut = new Date(instantToLocalInput(lateInTheEvening)).toISOString()
        expect(backOut).toBe('2026-10-12T22:30:00.000Z')
    })
})

/**
 * The day an appointment is filed under is the station's, and nobody else's. The sign-ups, the
 * absences and the gear claimed for a date are all looked up by it, so a page that asks its own
 * clock instead asks for a day nothing is filed under and comes back with nothing at all.
 */
describe('the day an appointment is filed under', () => {
    const halfPastTenInBerlin = '2026-10-12T20:30:00Z'

    it('is the station\'s day, whatever day the reader is on', () => {
        readingFrom('Pacific/Auckland')
        expect(stationDayOf(new Date(halfPastTenInBerlin), 'Europe/Berlin')).toBe('2026-10-12')
        expect(toIsoDate(new Date(halfPastTenInBerlin))).toBe('2026-10-13')
    })

    it('stays the station\'s day for a reader sitting behind it', () => {
        readingFrom('America/New_York')
        expect(stationDayOf(new Date(halfPastTenInBerlin), 'Europe/Berlin')).toBe('2026-10-12')
    })

    it('rolls over with the station and not with the stored moment', () => {
        const justAfterMidnightInBerlin = '2026-10-12T22:30:00Z'
        expect(stationDayOf(new Date(justAfterMidnightInBerlin), 'Europe/Berlin')).toBe('2026-10-13')
        expect(instantToDate(justAfterMidnightInBerlin)).toBe('2026-10-12')
    })

    it('falls back to the reader where the station keeps no clock', () => {
        readingFrom('Europe/Berlin')
        expect(stationDayOf(new Date(halfPastTenInBerlin), null)).toBe('2026-10-12')
        expect(stationDayOf(new Date(halfPastTenInBerlin), 'Nirgendwo/Nirgends')).toBe('2026-10-12')
        expect(stationToday('Europe/Berlin')).toBe(todayIsoDate())
    })

    it('reads the clock off the station too, so an appointment ends when it ends there', () => {
        readingFrom('Pacific/Auckland')
        expect(stationClock(new Date(halfPastTenInBerlin), 'Europe/Berlin')).toBe('22:30')
        expect(stationClock(new Date(halfPastTenInBerlin), null)).toBe('09:30')
    })
})

/**
 * A time typed beside a member belongs to the day its sheet runs on. Read onto today instead, an
 * arrival written on an older sheet moved forward by however long ago that sheet was, and every hour
 * counted from it came out wrong.
 */
describe('a moment on the day a sheet runs on', () => {
    it('reads what a datetime field holds as the reader\'s own clock', () => {
        expect(localInputToInstant('2026-10-13T00:30')).toBe('2026-10-12T22:30:00.000Z')
        expect(localInputToInstant('')).toBe('')
        expect(localInputToInstant(null)).toBe('')
        expect(localInputToInstant('irgendwann')).toBe('')
    })

    it('puts a time of day on the day another moment falls on', () => {
        expect(timeOnDayOf('2026-03-17T17:00:00.000Z', '20:15')).toBe('2026-03-17T19:15:00.000Z')
    })

    it('takes the day from the reader\'s clock and not from the stored one', () => {
        expect(timeOnDayOf('2026-10-12T22:30:00.000Z', '09:00')).toBe('2026-10-13T07:00:00.000Z')
    })

    it('has nothing to say without a time', () => {
        expect(timeOnDayOf('2026-03-17T17:00:00.000Z', '')).toBe('')
        expect(timeOnDayOf('irgendwann', '20:15')).toBe('')
    })
})

/**
 * A public page is written twice, once by the server and once again by the browser, and neither
 * machine stands where the reader does. Written on whichever clock happened to run, an article
 * updated late in the evening carried one date into the page a crawler reads and another into the
 * page the reader sees a moment later, and the browser reported it in as many words.
 */
describe('a date on a page written where no reader can be asked', () => {
    const lateOnTheTwentyFourth = '2026-09-24T21:21:00Z'

    it('is written on the station\'s clock, not on the clock of whoever rendered it', () => {
        readingFrom('Asia/Dubai')
        expect(formatDateTime(lateOnTheTwentyFourth, 'Europe/Berlin')).toBe('24.09.2026, 23:21')
        expect(formatDateTime(lateOnTheTwentyFourth)).toBe('25.09.2026, 01:21')
    })

    it('comes out the same on the server and in the browser, which is the whole point', () => {
        readingFrom('UTC')
        const asTheServerWroteIt = formatDateTime(lateOnTheTwentyFourth, 'Europe/Berlin')
        readingFrom('Asia/Dubai')
        expect(formatDateTime(lateOnTheTwentyFourth, 'Europe/Berlin')).toBe(asTheServerWroteIt)
    })

    it('reads the day, the weekday and the clock all off that one station', () => {
        readingFrom('Asia/Dubai')
        expect(formatDate(lateOnTheTwentyFourth, 'Europe/Berlin')).toBe('24.09.2026')
        expect(formatDayMonth(lateOnTheTwentyFourth, 'Europe/Berlin')).toBe('24.09.')
        expect(formatDateLong(lateOnTheTwentyFourth, 'Europe/Berlin')).toBe('24. September 2026')
        expect(formatWeekdayDate(lateOnTheTwentyFourth, 'short', 'Europe/Berlin')).toBe('Do., 24.09.2026')
        expect(formatTime(lateOnTheTwentyFourth, 'Europe/Berlin')).toBe('23:21')
    })

    it('writes a long date and a short clock together for the blocks with room for it', () => {
        readingFrom('Asia/Dubai')
        const written = formatDateTimeLong(lateOnTheTwentyFourth, 'Europe/Berlin')
        expect(written).toContain('24. September 2026')
        expect(written).toContain('23:21')
    })

    /**
     * A calendar date stands for that day everywhere and has no clock to be read on. Auckland is
     * thirteen hours ahead of London in October, so its midnight is the afternoon before in Berlin,
     * and a zone applied to it would move a birthday a day back for everybody reading from there.
     */
    it('leaves a bare calendar date on its own day, whatever clock is named', () => {
        readingFrom('Pacific/Auckland')
        expect(formatDate('2026-10-12', 'Europe/Berlin')).toBe('12.10.2026')
        expect(formatDayMonth('2026-10-12', 'Europe/Berlin')).toBe('12.10.')
        expect(formatDateLong('2026-10-12', 'Europe/Berlin')).toBe('12. Oktober 2026')
        expect(formatWeekdayDate('2026-10-12', 'long', 'Europe/Berlin')).toBe('Montag, 12.10.2026')
    })

    it('falls back to the reader for a clock no runtime knows', () => {
        readingFrom('Europe/Berlin')
        expect(formatDateTime(lateOnTheTwentyFourth, 'Nirgendwo/Nirgends')).toBe('24.09.2026, 23:21')
        expect(formatTime(lateOnTheTwentyFourth, 'Nirgendwo/Nirgends')).toBe('23:21')
    })

    it('is the reader\'s own clock where no station names one, as every caller had it before', () => {
        readingFrom('Europe/Berlin')
        expect(formatDateTime(lateOnTheTwentyFourth, null)).toBe('24.09.2026, 23:21')
        expect(formatDate(lateOnTheTwentyFourth, undefined)).toBe('24.09.2026')
        expect(formatTime(lateOnTheTwentyFourth, null)).toBe('23:21')
    })
})

describe('today', () => {
    it('is the day the reader is living through', () => {
        const now = new Date()
        expect(todayIsoDate()).toBe(
            `${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, '0')}-${String(now.getDate()).padStart(2, '0')}`)
    })
})

/**
 * Half an hour before midnight UTC it is already half past midnight in Berlin. A day cut off the
 * stored moment is the day before the one the station is living through, which is what made pages
 * and stories go wrong late in the evening.
 */
describe('half an hour before midnight UTC', () => {
    const halfPastElevenUtc = new Date('2026-11-10T23:30:00Z')

    it('is already the next day at the station', () => {
        readingFrom('UTC')
        expect(stationDayOf(halfPastElevenUtc, 'Europe/Berlin')).toBe('2026-11-11')
        expect(utcDayOf(halfPastElevenUtc)).toBe('2026-11-10')
    })

    it('is the next day for a reader in Berlin too', () => {
        expect(toIsoDate(halfPastElevenUtc)).toBe('2026-11-11')
    })
})

describe('the UTC day of a moment', () => {
    it('is the day a moment made at midnight UTC stands for, whoever reads it', () => {
        readingFrom('Pacific/Auckland')
        expect(utcDayOf(new Date('2026-03-01T00:00:00Z'))).toBe('2026-03-01')
        readingFrom('America/New_York')
        expect(utcDayOf(new Date('2026-03-01T00:00:00Z'))).toBe('2026-03-01')
    })

    it('writes a short year out in four digits, as a date field holds it', () => {
        expect(utcDayOf(new Date(Date.UTC(900, 0, 5)))).toBe('0900-01-05')
    })
})

describe('the weekday of a calendar date', () => {
    it('counts Monday as one and Sunday as seven', () => {
        expect(isoWeekday('2026-11-30')).toBe(1)
        expect(isoWeekday('2026-11-29')).toBe(7)
    })
})

describe('a calendar date moved by days', () => {
    it('moves forward and back across months and years', () => {
        expect(shiftIsoDate('2026-12-30', 3)).toBe('2027-01-02')
        expect(shiftIsoDate('2026-03-01', -1)).toBe('2026-02-28')
        expect(shiftIsoDate('2028-03-01', -1)).toBe('2028-02-29')
        expect(shiftIsoDate('2026-10-12', 0)).toBe('2026-10-12')
    })

    it('counts calendar days across a change of summer time, wherever the reader is', () => {
        readingFrom('Europe/Berlin')
        expect(shiftIsoDate('2026-10-24', 2)).toBe('2026-10-26')
        readingFrom('Pacific/Auckland')
        expect(shiftIsoDate('2026-03-28', 2)).toBe('2026-03-30')
    })
})

describe('placeLine', () => {
    it('writes every known part of a place on one line', () => {
        expect(placeLine({addressLine: 'Hauptstraße 1', city: 'Musterstadt', country: 'Deutschland'}))
            .toBe('Hauptstraße 1, Musterstadt, Deutschland')
    })

    it('leaves out the parts that are missing or empty', () => {
        expect(placeLine({addressLine: null, city: 'Musterstadt', country: ''})).toBe('Musterstadt')
        expect(placeLine({})).toBe('')
    })
})

describe('endFollowingStart', () => {
    it('moves a stored end by as much as its start', () => {
        expect(endFollowingStart('2026-03-17T17:00:00.000Z', '2026-03-18T16:00:00.000Z', '2026-03-17T21:00:00.000Z'))
            .toBe('2026-03-18T20:00:00.000Z')
    })

    it('answers nothing where a moment cannot be read', () => {
        expect(endFollowingStart('', '2026-03-18T16:00:00.000Z', '2026-03-17T21:00:00.000Z')).toBe('')
    })
})
