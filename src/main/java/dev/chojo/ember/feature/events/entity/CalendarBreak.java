/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.events.entity;

import java.time.LocalDate;

/**
 * One all-day entry of a calendar file.
 *
 * @param uid       what the calendar recognises the entry by, unique among the entries of one file
 * @param name      its title
 * @param startDate its first day
 * @param endDate   its last day, inclusive, unlike the end a calendar file writes
 */
public record CalendarBreak(String uid, String name, LocalDate startDate, LocalDate endDate) {

    /**
     * Whether another entry stands for the same break, whatever its identifier.
     *
     * @param other the other entry
     * @return true for the same name and days
     */
    public boolean isSameBreak(CalendarBreak other) {
        return name.equals(other.name) && startDate.equals(other.startDate) && endDate.equals(other.endDate);
    }
}
