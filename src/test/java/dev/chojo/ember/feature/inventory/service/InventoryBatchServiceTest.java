/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.inventory.service;

import dev.chojo.ember.api.refusal.InventoryRefusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.feature.inventory.entity.InventoryItem;
import dev.chojo.ember.feature.inventory.entity.InventoryType;
import dev.chojo.ember.feature.inventory.entity.ItemFieldValues;
import dev.chojo.ember.feature.inventory.entity.ItemOwner;
import dev.chojo.ember.feature.question.FieldType;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Changes to several pieces at once: what makes the whole change wrong refuses it, what only stands in
 * the way of one piece skips that piece.
 */
class InventoryBatchServiceTest extends RepositoryTestBase {
    private static InventoryBatchService batch;
    private static Station station;
    private static Station elsewhere;
    private static Integer clusterId;

    @BeforeAll
    static void setup() {
        batch = new InventoryBatchService(
                inventoryService,
                new InventoryContainerService(containerRepo, containerKindRepo, inventoryRepo, itemCustodyService),
                fieldDefinitionService);
        station = stationRepo.create("Sammelwache");
        elsewhere = stationRepo.create("Fremde Sammelwache");
    }

    @AfterAll
    static void cleanup() {
        if (clusterId != null) clusterRepo.delete(clusterId);
        stationRepo.delete(station.id());
        stationRepo.delete(elsewhere.id());
    }

    private static InventoryItem piece(int inventoryId, String id) {
        return inventoryRepo.createItem(inventoryId, id, "Stück " + id, null, null);
    }

    @Test
    void piecesGoIntoOneBoxAndAPieceNotHereIsSkipped() {
        var inventory = inventoryRepo.create(station.id(), "Kabel", InventoryType.INTERNAL, false);
        var box = containerRepo.create(station.id(), null, null, "Kiste 1", null, "", null);
        var first = piece(inventory.id(), "K-1");
        var second = piece(inventory.id(), "K-2");
        var lost = piece(inventory.id(), "K-3");
        inventoryService.markLost(lost.id(), null, null);

        var result = batch.place(station.id(), inventory.id(), List.of(first.id(), second.id(), lost.id()), box.id());

        assertEquals(2, result.set());
        assertEquals(1, result.skipped());
        assertEquals(
                box.id(), inventoryRepo.findItemById(first.id()).orElseThrow().containerId());
        assertNull(inventoryRepo.findItemById(lost.id()).orElseThrow().containerId());

        var out = batch.place(station.id(), inventory.id(), List.of(first.id()), null);
        assertEquals(1, out.set());
        assertNull(inventoryRepo.findItemById(first.id()).orElseThrow().containerId());
    }

    @Test
    void aBoxOfAnotherStationOrAPieceOfAnotherInventoryRefusesEverything() {
        var inventory = inventoryRepo.create(station.id(), "Leuchten", InventoryType.INTERNAL, false);
        var other = inventoryRepo.create(station.id(), "Andere", InventoryType.INTERNAL, false);
        var foreignBox = containerRepo.create(elsewhere.id(), null, null, "Fremde Kiste", null, "", null);
        var mine = piece(inventory.id(), "L-1");
        var notHere = piece(other.id(), "L-2");

        var box = assertThrows(
                RefusalResponse.class,
                () -> batch.place(station.id(), inventory.id(), List.of(mine.id()), foreignBox.id()));
        assertEquals(InventoryRefusal.ITEM_NOT_FOR_THIS_CONTAINER, box.refusal());
        var piece = assertThrows(
                RefusalResponse.class,
                () -> batch.place(station.id(), inventory.id(), List.of(mine.id(), notHere.id()), null));
        assertEquals(InventoryRefusal.BATCH_PIECE_NOT_IN_INVENTORY, piece.refusal());
        var nothing = assertThrows(RefusalResponse.class, () -> batch.clearIds(inventory.id(), List.of(), null));
        assertEquals(InventoryRefusal.BATCH_NOTHING_SELECTED, nothing.refusal());
    }

    @Test
    void oneFieldValueIsSetOnEveryPieceAndOtherValuesStay() {
        var inventory = inventoryRepo.create(station.id(), "Schläuche", InventoryType.INTERNAL, false);
        fieldDefinitionService.create(inventory.id(), "length", "Länge", FieldType.TEXT, false, 0, null);
        fieldDefinitionService.create(inventory.id(), "check", "Prüfung", FieldType.TEXT, true, 1, null);
        var first = piece(inventory.id(), "S-1");
        var second = piece(inventory.id(), "S-2");
        inventoryService.setFieldValue(first.id(), "check", new ItemFieldValues.ItemTextValue("2026"));

        var result = batch.setField(
                inventory.id(),
                List.of(first.id(), second.id()),
                "length",
                new ItemFieldValues.ItemTextValue("20 m"),
                null);

        assertEquals(2, result.set());
        var values = inventoryRepo
                .findItemById(first.id())
                .orElseThrow()
                .metadata()
                .fields()
                .values();
        assertEquals(new ItemFieldValues.ItemTextValue("20 m"), values.get("length"));
        assertEquals(new ItemFieldValues.ItemTextValue("2026"), values.get("check"));

        var emptied = batch.setField(inventory.id(), List.of(first.id()), "length", null, null);
        assertEquals(1, emptied.set());
        assertNull(inventoryRepo
                .findItemById(first.id())
                .orElseThrow()
                .metadata()
                .fields()
                .values()
                .get("length"));

        var required = assertThrows(
                RefusalResponse.class, () -> batch.setField(inventory.id(), List.of(first.id()), "check", null, null));
        assertEquals(InventoryRefusal.BATCH_FIELD_REQUIRED, required.refusal());
        var missing = assertThrows(
                RefusalResponse.class,
                () -> batch.setField(
                        inventory.id(), List.of(first.id()), "colour", new ItemFieldValues.ItemTextValue("rot"), null));
        assertEquals(InventoryRefusal.BATCH_FIELD_NOT_ON_EVERY_PIECE, missing.refusal());
        assertEquals(
                new ItemFieldValues.ItemTextValue("2026"),
                inventoryRepo
                        .findItemById(first.id())
                        .orElseThrow()
                        .metadata()
                        .fields()
                        .values()
                        .get("check"));
    }

    @Test
    void aFieldOneOfThePiecesLacksChangesNoneOfThem() {
        var inventory = inventoryRepo.create(station.id(), "Zelte Rücknahme", InventoryType.INTERNAL, false, false);
        var big = artRepo.create(inventory.id(), "Großzelt Rücknahme", "", 0);
        fieldDefinitionService.create(
                inventory.id(), big.id(), null, "poles", "Stangen", FieldType.TEXT, false, 0, null);
        var tent = inventoryRepo.createItem(inventory.id(), "R-1", "Zelt", null, big.id(), null, null, null);
        var plain = piece(inventory.id(), "R-2");

        var refused = assertThrows(
                RefusalResponse.class,
                () -> batch.setField(
                        inventory.id(),
                        List.of(tent.id(), plain.id()),
                        "poles",
                        new ItemFieldValues.ItemTextValue("8"),
                        null));

        assertEquals(InventoryRefusal.BATCH_FIELD_NOT_ON_EVERY_PIECE, refused.refusal());
        assertNull(inventoryRepo
                .findItemById(tent.id())
                .orElseThrow()
                .metadata()
                .fields()
                .values()
                .get("poles"));
    }

    @Test
    void aBlankValueEmptiesAFieldAndIsRefusedForARequiredOne() {
        var inventory = inventoryRepo.create(station.id(), "Leinen", InventoryType.INTERNAL, false);
        fieldDefinitionService.create(inventory.id(), "mark", "Marke", FieldType.TEXT, true, 0, null);
        var line = piece(inventory.id(), "N-1");
        inventoryService.setFieldValue(line.id(), "mark", new ItemFieldValues.ItemTextValue("rot"));

        var refused = assertThrows(
                RefusalResponse.class,
                () -> batch.setField(
                        inventory.id(), List.of(line.id()), "mark", new ItemFieldValues.ItemTextValue("  "), null));

        assertEquals(InventoryRefusal.BATCH_FIELD_REQUIRED, refused.refusal());
        assertEquals(
                new ItemFieldValues.ItemTextValue("rot"),
                inventoryRepo
                        .findItemById(line.id())
                        .orElseThrow()
                        .metadata()
                        .fields()
                        .values()
                        .get("mark"));
    }

    @Test
    void aPieceTheStationDoesNotOwnIsSkipped() {
        var inventory = inventoryRepo.create(station.id(), "Verband", InventoryType.INTERNAL, false);
        fieldDefinitionService.create(inventory.id(), "note", "Notiz", FieldType.TEXT, false, 0, null);
        var own = piece(inventory.id(), "V-1");
        var cluster = clusterRepo.create("Kreisverband Sammel", null, station.id());
        clusterId = cluster.id();
        var theirs = inventoryRepo.createItem(
                inventory.id(), "V-2", "Verbandsstück", null, null, ItemOwner.CLUSTER, cluster.id());

        var field = batch.setField(
                inventory.id(), List.of(own.id(), theirs.id()), "note", new ItemFieldValues.ItemTextValue("x"), null);
        var ids = batch.clearIds(inventory.id(), List.of(own.id(), theirs.id()), null);

        assertEquals(1, field.set());
        assertEquals(1, field.skipped());
        assertEquals(1, ids.set());
        assertEquals(1, ids.skipped());
        assertEquals(
                "V-2", inventoryRepo.findItemById(theirs.id()).orElseThrow().internalId());
    }

    @Test
    void onlyFieldsEveryPieceHasAreOffered() {
        var inventory = inventoryRepo.create(station.id(), "Zelte Felder", InventoryType.INTERNAL, false, false);
        var big = artRepo.create(inventory.id(), "Großzelt", "", 0);
        fieldDefinitionService.create(inventory.id(), "colour", "Farbe", FieldType.TEXT, false, 0, null);
        fieldDefinitionService.create(
                inventory.id(), big.id(), null, "poles", "Stangen", FieldType.TEXT, false, 1, null);
        var plain = piece(inventory.id(), "Z-1");
        var tent = inventoryRepo.createItem(inventory.id(), "Z-2", "Zelt", null, big.id(), null, null, null);

        assertEquals(
                List.of("colour", "poles"),
                batch.commonFields(inventory.id(), List.of(tent.id())).stream()
                        .map(f -> f.key())
                        .toList());
        assertEquals(
                List.of("colour"),
                batch.commonFields(inventory.id(), List.of(plain.id(), tent.id())).stream()
                        .map(f -> f.key())
                        .toList());
    }

    @Test
    void idsAreTakenAwayAndAPieceWithoutOneIsSkipped() {
        var inventory = inventoryRepo.create(station.id(), "Funk Sammel", InventoryType.INTERNAL, false);
        var first = piece(inventory.id(), "F-1");
        var twin = piece(inventory.id(), "f-1");
        var none = piece(inventory.id(), null);

        var result = batch.clearIds(inventory.id(), List.of(first.id(), twin.id(), none.id()), null);

        assertEquals(2, result.set());
        assertEquals(1, result.skipped());
        assertNull(inventoryRepo.findItemById(twin.id()).orElseThrow().internalId());
        assertEquals(List.of(), inventoryService.piecesWithDuplicateIds(inventory.id()));
    }
}
