/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.inventory.route;

import dev.chojo.ember.api.RouteHarness;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.event.DomainEventBus;
import dev.chojo.ember.feature.account.entity.Account;
import dev.chojo.ember.feature.inventory.entity.InventoryType;
import dev.chojo.ember.feature.inventory.service.ItemDefectService;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.feature.station.service.StationService;
import dev.chojo.ember.repository.RepositoryTestBase;
import io.javalin.testtools.Response;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static dev.chojo.ember.api.RouteHarness.PREFIX;
import static dev.chojo.ember.api.RouteHarness.body;
import static dev.chojo.ember.api.RouteHarness.json;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

/** Whoever edits an inventory or runs its checks marks pieces damaged and repaired, nobody else. */
class ItemDefectRoutesTest extends RepositoryTestBase {
    private static Station station;
    private static Station elsewhere;
    private static Account account;
    private static StationMember member;
    private static int inventoryId;
    private static int strangerInventoryId;
    private static RouteHarness harness;

    @BeforeAll
    static void setup() {
        station = stationRepo.create("DefectRouteStation");
        elsewhere = stationRepo.create("DefectRouteElsewhere");
        account = accountRepo.create("defectroute@test.example", "Defekt", "Route");
        member = stationMemberRepo.create(station.id(), account.id());
        inventoryId = inventoryRepo
                .create(station.id(), "Atemschutz", InventoryType.INTERNAL, false)
                .id();
        strangerInventoryId = inventoryRepo
                .create(elsewhere.id(), "Fremdes", InventoryType.INTERNAL, false)
                .id();
        var service = new ItemDefectService(
                inventoryRepo,
                itemMovementService,
                mock(StationService.class),
                stationMemberRepo,
                accountRepo,
                procurementRepo,
                new DomainEventBus(Set.of()));
        harness = RouteHarness.serving(new ItemDefectRoutes(service, inventoryService))
                .withStations(stationRepo);
    }

    @AfterAll
    static void cleanup() {
        stationRepo.delete(station.id());
        stationRepo.delete(elsewhere.id());
        accountRepo.delete(account.id());
    }

    private static Response mark(int itemId, StationPermission... permissions) {
        return harness.request(client -> client.put(
                PREFIX + "/inventory-items/%d/defect".formatted(itemId),
                body("{\"note\": \"Ventil undicht\"}"),
                harness.as(signedIn(member, permissions))));
    }

    /** A member who runs checks marks a piece damaged, lists it, and marks it repaired. */
    @Test
    void aCheckerMarksDamagedAndRepaired() {
        int mask = inventoryRepo
                .createItem(inventoryId, "AS-1", "Maske", null, null)
                .id();

        var marked = mark(mask, StationPermission.INVENTORY_CHECK);
        assertEquals(200, marked.code());
        assertEquals(
                "Ventil undicht", json(marked).get("item").get("defectNote").asString());

        var listed = harness.request(client ->
                client.get(PREFIX + "/damaged-items", harness.as(signedIn(member, StationPermission.INVENTORY_CHECK))));
        assertEquals(200, listed.code());
        assertEquals(mask, json(listed).get(0).get("item").get("id").asInt());

        var repaired = harness.request(client -> client.delete(
                PREFIX + "/inventory-items/%d/defect".formatted(mask),
                null,
                harness.as(signedIn(member, StationPermission.INVENTORY_EDIT))));
        assertEquals(200, repaired.code());
        assertTrue(json(repaired).get("defectAt").isNull());
    }

    /** A reader may not mark a piece, and a piece of another station looks as though it were not there. */
    @Test
    void aReaderAndAStrangerAreRefused() {
        int mask = inventoryRepo
                .createItem(inventoryId, "AS-2", "Maske", null, null)
                .id();
        int foreign = inventoryRepo
                .createItem(strangerInventoryId, "FR-1", "Fremde Maske", null, null)
                .id();

        assertEquals(403, mark(mask, StationPermission.INVENTORY_READ).code());
        assertEquals(404, mark(foreign, StationPermission.INVENTORY_EDIT).code());
        var repairedElsewhere = harness.request(client -> client.delete(
                PREFIX + "/inventory-items/%d/defect".formatted(foreign),
                null,
                harness.as(signedIn(member, StationPermission.INVENTORY_EDIT))));
        assertEquals(404, repairedElsewhere.code());
        assertTrue(inventoryRepo.findItemById(foreign).orElseThrow().defectAt() == null);

        inventoryRepo.markDefect(foreign, "Fremder Schaden", null);
        inventoryRepo.markDefect(mask, "Eigener Schaden", null);
        var listed = harness.request(client ->
                client.get(PREFIX + "/damaged-items", harness.as(signedIn(member, StationPermission.INVENTORY_EDIT))));
        assertTrue(json(listed).size() > 0, "the station's own damaged piece is listed");
        for (var row : json(listed)) {
            assertTrue(row.get("item").get("id").asInt() != foreign, "another station's damaged piece is not listed");
        }
    }
}
