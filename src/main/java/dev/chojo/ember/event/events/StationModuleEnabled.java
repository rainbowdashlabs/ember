/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.event.events;

import dev.chojo.ember.event.DomainEvent;
import dev.chojo.ember.feature.station.entity.StationModule;

/**
 * A station switched one of its modules on that was off until now.
 *
 * <p>Raised by both ways a station switches modules, one at a time on its modules page and all at once in the setup
 * wizard, and only for a module that actually changed. A module the station switches on while its cluster denies it
 * still counts: the station's own choice is what changed.
 *
 * @param stationId the station
 * @param module    the module now switched on
 */
public record StationModuleEnabled(int stationId, StationModule module) implements DomainEvent {}
