/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import java.time.LocalDate;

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
}
