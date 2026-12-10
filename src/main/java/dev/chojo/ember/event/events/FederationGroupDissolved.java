/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.event.events;

import dev.chojo.ember.event.DomainEvent;

/**
 * A federation group a station here was a member of was dissolved.
 *
 * @param stationId the member station
 * @param groupName the group's name
 */
public record FederationGroupDissolved(int stationId, String groupName) implements DomainEvent {}
