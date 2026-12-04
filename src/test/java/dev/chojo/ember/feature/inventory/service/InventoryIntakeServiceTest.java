/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.inventory.service;

import dev.chojo.ember.api.refusal.InventoryRefusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.feature.account.entity.Account;
import dev.chojo.ember.feature.inventory.entity.InventoryIntakeRow;
import dev.chojo.ember.feature.inventory.entity.InventoryItemMetadata;
import dev.chojo.ember.feature.inventory.entity.InventoryType;
import dev.chojo.ember.feature.inventory.entity.ItemOwner;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Writing down an inventory the station already owns.
 *
 * <p>The point of the whole thing: fifty jackets that have hung in the lockers for years are entered
 * from the member list rather than one window at a time. What has to hold is that a refusal names
 * the line it is on and that nothing is written when one line cannot be.
 */
class InventoryIntakeServiceTest extends RepositoryTestBase {

    private static InventoryIntakeService intake;
    private static Station station;
    private static Account account;
    private static StationMember member;
    private static int inventoryId;
    private static int sizeId;

    @BeforeAll
    static void setup() {
        intake = new InventoryIntakeService(inventoryService, inventoryRepo, stationMemberRepo);
        station = stationRepo.create("IntakeStation");
        account = accountRepo.create("intake@test.com", "Ina", "Take");
        member = stationMemberRepo.create(station.id(), account.id());
        inventoryId = inventoryRepo
                .create(station.id(), "Einsatzkleidung", InventoryType.MIXED, true)
                .id();
        inventoryRepo.createSize(inventoryId, "152", 0, null);
        sizeId = inventoryRepo.findSizes(inventoryId).getFirst().id();
    }

    @AfterAll
    static void cleanup() {
        stationRepo.delete(station.id());
        accountRepo.delete(account.id());
    }

    private static InventoryIntakeRow row(Integer memberId, String number, Integer size) {
        return new InventoryIntakeRow(memberId, number, size, ItemOwner.STATION, InventoryItemMetadata.empty(), false);
    }

    @Test
    void everyLineThatNamesSomethingBecomesAPieceInSomebodysHands() {
        var written = intake.takeStock(
                inventoryId, station.id(), "Jacke", List.of(row(member.id(), "J-1", sizeId), row(null, "J-2", sizeId)));

        assertEquals(2, written.size());
        assertEquals(member.id(), written.getFirst().assignedTo(), "the piece is in the hands of its line's member");
        assertNull(written.get(1).assignedTo(), "a line without a member leaves the piece in the store");
        assertTrue(written.stream().allMatch(item -> "Jacke".equals(item.name())));
    }

    /** A table opens with a row per member, and the ones nobody was given anything are left alone. */
    @Test
    void aLineThatNamesNothingIsPassedOver() {
        var written = intake.takeStock(
                inventoryId,
                station.id(),
                "Hose",
                List.of(row(member.id(), null, null), row(member.id(), "H-1", sizeId)));

        assertEquals(1, written.size());
        assertEquals("H-1", written.getFirst().internalId());
    }

    /**
     * Gear nobody ever wrote a number on, in an inventory that keeps no sizes and no fields of its
     * own. There is nothing to fill in, so the line has to show outright that it is a piece.
     */
    @Test
    void aLineAskedForIsWrittenDownWithNothingOnIt() {
        var asked = new InventoryIntakeRow(member.id(), null, null, ItemOwner.STATION, null, true);

        var written = intake.takeStock(inventoryId, station.id(), "Gürtel", List.of(asked));

        assertEquals(1, written.size());
        assertNull(written.getFirst().internalId(), "with no number");
        assertNull(written.getFirst().sizeId(), "and no size");
        assertEquals(member.id(), written.getFirst().assignedTo(), "but in the hands of its member");
    }

    @Test
    void aRefusalNamesTheLineItIsOn() {
        var wrongSize = assertThrows(
                RefusalResponse.class,
                () -> intake.takeStock(inventoryId, station.id(), "Jacke", List.of(row(member.id(), null, 999_999))));
        assertEquals(InventoryRefusal.INTAKE_SIZE_NOT_IN_INVENTORY, wrongSize.refusal());
        assertTrue(wrongSize.getMessage().contains("line 1"), wrongSize.getMessage());

        var stranger = assertThrows(
                RefusalResponse.class,
                () -> intake.takeStock(
                        inventoryId,
                        station.id(),
                        "Jacke",
                        List.of(row(member.id(), "S-1", sizeId), row(999_999, "S-2", sizeId))));
        assertEquals(InventoryRefusal.INTAKE_MEMBER_NOT_AT_STATION, stranger.refusal());
        assertTrue(stranger.getMessage().contains("line 2"), stranger.getMessage());
    }

    /** Nothing is written when one line cannot be: half a stock-taking is worse than none. */
    @Test
    void oneImpossibleLineLeavesTheWholeListUnwritten() {
        int before = inventoryRepo.findStock(inventoryId).size();

        assertThrows(
                RefusalResponse.class,
                () -> intake.takeStock(
                        inventoryId,
                        station.id(),
                        "Helm",
                        List.of(row(member.id(), "K-1", sizeId), row(member.id(), null, 999_999))));

        assertEquals(before, inventoryRepo.findStock(inventoryId).size());
    }

    @Test
    void aNumberIsNotHandedOutTwice() {
        intake.takeStock(inventoryId, station.id(), "Stiefel", List.of(row(member.id(), "ST-1", sizeId)));

        var again = assertThrows(
                RefusalResponse.class,
                () -> intake.takeStock(inventoryId, station.id(), "Stiefel", List.of(row(null, "ST-1", sizeId))));
        assertEquals(InventoryRefusal.INTAKE_NUMBER_TAKEN, again.refusal());

        var twiceInOne = assertThrows(
                RefusalResponse.class,
                () -> intake.takeStock(
                        inventoryId,
                        station.id(),
                        "Stiefel",
                        List.of(row(null, "ST-2", sizeId), row(null, "ST-2", sizeId))));
        assertEquals(InventoryRefusal.INTAKE_NUMBER_TWICE, twiceInOne.refusal());
    }

    /** Ids are compared the way a single save compares them, and not at all where the inventory allows twins. */
    @Test
    void numbersCountWithoutCaseAndSpacesAndOnlyWhereTheyMustBeUnique() {
        intake.takeStock(inventoryId, station.id(), "Helm", List.of(row(null, "HE-1", sizeId)));

        var again = assertThrows(
                RefusalResponse.class,
                () -> intake.takeStock(
                        inventoryId,
                        station.id(),
                        "Helm",
                        List.of(row(null, "HE-2", sizeId), row(null, " he-1 ", sizeId))));
        assertEquals(InventoryRefusal.INTAKE_NUMBER_TAKEN, again.refusal());
        assertTrue(again.getMessage().contains("he-1"), again.getMessage());
        var twiceInOne = assertThrows(
                RefusalResponse.class,
                () -> intake.takeStock(
                        inventoryId,
                        station.id(),
                        "Helm",
                        List.of(row(null, "HE-3", sizeId), row(null, "he-3", sizeId))));
        assertEquals(InventoryRefusal.INTAKE_NUMBER_TWICE, twiceInOne.refusal());

        inventoryRepo.setUniqueInternalIds(inventoryId, false);
        try {
            var written = intake.takeStock(
                    inventoryId, station.id(), "Helm", List.of(row(null, "HE-1", sizeId), row(null, "he-1", sizeId)));
            assertEquals(2, written.size());
        } finally {
            inventoryRepo.setUniqueInternalIds(inventoryId, true);
        }
    }
}
