/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.inventory.service;

import dev.chojo.ember.feature.inventory.repository.InventoryRepository;
import dev.chojo.ember.feature.system.repository.ApplicationSettingRepository;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Whether the instance wants the ids of pieces unique across all its stations. Off by default; within an
 * inventory the inventory's own switch decides.
 */
@Singleton
public class InventoryIdSettings {
    private static final Logger log = LoggerFactory.getLogger(InventoryIdSettings.class);

    private final ApplicationSettingRepository settings;
    private final InventoryRepository inventoryRepository;

    @Inject
    public InventoryIdSettings(ApplicationSettingRepository settings, InventoryRepository inventoryRepository) {
        this.settings = settings;
        this.inventoryRepository = inventoryRepository;
    }

    public boolean uniqueAcrossInstance() {
        return settings.getBoolean(InventoryRepository.UNIQUE_IDS_ACROSS_INSTANCE, false);
    }

    public void setUniqueAcrossInstance(boolean unique) {
        settings.setBoolean(InventoryRepository.UNIQUE_IDS_ACROSS_INSTANCE, unique);
        log.info("Ids of pieces unique across the instance: {}", unique);
    }

    /**
     * How many ids are carried by more than one piece across the whole instance, which turning the rule on
     * leaves in place until those pieces are saved again.
     */
    public int idsTakenTwiceAcrossInstance() {
        return inventoryRepository.countIdsTakenTwice();
    }
}
