/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.system.service;

import dev.chojo.ember.event.DomainEventBus;
import dev.chojo.ember.feature.events.service.EventCrudService;
import dev.chojo.ember.feature.inventory.entity.InventoryType;
import dev.chojo.ember.feature.inventory.entity.ItemOwner;
import dev.chojo.ember.feature.inventory.service.ItemDefectService;
import dev.chojo.ember.feature.lostandfound.service.LostAndFoundImageService;
import dev.chojo.ember.feature.lostandfound.service.LostAndFoundService;
import dev.chojo.ember.feature.quiz.service.QuizTestService;
import dev.chojo.ember.feature.station.service.StationService;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;

/**
 * The replacement the video demo names for a swap is a piece that can be handed out. Which stocked pieces the
 * inventory band marks damaged differs from one seed to the next, and a demo reset that named a damaged one failed
 * as a whole.
 */
class DemoVideoSeederTest extends DemoTestBase {

    /** A damaged piece on the shelf is passed over for a whole one. */
    @Test
    void aDamagedPieceIsNeverTheSpare() {
        var run = seedDemoStations();
        var station = run.primaryStation();
        var member = station.members().anfaenger().getFirst();
        int inventoryId = inventoryRepo
                .create(station.stationId(), "Videotausch " + System.nanoTime(), InventoryType.MIXED, false)
                .id();
        var worn = inventoryRepo.createItem(inventoryId, "VT-1", "Jacke", null, null, ItemOwner.STATION, null);
        itemCustodyService.assignToMember(worn.id(), member.id(), "Video Tausch");
        int damaged = inventoryRepo
                .createItem(inventoryId, "VT-2", "Jacke", null, null, ItemOwner.STATION, null)
                .id();
        int whole = inventoryRepo
                .createItem(inventoryId, "VT-3", "Jacke", null, null, ItemOwner.STATION, null)
                .id();
        new ItemDefectService(
                        inventoryRepo,
                        itemMovementService,
                        mock(StationService.class),
                        stationMemberRepo,
                        accountRepo,
                        procurementRepo,
                        new DomainEventBus(Set.of()))
                .markDamaged(station.stationId(), station.adminMember().id(), damaged, "Reißverschluss kaputt");

        var seeder = new DemoVideoSeeder(
                attendanceRepo,
                inventoryRepo,
                itemMovementService,
                mock(EventCrudService.class),
                stationMailProviderRepo,
                mock(LostAndFoundService.class),
                mock(LostAndFoundImageService.class),
                formRepo,
                quizTestRepo,
                mock(QuizTestService.class),
                accountRepo,
                stationMemberRepo,
                itemCustodyService,
                new DemoClock(Clock.systemUTC()));

        assertEquals(
                whole, seeder.spareBesides(inventoryRepo.findItemById(worn.id()).orElseThrow()));
    }
}
