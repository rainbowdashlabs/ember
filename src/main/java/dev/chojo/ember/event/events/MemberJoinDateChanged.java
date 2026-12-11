/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.event.events;

import dev.chojo.ember.event.DomainEvent;

/**
 * The day a member joined a station was set anew, which can move them into or out of what the station asks of them
 * from that day on.
 *
 * @param stationId the station
 * @param memberId  the member
 */
public record MemberJoinDateChanged(int stationId, int memberId) implements DomainEvent {}
