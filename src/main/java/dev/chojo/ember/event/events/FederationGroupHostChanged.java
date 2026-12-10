/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.event.events;

import dev.chojo.ember.event.DomainEvent;

import java.util.UUID;

/**
 * Another station hosts a federation group a station here is a member of.
 *
 * @param stationId       the member station
 * @param groupUid        the group
 * @param groupName       the group's name
 * @param hostStationName the name of the station hosting it now
 */
public record FederationGroupHostChanged(int stationId, UUID groupUid, String groupName, String hostStationName)
        implements DomainEvent {}
