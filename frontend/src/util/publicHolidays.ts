/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {shiftIsoDate} from '@/util/format'

/** The German federal states by their two letter code. */
export type GermanState =
    | 'BW' | 'BY' | 'BE' | 'BB' | 'HB' | 'HH' | 'HE' | 'MV' | 'NI' | 'NW' | 'RP' | 'SL' | 'SN' | 'ST' | 'SH' | 'TH'

/** A public holiday, named by the key its label is stored under. */
export interface PublicHoliday {
    key: string
    date: string
}

interface HolidayRule {
    key: string
    /** The day in a year, or nothing where the holiday does not exist in it. */
    dateIn: (year: number) => string | null
    /** The states keeping it, or nothing where all of them do. */
    states?: readonly GermanState[]
}

function on(monthAndDay: string) {
    return (year: number) => `${year}-${monthAndDay}`
}

function onlyOn(date: string) {
    return (year: number) => (date.startsWith(`${year}-`) ? date : null)
}

function fromEaster(days: number) {
    return (year: number) => shiftIsoDate(easterSunday(year), days)
}

/** Easter Sunday of a year in the Gregorian calendar, by the anonymous Gregorian algorithm. */
export function easterSunday(year: number): string {
    const a = year % 19
    const b = Math.floor(year / 100)
    const c = year % 100
    const d = Math.floor(b / 4)
    const g = Math.floor((8 * b + 13) / 25)
    const h = (19 * a + b - d - g + 15) % 30
    const l = (32 + 2 * (b % 4) + 2 * Math.floor(c / 4) - h - (c % 4)) % 7
    const m = Math.floor((a + 11 * h + 22 * l) / 451)
    const monthAndDay = h + l - 7 * m + 114
    const month = String(Math.floor(monthAndDay / 31)).padStart(2, '0')
    const day = String((monthAndDay % 31) + 1).padStart(2, '0')
    return `${year}-${month}-${day}`
}

/** The Wednesday before 23 November. */
function repentanceDay(year: number): string {
    const lastPossible = new Date(Date.UTC(year, 10, 22))
    const daysPastWednesday = (lastPossible.getUTCDay() + 4) % 7
    return shiftIsoDate(`${year}-11-22`, -daysPastWednesday)
}

const RULES: readonly HolidayRule[] = [
    {key: 'newYear', dateIn: on('01-01')},
    {key: 'epiphany', dateIn: on('01-06'), states: ['BW', 'BY', 'ST']},
    {key: 'womensDay', dateIn: on('03-08'), states: ['BE', 'MV']},
    {key: 'goodFriday', dateIn: fromEaster(-2)},
    {key: 'easterSunday', dateIn: fromEaster(0), states: ['BB']},
    {key: 'easterMonday', dateIn: fromEaster(1)},
    {key: 'labourDay', dateIn: on('05-01')},
    {key: 'liberationDay', dateIn: onlyOn('2025-05-08'), states: ['BE']},
    {key: 'ascension', dateIn: fromEaster(39)},
    {key: 'whitSunday', dateIn: fromEaster(49), states: ['BB']},
    {key: 'whitMonday', dateIn: fromEaster(50)},
    {key: 'corpusChristi', dateIn: fromEaster(60), states: ['BW', 'BY', 'HE', 'NW', 'RP', 'SL']},
    {key: 'uprisingDay', dateIn: onlyOn('2028-06-17'), states: ['BE']},
    {key: 'assumption', dateIn: on('08-15'), states: ['SL']},
    {key: 'childrensDay', dateIn: on('09-20'), states: ['TH']},
    {key: 'germanUnity', dateIn: on('10-03')},
    {key: 'reformation', dateIn: on('10-31'), states: ['BB', 'HB', 'HH', 'MV', 'NI', 'SH', 'SN', 'ST', 'TH']},
    {key: 'allSaints', dateIn: on('11-01'), states: ['BW', 'BY', 'NW', 'RP', 'SL']},
    {key: 'repentance', dateIn: repentanceDay, states: ['SN']},
    {key: 'christmasDay', dateIn: on('12-25')},
    {key: 'boxingDay', dateIn: on('12-26')},
]

/**
 * The public holidays of a German state in a year, in order of their date.
 *
 * <p>Worked out here rather than read from a directory, since they follow from the law and the date
 * of Easter. Holidays kept only by some municipalities of a state, such as the Assumption in parts of
 * Bavaria, are left out: the state alone does not decide them.
 */
export function publicHolidays(state: GermanState, year: number): PublicHoliday[] {
    return RULES
        .filter(rule => !rule.states || rule.states.includes(state))
        .flatMap(rule => {
            const date = rule.dateIn(year)
            return date ? [{key: rule.key, date}] : []
        })
        .sort((a, b) => a.date.localeCompare(b.date))
}
