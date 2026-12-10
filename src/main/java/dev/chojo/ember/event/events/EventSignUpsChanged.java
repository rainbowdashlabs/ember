/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.event.events;

import dev.chojo.ember.event.DomainEvent;

import java.time.LocalDate;
import java.util.List;

/**
 * The sign-ups of some members to an appointment changed without each answer being recorded on its own: places a
 * question of the appointment gave or took back, or places withdrawn on dates the appointment no longer falls on.
 *
 * @param stationId the station the appointment belongs to
 * @param eventId   the appointment
 * @param signUps   the members and dates whose sign-ups changed
 */
public record EventSignUpsChanged(int stationId, int eventId, List<SignUp> signUps) implements DomainEvent {

    public EventSignUpsChanged {
        signUps = List.copyOf(signUps);
    }

    /**
     * One member's sign-up for one date.
     *
     * @param memberId the member
     * @param date     the date
     */
    public record SignUp(int memberId, LocalDate date) {}
}
