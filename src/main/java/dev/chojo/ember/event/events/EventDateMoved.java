/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.event.events;

import dev.chojo.ember.event.DomainEvent;

import java.time.LocalDate;

/**
 * A one-off appointment moved to another day, taking its sign-ups along.
 *
 * @param stationId the station the appointment belongs to
 * @param eventId   the appointment
 * @param from      the day it was on
 * @param to        the day it is on now
 */
public record EventDateMoved(int stationId, int eventId, LocalDate from, LocalDate to) implements DomainEvent {}
