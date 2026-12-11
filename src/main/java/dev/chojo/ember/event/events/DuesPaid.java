/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.event.events;

import dev.chojo.ember.event.DomainEvent;

/**
 * The payments on a member's dues now add up to what they owe.
 *
 * @param stationId the station
 * @param entryId   the dues
 * @param memberId  the member
 * @param planName  what the plan of the dues is called
 * @param kind      what kind of dues the plan asks, the name of a {@code DuesKind}
 */
public record DuesPaid(int stationId, int entryId, int memberId, String planName, String kind) implements DomainEvent {}
