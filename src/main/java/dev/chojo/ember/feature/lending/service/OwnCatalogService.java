/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.service;

import dev.chojo.ember.feature.inventory.repository.InventoryRepository;
import dev.chojo.ember.feature.inventory.service.InventoryPictureService;
import dev.chojo.ember.feature.lending.entity.LendingAudience;
import dev.chojo.ember.feature.lending.service.LendingTermsService.Resolved;
import dev.chojo.ember.feature.media.service.MediaLibraryService;
import dev.chojo.ember.feature.station.repository.StationRepository;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

/**
 * The station's own gear as its members see it in the catalog: what is shared at the members' level, with the
 * members' prices and the most one request may ask for.
 *
 * <p>Counts are the real ones, since members are the station's own people; the maximum per request caps what a
 * member can put in their list, not what the catalog shows.
 */
@Singleton
public class OwnCatalogService extends LevelCatalog {

    @Inject
    public OwnCatalogService(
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
        return LendingAudience.MEMBERS;
    }

    /** The members' terms of the station, resolved once for several lines. */
    public Resolved membersTermsOf(int stationId) {
        return levelTerms(stationId);
    }
}
