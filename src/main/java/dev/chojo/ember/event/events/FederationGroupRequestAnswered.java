/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.event.events;

import dev.chojo.ember.event.DomainEvent;

import java.util.UUID;

/**
 * A federation group answered the request of a station here to join it.
 *
 * @param stationId the asking station
 * @param groupUid  the group
 * @param groupName the group's name
 * @param accepted  whether the station got in
 */
public record FederationGroupRequestAnswered(int stationId, UUID groupUid, String groupName, boolean accepted)
        implements DomainEvent {}
