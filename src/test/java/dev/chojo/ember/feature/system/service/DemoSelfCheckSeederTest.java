/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.system.service;

import dev.chojo.ember.feature.inventory.entity.InventoryType;
import dev.chojo.ember.feature.inventory.entity.ItemCustody;
import dev.chojo.ember.feature.inventory.entity.ItemOwner;
import dev.chojo.ember.feature.inventory.entity.MovementPurpose;
import dev.chojo.ember.feature.inventory.service.ItemMovementService;
import org.junit.jupiter.api.Test;

import java.time.Clock;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

/**
 * The self-check the demo hands in with a loss raised beside it never reports lost a piece that an exchange of the
 * inventory band already carries. Which of the member's pieces such an exchange took differs from one seed to the
 * next, and a demo reset that hit one failed as a whole.
 */
class DemoSelfCheckSeederTest extends DemoTestBase {

    /** The member's last piece is on an open exchange; the loss goes to a piece that is free. */
    @Test
    void aPieceOnAMovementIsNeverReportedLost() {
        var run = seedDemoStations();
        for (var station : run.stations()) {
            var member = station.members().anfaenger().get(1);
            int inventoryId = inventoryRepo
                    .create(station.stationId(), "Selbstkontrolle " + System.nanoTime(), InventoryType.MIXED, false)
                    .id();
            int free = held(inventoryId, "SK-1", member.id());
            held(inventoryId, "SK-2", member.id());
            int moving = held(inventoryId, "SK-3", member.id());
            itemMovementService.create(
                    station.stationId(),
                    MovementPurpose.EXCHANGE,
                    member.id(),
                    "Selbst Kontrolle",
                    moving,
                    inventoryId,
                    null,
                    null,
                    "Zu klein",
                    new ItemMovementService.Actor(member.id(), true),
                    null);

            new DemoSelfCheckSeeder(selfCheckRepo, inventoryRepo, itemCustodyService, new DemoClock(Clock.systemUTC()))
                    .seedStation(run, station);

            assertNotEquals(
                    ItemCustody.LOST,
                    inventoryRepo.findItemById(moving).orElseThrow().custody());
            assertNotEquals(
                    ItemCustody.LOST,
                    inventoryRepo.findItemById(free).orElseThrow().custody());
            assertEquals(
                    1,
                    inventoryRepo.findItemsByMember(member.id()).stream()
                            .filter(item -> item.custody() == ItemCustody.LOST)
                            .count());
        }
    }

    private static int held(int inventoryId, String code, int memberId) {
        int id = inventoryRepo
                .createItem(inventoryId, code, "Jacke", null, null, ItemOwner.STATION, null)
                .id();
        itemCustodyService.assignToMember(id, memberId, "Selbst Kontrolle");
        return id;
    }
}
