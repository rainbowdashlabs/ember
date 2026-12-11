/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.event.events;

import dev.chojo.ember.event.DomainEvent;

import java.util.List;

/**
 * The due date of a standing fee's period has passed and some members still owe; each is reminded once, with where
 * to pay.
 *
 * @param stationId the station
 * @param planId    the period
 * @param planName  what the period is called
 * @param kind      what kind of dues the period asks, the name of a {@code DuesKind}
 * @param owed      what each member still owes and where to pay it
 */
public record DuesOverdue(int stationId, int planId, String planName, String kind, List<DuesOwed.Owed> owed)
        implements DomainEvent {}
