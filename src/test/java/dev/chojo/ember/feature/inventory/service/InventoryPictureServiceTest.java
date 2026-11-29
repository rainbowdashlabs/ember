/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.inventory.service;

import dev.chojo.ember.api.refusal.InventoryRefusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.feature.inventory.entity.InventorySetPart;
import dev.chojo.ember.feature.inventory.entity.InventoryType;
import dev.chojo.ember.feature.inventory.repository.InventorySetRepository;
import dev.chojo.ember.feature.media.MediaLayoutFixtures;
import dev.chojo.ember.feature.media.service.ImageVariants;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.feature.storage.backend.StorageBackendResolver;
import dev.chojo.ember.feature.storage.backend.local.LocalStorageBackend;
import dev.chojo.ember.feature.storage.service.StorageService;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The photos of inventories and kinds: kept under a new key each time, the old files gone, a piece
 * shown with its kind's photo before its inventory's, and another station's inventory refused as gone.
 */
class InventoryPictureServiceTest extends RepositoryTestBase {
    @TempDir
    Path root;

    private Station station;
    private Station elsewhere;
    private int inventoryId;
    private InventoryPictureService pictures;

    @BeforeEach
    void setUp() {
        station = stationRepo.create("PictureStation");
        elsewhere = stationRepo.create("PictureElsewhere");
        inventoryId = inventoryRepo
                .create(station.id(), "Festmaterial", InventoryType.INTERNAL, false)
                .id();
        var backend = new LocalStorageBackend(root);
        pictures = new InventoryPictureService(
                new ImageVariants(new StorageService(new StorageBackendResolver(backend), backend)),
                inventoryRepo,
                artRepo,
                new InventorySetRepository(),
                stationRepo);
    }

    @AfterEach
    void cleanup() {
        stationRepo.delete(station.id());
        stationRepo.delete(elsewhere.id());
    }

    private Path filesOf(String key) {
        return root.resolve("station/" + stationRepo.requireUid(station.id()) + "/images/inventory/" + key);
    }

    @Test
    void aNewPhotoGetsANewKeyAndTheOldFilesGo() throws IOException {
        byte[] png = MediaLayoutFixtures.samplePng();

        String first = pictures.storeForInventory(station.id(), inventoryId, png, 0);
        String second = pictures.storeForInventory(station.id(), inventoryId, png, 0);

        assertNotEquals(first, second);
        assertEquals(second, inventoryRepo.findById(inventoryId).orElseThrow().pictureKey());
        assertFalse(Files.exists(filesOf(first)));
        assertTrue(Files.exists(filesOf(second)));
        assertEquals(
                "image/png",
                pictures.readForInventory(station.id(), inventoryId, 0).contentType());

        pictures.removeFromInventory(station.id(), inventoryId);

        assertNull(inventoryRepo.findById(inventoryId).orElseThrow().pictureKey());
        assertFalse(Files.exists(filesOf(second)));
        var none = assertThrows(RefusalResponse.class, () -> pictures.readForInventory(station.id(), inventoryId, 0));
        assertEquals(InventoryRefusal.INVENTORY_PICTURE_NOT_HERE, none.refusal());
    }

    @Test
    void aPieceShowsItsKindsPhotoBeforeItsInventorys() throws IOException {
        byte[] png = MediaLayoutFixtures.samplePng();
        var bench = artRepo.create(inventoryId, "Bank", "", 0);
        var table = artRepo.create(inventoryId, "Tisch", "", 1);
        var onBench = inventoryRepo.createItem(inventoryId, "P-1", "Bierbank", null, null);
        var onTable = inventoryRepo.createItem(inventoryId, "P-2", "Biertisch", null, null);
        artRepo.setArt(bench.id(), List.of(onBench.id()));
        artRepo.setArt(table.id(), List.of(onTable.id()));

        var none = assertThrows(RefusalResponse.class, () -> pictures.readForItem(station.id(), onBench.id(), 0));
        assertEquals(InventoryRefusal.INVENTORY_PICTURE_NOT_HERE, none.refusal());

        String inventoryKey = pictures.storeForInventory(station.id(), inventoryId, png, 0);
        String benchKey = pictures.storeForArt(station.id(), inventoryId, bench.id(), png, 0);

        assertEquals(benchKey, pictures.pictureKeyOfItem(station.id(), onBench.id()));
        assertEquals(inventoryKey, pictures.pictureKeyOfItem(station.id(), onTable.id()));
        assertArrayEquals(
                pictures.readForArt(station.id(), inventoryId, bench.id(), 64).data(),
                pictures.readForItem(station.id(), onBench.id(), 64).data());

        assertEquals(List.of(inventoryKey, benchKey), pictures.keysOfInventory(inventoryId));
        assertEquals(List.of(benchKey), pictures.keysOfArt(bench.id()));
        assertEquals(List.of(), pictures.keysOfArt(table.id()));

        pictures.removeFiles(station.id(), pictures.keysOfInventory(inventoryId));
        assertFalse(Files.exists(filesOf(inventoryKey)));
        assertFalse(Files.exists(filesOf(benchKey)));
    }

    /**
     * A piece's own photo comes before its kind's and its inventory's, counts as the station's photo,
     * goes with the inventory, and taking it away shows the kind's again.
     */
    @Test
    void aPieceShowsItsOwnPhotoFirst() throws IOException {
        byte[] png = MediaLayoutFixtures.samplePng();
        var games = artRepo.create(inventoryId, "Brettspiele", "", 0);
        var catan = inventoryRepo.createItem(inventoryId, "SP-14", "Siedler von Catan", null, null);
        artRepo.setArt(games.id(), List.of(catan.id()));
        String gamesKey = pictures.storeForArt(station.id(), inventoryId, games.id(), png, 0);

        String first = pictures.storeForItem(station.id(), catan.id(), png, 0);
        String own = pictures.storeForItem(station.id(), catan.id(), png, 0);

        assertFalse(Files.exists(filesOf(first)), "the replaced photo is gone");
        assertEquals(own, pictures.pictureKeyOfItem(station.id(), catan.id()));
        assertTrue(artRepo.isPictureOfStation(station.id(), own));
        assertEquals(inventoryId, artRepo.inventoryOfPicture(station.id(), own).orElseThrow());
        assertEquals(List.of(own), pictures.keysOfItem(catan.id()));
        assertTrue(pictures.keysOfInventory(inventoryId).containsAll(List.of(gamesKey, own)));

        pictures.removeFromItem(station.id(), catan.id());

        assertFalse(Files.exists(filesOf(own)));
        assertEquals(gamesKey, pictures.pictureKeyOfItem(station.id(), catan.id()));
        assertEquals(List.of(), pictures.keysOfItem(catan.id()));
    }

    @Test
    void anotherStationsInventoryOrKindIsRefusedAsGone() throws IOException {
        byte[] png = MediaLayoutFixtures.samplePng();
        var strangerInventory = inventoryRepo
                .create(elsewhere.id(), "Fremdes", InventoryType.INTERNAL, false)
                .id();
        var strangerArt = artRepo.create(strangerInventory, "Fremd", "", 0);
        var strangerItem = inventoryRepo.createItem(strangerInventory, "P-9", "Fremdgerät", null, null);

        var inventory = assertThrows(
                RefusalResponse.class, () -> pictures.storeForInventory(station.id(), strangerInventory, png, 0));
        assertEquals(InventoryRefusal.INVENTORY_PICTURE_INVENTORY_NOT_HERE, inventory.refusal());

        var art = assertThrows(
                RefusalResponse.class, () -> pictures.storeForArt(station.id(), inventoryId, strangerArt.id(), png, 0));
        assertEquals(InventoryRefusal.INVENTORY_PICTURE_KIND_NOT_HERE, art.refusal());

        var item = assertThrows(RefusalResponse.class, () -> pictures.readForItem(station.id(), strangerItem.id(), 0));
        assertEquals(InventoryRefusal.INVENTORY_PICTURE_ITEM_NOT_HERE, item.refusal());
        assertNull(inventoryRepo.findById(strangerInventory).orElseThrow().pictureKey());
    }

    /**
     * A set keeps a photo of its own, which the key lookups find as the station's and the inventory's, and
     * which goes with the inventory's other photos.
     */
    @Test
    void aSetKeepsItsOwnPhoto() throws IOException {
        byte[] png = MediaLayoutFixtures.samplePng();
        int things = inventoryRepo
                .create(station.id(), "Zeltfest", InventoryType.INTERNAL, false, false)
                .id();
        int tent = artRepo.create(things, "Zelt", "", 0).id();
        var sets = new InventorySetRepository();
        var set = sets.create(things, "Zeltpaket", "", 0, List.of(InventorySetPart.kind(tent, 1)));

        String key = pictures.storeForSet(station.id(), things, set.id(), png, 0);

        assertEquals(key, sets.findById(set.id()).orElseThrow().pictureKey());
        assertEquals(
                "image/png",
                pictures.readForSet(station.id(), things, set.id(), 0).contentType());
        assertEquals("image/png", pictures.readByKey(station.id(), key, 0).contentType());
        assertEquals(Optional.of(things), artRepo.inventoryOfPicture(station.id(), key));
        assertTrue(pictures.keysOfInventory(things).contains(key));
        var elsewhereSet = assertThrows(
                RefusalResponse.class, () -> pictures.storeForSet(station.id(), inventoryId, set.id(), png, 0));
        assertEquals(InventoryRefusal.SET_NOT_HERE, elsewhereSet.refusal());

        pictures.removeFromSet(station.id(), things, set.id());

        assertNull(sets.findById(set.id()).orElseThrow().pictureKey());
        assertFalse(Files.exists(filesOf(key)));
    }
}
