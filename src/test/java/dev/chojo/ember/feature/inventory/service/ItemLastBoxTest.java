/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.inventory.service;

import dev.chojo.ember.feature.account.entity.Account;
import dev.chojo.ember.feature.inventory.entity.InventoryItem;
import dev.chojo.ember.feature.inventory.entity.InventoryType;
import dev.chojo.ember.feature.inventory.entity.ItemCustody;
import dev.chojo.ember.feature.inventory.entity.ItemOwner;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A piece handed out of a box remembers that box, and taking it back can put it there again.
 */
class ItemLastBoxTest extends RepositoryTestBase {
    private static Station station;
    private static Account account;
    private static StationMember member;
    private static int inventoryId;

    @BeforeAll
    static void setup() {
        station = stationRepo.create("LastBoxStation");
        account = accountRepo.create("lastbox@test.com", "Last", "Box");
        member = stationMemberRepo.create(station.id(), account.id());
        inventoryId = inventoryRepo
                .create(station.id(), "Funkgeräte", InventoryType.MIXED, false)
                .id();
    }

    @AfterAll
    static void cleanup() {
        stationRepo.delete(station.id());
        accountRepo.delete(account.id());
    }

    private int piece(String code) {
        return inventoryRepo
                .createItem(inventoryId, code, "Funkgerät", null, null, ItemOwner.STATION, null)
                .id();
    }

    private int box(String name) {
        return containerRepo
                .create(station.id(), null, null, name, null, null, null)
                .id();
    }

    private InventoryItem read(int itemId) {
        return inventoryRepo.findItemById(itemId).orElseThrow();
    }

    @Test
    void handingOutKeepsTheBoxThePieceLayIn() {
        int itemId = piece("LB-1");
        int boxId = box("Fach 1");
        itemCustodyService.placeInContainer(itemId, boxId);

        itemCustodyService.assignToMember(itemId, member.id(), "Last Box");

        var handedOut = read(itemId);
        assertNull(handedOut.containerId());
        assertEquals(boxId, handedOut.lastContainerId());
    }

    @Test
    void handingOutAPieceWithoutABoxKeepsWhatItRemembered() {
        int itemId = piece("LB-2");
        int boxId = box("Fach 2");
        itemCustodyService.placeInContainer(itemId, boxId);
        itemCustodyService.assignToMember(itemId, member.id(), "Last Box");
        itemCustodyService.takeBack(itemId);

        itemCustodyService.assignToMember(itemId, member.id(), "Last Box");

        assertEquals(boxId, read(itemId).lastContainerId());
    }

    @Test
    void takingBackWithoutAskingLeavesThePieceWithoutAPlaceAndKeepsTheBox() {
        int itemId = piece("LB-3");
        int boxId = box("Fach 3");
        itemCustodyService.placeInContainer(itemId, boxId);
        itemCustodyService.assignToMember(itemId, member.id(), "Last Box");

        var back = itemCustodyService.takeBack(itemId, (Boolean) null).orElseThrow();

        assertNull(back.containerId());
        assertEquals(boxId, back.lastContainerId());
        assertEquals(ItemCustody.WITH_OWNER, back.custody());
    }

    @Test
    void answeringNoToTheLastBoxForgetsIt() {
        int itemId = piece("LB-12");
        int boxId = box("Fach 12");
        itemCustodyService.placeInContainer(itemId, boxId);
        itemCustodyService.assignToMember(itemId, member.id(), "Last Box");

        var back = itemCustodyService.takeBack(itemId, false).orElseThrow();

        assertNull(back.containerId());
        assertNull(back.lastContainerId());
        assertNull(back.assignedTo());
        assertEquals(ItemCustody.WITH_OWNER, back.custody());
        assertTrue(itemCustodyService.takeBack(9_999_999, false).isEmpty());
    }

    @Test
    void theRouteAnswerNoReachesTheTakeBack() {
        int itemId = piece("LB-13");
        int boxId = box("Fach 13");
        itemCustodyService.placeInContainer(itemId, boxId);
        inventoryService.assignItem(itemId, member.id(), "Last Box");

        var back = inventoryService.assignItem(itemId, null, null, false).orElseThrow();

        assertNull(back.lastContainerId());
    }

    @Test
    void takingBackIntoTheLastBoxPutsThePieceThereAndForgetsIt() {
        int itemId = piece("LB-4");
        int boxId = box("Fach 4");
        itemCustodyService.placeInContainer(itemId, boxId);
        itemCustodyService.assignToMember(itemId, member.id(), "Last Box");

        var back = itemCustodyService.takeBack(itemId, true).orElseThrow();

        assertEquals(boxId, back.containerId());
        assertNull(back.lastContainerId());
        assertNull(back.assignedTo());
        assertEquals(ItemCustody.WITH_OWNER, back.custody());
    }

    @Test
    void theRouteChoiceReachesTheTakeBack() {
        int itemId = piece("LB-5");
        int boxId = box("Fach 5");
        itemCustodyService.placeInContainer(itemId, boxId);
        inventoryService.assignItem(itemId, member.id(), "Last Box");

        var back = inventoryService.assignItem(itemId, null, null, true).orElseThrow();

        assertEquals(boxId, back.containerId());
    }

    @Test
    void puttingAPieceIntoAnyBoxForgetsTheLastOne() {
        int itemId = piece("LB-6");
        int boxId = box("Fach 6");
        int otherBox = box("Fach 6b");
        itemCustodyService.placeInContainer(itemId, boxId);
        itemCustodyService.assignToMember(itemId, member.id(), "Last Box");
        itemCustodyService.takeBack(itemId);

        itemCustodyService.placeInContainer(itemId, otherBox);

        var placed = read(itemId);
        assertEquals(otherBox, placed.containerId());
        assertNull(placed.lastContainerId());
    }

    @Test
    void clearingThePlaceKeepsTheLastBox() {
        int itemId = piece("LB-7");
        int boxId = box("Fach 7");
        itemCustodyService.placeInContainer(itemId, boxId);
        itemCustodyService.assignToMember(itemId, member.id(), "Last Box");
        itemCustodyService.takeBack(itemId);

        itemCustodyService.placeInContainer(itemId, null);

        assertEquals(boxId, read(itemId).lastContainerId());
    }

    @Test
    void puttingAHandedOutPieceIntoABoxForgetsTheLastOne() {
        int itemId = piece("LB-8");
        int boxId = box("Fach 8");
        int otherBox = box("Fach 8b");
        itemCustodyService.placeInContainer(itemId, boxId);
        itemCustodyService.assignToMember(itemId, member.id(), "Last Box");

        itemCustodyService.placeInContainer(itemId, otherBox);

        var placed = read(itemId);
        assertEquals(otherBox, placed.containerId());
        assertNull(placed.lastContainerId());
        assertNull(placed.assignedTo());
    }

    @Test
    void aDeletedBoxIsForgotten() {
        int itemId = piece("LB-9");
        int boxId = box("Fach 9");
        itemCustodyService.placeInContainer(itemId, boxId);
        itemCustodyService.assignToMember(itemId, member.id(), "Last Box");

        containerRepo.delete(boxId);
        var back = itemCustodyService.takeBack(itemId, true).orElseThrow();

        assertNull(back.lastContainerId());
        assertNull(back.containerId());
        assertEquals(ItemCustody.WITH_OWNER, back.custody());
    }

    @Test
    void takingBackIntoTheLastBoxWithoutOneTakesItBackAnyway() {
        int itemId = piece("LB-10");
        itemCustodyService.assignToMember(itemId, member.id(), "Last Box");

        var back = itemCustodyService.takeBack(itemId, true).orElseThrow();

        assertNull(back.containerId());
        assertNull(back.assignedTo());
        assertTrue(itemCustodyService.takeBack(9_999_999, true).isEmpty());
    }

    @Test
    void aPieceStillHandedOutIsNotPutIntoItsLastBox() {
        int itemId = piece("LB-11");
        int boxId = box("Fach 11");
        itemCustodyService.placeInContainer(itemId, boxId);
        itemCustodyService.assignToMember(itemId, member.id(), "Last Box");

        assertFalse(inventoryRepo.returnToLastContainer(itemId));
        assertEquals(boxId, read(itemId).lastContainerId());
    }
}
