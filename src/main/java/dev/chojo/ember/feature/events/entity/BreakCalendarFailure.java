/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.events.entity;

import dev.chojo.ember.api.refusal.EventRefusal;
import dev.chojo.ember.api.refusal.Refusal;

import java.util.Arrays;

/** Why the breaks of a calendar could not be taken over. */
public enum BreakCalendarFailure {
    /** The address is not a public HTTPS one. */
    ADDRESS_REFUSED(EventRefusal.BREAK_CALENDAR_ADDRESS_REFUSED),
    /** Nothing usable came back from the address in time. */
    UNREACHABLE(EventRefusal.BREAK_CALENDAR_UNREACHABLE),
    /** What came back is no calendar. */
    UNREADABLE(EventRefusal.BREAK_CALENDAR_UNREADABLE),
    /** The calendar is larger than one of holidays ever is. */
    TOO_LARGE(EventRefusal.BREAK_CALENDAR_TOO_LARGE),
    /** The calendar holds no entry that can become a break. */
    EMPTY(EventRefusal.BREAK_CALENDAR_EMPTY);

    private final EventRefusal refusal;

    BreakCalendarFailure(EventRefusal refusal) {
        this.refusal = refusal;
    }

    /** How somebody waiting for the calendar is answered. */
    public EventRefusal refusal() {
        return refusal;
    }

    /**
     * The failure behind a refusal of reading or fetching a calendar.
     *
     * @param refusal the refusal
     * @return the failure, {@link #UNREACHABLE} for a refusal that belongs to none
     */
    public static BreakCalendarFailure of(Refusal refusal) {
        return Arrays.stream(values())
                .filter(failure -> failure.refusal == refusal)
                .findFirst()
                .orElse(UNREACHABLE);
    }
}
