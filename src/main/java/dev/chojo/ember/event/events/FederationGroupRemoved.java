/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.event.events;

import dev.chojo.ember.event.DomainEvent;

/**
 * A station here was removed from a federation group by one of its managers.
 *
 * @param stationId the removed station
 * @param groupName the group's name
 */
public record FederationGroupRemoved(int stationId, String groupName) implements DomainEvent {}
