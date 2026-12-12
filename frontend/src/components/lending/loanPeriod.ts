/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {shiftIsoDate} from '@/util/format'

/**
 * The last day a loan starting on a day may run to, or nothing where the first day or the bound is missing.
 *
 * @param dateFrom    the loan's first day
 * @param longestDays the days a loan lasts at most
 */
export function lastAllowedDay(dateFrom: string | null | undefined, longestDays: number | null | undefined): string | undefined {
    return dateFrom && longestDays ? shiftIsoDate(dateFrom, longestDays - 1) : undefined
}
