/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.service;

import dev.chojo.ember.feature.lending.repository.RentalSettingsRepository;
import dev.chojo.ember.feature.station.entity.StationModule;
import dev.chojo.ember.feature.station.service.ModuleAvailability;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

/**
 * Whether a station rents out to the public right now: its rental is switched on in its settings, and the module
 * is not off, by itself, by the lending it belongs to or by the station's cluster.
 */
@Singleton
public class RentalOpenness {
    private final RentalSettingsRepository settings;
    private final ModuleAvailability modules;

    @Inject
    public RentalOpenness(RentalSettingsRepository settings, ModuleAvailability modules) {
        this.settings = settings;
        this.modules = modules;
    }

    /**
     * Whether the station's public rental is open.
     *
     * @param stationId the station
     * @return whether it is
     */
    public boolean isOpen(int stationId) {
        if (StationModule.INVENTORY_RENTAL.isOffIn(modules.disabledAt(stationId))) return false;
        return settings.find(stationId).map(found -> found.enabled()).orElse(false);
    }
}
