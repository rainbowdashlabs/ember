/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.inventory.service;

import dev.chojo.ember.api.refusal.InventoryRefusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.feature.inventory.entity.Inventory;
import dev.chojo.ember.feature.inventory.entity.InventorySetPart;
import dev.chojo.ember.feature.inventory.entity.InventoryType;
import dev.chojo.ember.feature.inventory.entity.SwitchBlocker;
import dev.chojo.ember.feature.inventory.entity.SwitchBlockerKind;
import dev.chojo.ember.feature.inventory.repository.InventorySetRepository;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

/** Sets bundle gear of one inventory of different things, by kind in a number or by single piece. */
class InventorySetServiceTest extends RepositoryTestBase {

    private static InventorySetService service;
    private static InventoryPictureService pictures;
    private static Station station;
    private static Inventory things;
    private static Inventory copies;
    private static Inventory other;
    private static int tent;
    private static int bench;
    private static int lamp;
    private static int kindedPiece;
    private static int otherKind;

    @BeforeAll
    static void setup() {
        pictures = mock(InventoryPictureService.class);
        service = new InventorySetService(new InventorySetRepository(), inventoryRepo, artRepo, pictures);
        station = stationRepo.create("SetSvcStation");
        things = inventoryRepo.create(station.id(), "SetSvcFest", InventoryType.INTERNAL, false, false);
        copies = inventoryRepo.create(station.id(), "SetSvcStühle", InventoryType.INTERNAL, false, true);
        other = inventoryRepo.create(station.id(), "SetSvcAnderes", InventoryType.INTERNAL, false, false);
        tent = artRepo.create(things.id(), "Zelt SG30", "", 0).id();
        bench = artRepo.create(things.id(), "Bierbank", "", 1).id();
        lamp = inventoryRepo
                .createItem(things.id(), "SET-L1", "Lampe", null, null)
                .id();
        kindedPiece = inventoryRepo
                .createItem(things.id(), "SET-B1", "Bank 1", null, null)
                .id();
        artRepo.setArt(bench, List.of(kindedPiece));
        otherKind = artRepo.create(other.id(), "Fremde Art", "", 0).id();
    }

    @AfterAll
    static void cleanup() {
        stationRepo.delete(station.id());
    }

    /** A set keeps its name, text and parts; changing it replaces its parts, and removing it its photo too. */
    @Test
    void aSetIsMadeChangedAndRemoved() {
        var set = service.create(
                things,
                "  Zeltpaket  ",
                "Für das Sommerfest",
                0,
                List.of(InventorySetPart.kind(tent, 1), InventorySetPart.kind(bench, 4), InventorySetPart.piece(lamp)));

        assertEquals("Zeltpaket", set.name());
        assertEquals(
                List.of(InventorySetPart.kind(tent, 1), InventorySetPart.kind(bench, 4), InventorySetPart.piece(lamp)),
                set.parts());

        var changed =
                service.update(things, set.id(), "Großes Zeltpaket", null, 2, List.of(InventorySetPart.kind(bench, 8)));
        assertEquals("", changed.description());
        assertEquals(List.of(InventorySetPart.kind(bench, 8)), changed.parts());
        assertEquals(
                List.of(set.id()),
                service.findByInventory(things.id()).stream().map(s -> s.id()).toList());

        new InventorySetRepository().setPictureKey(set.id(), "set-photo");
        service.delete(station.id(), things.id(), set.id());
        assertTrue(service.findByInventory(things.id()).isEmpty());
        verify(pictures).removeFiles(station.id(), List.of("set-photo"));
    }

    /** A set lives only in an inventory of different things and holds only gear of its own inventory. */
    @Test
    void aSetHoldsOnlyFittingGear() {
        refused(InventoryRefusal.SET_IN_INVENTORY_OF_COPIES, () -> service.create(copies, "Stühle", "", 0, List.of()));
        refused(
                InventoryRefusal.SET_NAME_MISSING,
                () -> service.create(things, " ", "", 0, List.of(InventorySetPart.kind(tent, 1))));
        refused(InventoryRefusal.SET_WITHOUT_PARTS, () -> service.create(things, "Leer", "", 0, List.of()));
        refused(
                InventoryRefusal.SET_PART_NOT_IN_INVENTORY,
                () -> service.create(things, "Fremd", "", 0, List.of(InventorySetPart.kind(otherKind, 1))));
        refused(
                InventoryRefusal.SET_PIECE_OF_A_KIND,
                () -> service.create(things, "Bank", "", 0, List.of(InventorySetPart.piece(kindedPiece))));
        refused(
                InventoryRefusal.SET_PART_TWICE,
                () -> service.create(
                        things,
                        "Doppelt",
                        "",
                        0,
                        List.of(InventorySetPart.kind(tent, 1), InventorySetPart.kind(tent, 2))));
        refused(
                InventoryRefusal.SET_PART_QUANTITY,
                () -> service.create(things, "Null", "", 0, List.of(InventorySetPart.kind(tent, 0))));
        refused(
                InventoryRefusal.SET_PART_QUANTITY,
                () -> service.create(things, "Zwei Lampen", "", 0, List.of(new InventorySetPart(null, lamp, 2))));
        refused(InventoryRefusal.SET_NOT_HERE, () -> service.require(other.id(), Integer.MAX_VALUE));
    }

    /** A kind that is removed takes its part out of the sets that held it. */
    @Test
    void aRemovedKindLeavesTheSet() {
        int chairs = artRepo.create(things.id(), "Klappstuhl", "", 3).id();
        var set = service.create(
                things, "Sitzecke", "", 0, List.of(InventorySetPart.kind(chairs, 6), InventorySetPart.kind(tent, 1)));
        try {
            artRepo.delete(chairs);
            assertEquals(
                    List.of(InventorySetPart.kind(tent, 1)),
                    service.require(things.id(), set.id()).parts());
            assertEquals(
                    1, new InventorySetRepository().findByStation(station.id()).size());
        } finally {
            service.delete(station.id(), things.id(), set.id());
        }
    }

    /** A single piece that moves to another inventory or is put under a kind is no part of the set any more. */
    @Test
    void aPieceThatMovesOrJoinsAKindLeavesTheSet() {
        int torch = inventoryRepo
                .createItem(things.id(), "SET-T1", "Fackel", null, null)
                .id();
        int rope = inventoryRepo
                .createItem(things.id(), "SET-R1", "Seil", null, null)
                .id();
        var set = service.create(
                things,
                "Abendpaket",
                "",
                0,
                List.of(InventorySetPart.kind(tent, 1), InventorySetPart.piece(torch), InventorySetPart.piece(rope)));
        try {
            inventoryRepo.moveItemToInventory(torch, other.id(), null);
            artRepo.setArt(bench, List.of(rope));

            assertEquals(
                    List.of(InventorySetPart.kind(tent, 1)),
                    service.require(things.id(), set.id()).parts());
        } finally {
            service.delete(station.id(), things.id(), set.id());
        }
    }

    /** Gear, sets and parts of another inventory are refused, and a missing part is refused rather than failing. */
    @Test
    void anotherInventorysGearAndSetsAreRefused() {
        int strangerPiece = inventoryRepo
                .createItem(other.id(), "SET-O1", "Fremdes Stück", null, null)
                .id();
        refused(
                InventoryRefusal.SET_PART_NOT_IN_INVENTORY,
                () -> service.create(things, "Fremd", "", 0, List.of(InventorySetPart.piece(strangerPiece))));
        var parts = new ArrayList<InventorySetPart>();
        parts.add(null);
        refused(InventoryRefusal.SET_PART_NOT_IN_INVENTORY, () -> service.create(things, "Lücke", "", 0, parts));

        var set = service.create(things, "Eigenes", "", 0, List.of(InventorySetPart.kind(tent, 1)));
        try {
            refused(
                    InventoryRefusal.SET_NOT_HERE,
                    () -> service.update(
                            other, set.id(), "Gekapert", "", 0, List.of(InventorySetPart.kind(otherKind, 1))));
            refused(InventoryRefusal.SET_NOT_HERE, () -> service.delete(station.id(), other.id(), set.id()));
            assertEquals("Eigenes", service.require(things.id(), set.id()).name());
        } finally {
            service.delete(station.id(), things.id(), set.id());
        }
    }

    /** An inventory that holds a set cannot become an inventory of copies until the set is gone. */
    @Test
    void aSetBlocksTheSwitchToCopies() {
        var loose = inventoryRepo.create(station.id(), "SetSvcLose", InventoryType.INTERNAL, false, false);
        int light = inventoryRepo
                .createItem(loose.id(), "SET-X1", "Leuchte", null, null)
                .id();
        var set = service.create(loose, "Lichtpaket", "", 0, List.of(InventorySetPart.piece(light)));

        var blockers = inventoryService.blockersForSwitch(loose, true);

        assertEquals(
                List.of(SwitchBlockerKind.SET),
                blockers.stream().map(SwitchBlocker::kind).toList());
        assertEquals("Lichtpaket", blockers.getFirst().label());
        service.delete(station.id(), loose.id(), set.id());
        assertTrue(inventoryService.blockersForSwitch(loose, true).isEmpty());
    }

    private static void refused(InventoryRefusal refusal, Executable call) {
        assertEquals(refusal, assertThrows(RefusalResponse.class, call).refusal());
    }
}
