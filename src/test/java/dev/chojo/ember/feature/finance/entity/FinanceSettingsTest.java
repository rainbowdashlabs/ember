/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Which financial year a day falls in. */
class FinanceSettingsTest {

    /** By default the financial year is the calendar year. */
    @Test
    void theDefaultYearIsTheCalendarYear() {
        var year = FinanceSettings.DEFAULTS.yearOf(LocalDate.of(2026, 12, 31));

        assertEquals(new FinancialYear(2026, LocalDate.of(2026, 1, 1), LocalDate.of(2027, 1, 1)), year);
    }

    /** A year starting in July is named after the calendar year it starts in. */
    @Test
    void aYearStartingInJulyIsNamedByItsStart() {
        var settings = new FinanceSettings(7, BudgetVisibility.ACCOUNT_READERS);

        assertEquals(2025, settings.yearOf(LocalDate.of(2026, 6, 30)).year());
        assertEquals(2026, settings.yearOf(LocalDate.of(2026, 7, 1)).year());
        var year = settings.yearNamed(2026);
        assertTrue(year.contains(LocalDate.of(2027, 6, 30)));
        assertFalse(year.contains(LocalDate.of(2027, 7, 1)));
        assertFalse(year.contains(LocalDate.of(2026, 6, 30)));
    }
}
