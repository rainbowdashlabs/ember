/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/**
 * What a financial year is called. It is named after the calendar year it starts in: `2026` for one
 * starting in January, `2026/27` for one starting in any later month and so running into the next.
 *
 * @param year       the calendar year it starts in
 * @param startMonth the month the station's financial years start in, 1 to 12
 */
export function financialYearLabel(year: number, startMonth: number): string {
    if (startMonth === 1) return String(year)
    return `${year}/${String((year + 1) % 100).padStart(2, '0')}`
}

/**
 * The financial year a day falls in, named after the calendar year it starts in.
 *
 * @param day        the day, as an ISO date
 * @param startMonth the month the station's financial years start in, 1 to 12
 */
export function financialYearOf(day: string, startMonth: number): number {
    const year = Number(day.slice(0, 4))
    const month = Number(day.slice(5, 7))
    return month < startMonth ? year - 1 : year
}

/**
 * A booking as its stamp and the invoice it paid name it: the name of its financial year and its
 * number four digits wide, `2026-0007` or `2026/27-0007`.
 *
 * @param year       the financial year, named after the calendar year it starts in
 * @param number     the booking's number within that year
 * @param startMonth the month the station's financial years start in, 1 to 12
 */
export function bookingReference(year: number, number: number, startMonth: number): string {
    return `${financialYearLabel(year, startMonth)}-${String(number).padStart(4, '0')}`
}
