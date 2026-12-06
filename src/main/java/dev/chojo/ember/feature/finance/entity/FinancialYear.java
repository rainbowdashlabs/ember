/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import java.time.LocalDate;
import java.util.Locale;

/**
 * One financial year of a station.
 *
 * @param year  its name, the calendar year it starts in
 * @param start its first day
 * @param end   the first day after it
 */
public record FinancialYear(int year, LocalDate start, LocalDate end) {

    /**
     * Whether a day falls in this year.
     *
     * @param day the day
     * @return true from the first day up to, not including, the end
     */
    public boolean contains(LocalDate day) {
        return !day.isBefore(start) && day.isBefore(end);
    }

    /**
     * The name a financial year is shown by: the calendar year for a year starting in January, otherwise both calendar
     * years it spans, such as 2026/27 or 2026-27.
     *
     * @param startMonth the month the financial year starts in
     * @param year       the calendar year it starts in
     * @param separator  what stands between the two years
     * @return the label
     */
    public static String label(int startMonth, int year, char separator) {
        if (startMonth == 1) return String.valueOf(year);
        return year + String.valueOf(separator) + String.format(Locale.ROOT, "%02d", (year + 1) % 100);
    }
}
