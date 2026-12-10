/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.service;

import dev.chojo.ember.feature.inventory.repository.InventoryRepository;
import dev.chojo.ember.feature.inventory.service.InventoryPictureService;
import dev.chojo.ember.feature.lending.entity.LendingAudience;
import dev.chojo.ember.feature.media.service.MediaLibraryService;
import dev.chojo.ember.feature.station.repository.StationRepository;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

/**
 * The station's own gear at the public level as its lending managers see it when they lend to a guest: what the
 * public level offers, with the public prices and the real counts, whether the public rental is open or not.
 */
@Singleton
public class GuestCatalogService extends LevelCatalog {

    @Inject
    public GuestCatalogService(
            LendingCatalog catalog,
            InventoryShareService shares,
            LendingTermsService terms,
            StationRepository stations,
            InventoryPictureService pictures,
            LendingCatalogDocuments catalogDocuments,
            MediaLibraryService media,
            InventoryRepository inventory,
            LendingPeriods periods) {
        super(catalog, shares, terms, stations, pictures, catalogDocuments, media, inventory, periods);
    }

    @Override
    protected LendingAudience audience() {
        return LendingAudience.PUBLIC;
    }
}
