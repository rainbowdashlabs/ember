/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.event.events;

import dev.chojo.ember.event.DomainEvent;

import java.util.UUID;

/**
 * A station asked to join a federation group that a station here manages.
 *
 * @param stationId             the managing station here
 * @param groupUid              the group
 * @param groupName             the group's name
 * @param requestingStationName the asking station's name
 */
public record FederationGroupRequestReceived(
        int stationId, UUID groupUid, String groupName, String requestingStationName) implements DomainEvent {}
