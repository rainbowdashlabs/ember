/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.inventory.route;

import dev.chojo.ember.api.RouteHarness;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.InventoryRefusal;
import dev.chojo.ember.feature.account.entity.Account;
import dev.chojo.ember.feature.inventory.entity.InventoryType;
import dev.chojo.ember.feature.inventory.repository.InventorySetRepository;
import dev.chojo.ember.feature.inventory.service.InventoryPictureService;
import dev.chojo.ember.feature.inventory.service.InventorySetService;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.feature.station.entity.StationModule;
import dev.chojo.ember.repository.RepositoryTestBase;
import io.javalin.testtools.Response;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static dev.chojo.ember.api.RouteHarness.PREFIX;
import static dev.chojo.ember.api.RouteHarness.body;
import static dev.chojo.ember.api.RouteHarness.json;
import static dev.chojo.ember.api.RouteHarness.refusalOf;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;

/** Sets are made by whoever edits the inventory, read by whoever reads it, and only while the station lends. */
class InventorySetRoutesTest extends RepositoryTestBase {

    private static Station station;
    private static Station elsewhere;
    private static Account account;
    private static StationMember member;
    private static int inventoryId;
    private static int strangerInventoryId;
    private static int tent;
    private static InventorySetRoutes routes;

    @BeforeAll
    static void setup() {
        station = stationRepo.create("SetRouteStation");
        elsewhere = stationRepo.create("SetRouteElsewhere");
        account = accountRepo.create("setroute@test.example", "Set", "Route");
        member = stationMemberRepo.create(station.id(), account.id());
        inventoryId = inventoryRepo
                .create(station.id(), "Festmaterial", InventoryType.INTERNAL, false, false)
                .id();
        strangerInventoryId = inventoryRepo
                .create(elsewhere.id(), "Fremdes", InventoryType.INTERNAL, false, false)
                .id();
        tent = artRepo.create(inventoryId, "Zelt", "", 0).id();
        routes = new InventorySetRoutes(
                new InventorySetService(
                        new InventorySetRepository(), inventoryRepo, artRepo, mock(InventoryPictureService.class)),
                inventoryService);
    }

    @AfterAll
    static void cleanup() {
        stationRepo.delete(station.id());
        stationRepo.delete(elsewhere.id());
        accountRepo.delete(account.id());
    }

    private static Response send(RouteHarness harness, int inventory, String json, StationPermission... permissions) {
        return harness.request(client -> client.post(
                PREFIX + "/inventories/%d/sets".formatted(inventory),
                body(json),
                harness.as(signedIn(member, permissions))));
    }

    private static Response list(RouteHarness harness, StationPermission... permissions) {
        return harness.request(client -> client.get(
                PREFIX + "/inventories/%d/sets".formatted(inventoryId), harness.as(signedIn(member, permissions))));
    }

    private static String tentSet(String name) {
        return "{\"name\": \"%s\", \"description\": \"\", \"position\": 0, \"parts\": [{\"artId\": %d, \"quantity\": 2}]}"
                .formatted(name, tent);
    }

    @Test
    void anEditorMakesASetAndAReaderSeesIt() {
        var harness = RouteHarness.serving(routes).withStations(stationRepo);

        var made = send(
                harness,
                inventoryId,
                tentSet("Zeltpaket"),
                StationPermission.INVENTORY_READ,
                StationPermission.INVENTORY_EDIT);
        assertEquals(201, made.code());
        int setId = json(made).get("id").asInt();

        var listed = json(list(harness, StationPermission.INVENTORY_READ));
        assertEquals("Zeltpaket", listed.get(0).get("name").asString());
        assertEquals(2, listed.get(0).get("parts").get(0).get("quantity").asInt());

        var removed = harness.request(client -> client.delete(
                PREFIX + "/inventories/%d/sets/%d".formatted(inventoryId, setId),
                null,
                harness.as(signedIn(member, StationPermission.INVENTORY_READ, StationPermission.INVENTORY_EDIT))));
        assertEquals(204, removed.code());
    }

    @Test
    void aReaderAStrangerAndAStationThatDoesNotLendMayNotMakeOne() {
        var harness = RouteHarness.serving(routes).withStations(stationRepo);
        assertEquals(
                403,
                send(harness, inventoryId, tentSet("Leser"), StationPermission.INVENTORY_READ)
                        .code());
        var stranger = send(
                harness,
                strangerInventoryId,
                tentSet("Fremd"),
                StationPermission.INVENTORY_READ,
                StationPermission.INVENTORY_EDIT);
        assertEquals(404, stranger.code(), "another station's inventory is not here");

        var notLending =
                RouteHarness.serving(routes).withStations(stationRepo).withModulesOff(StationModule.INVENTORY_LENDING);
        assertEquals(404, list(notLending, StationPermission.INVENTORY_READ).code(), "lending is switched off");
    }

    @Test
    void aTooLongDescriptionIsRefused() {
        var harness = RouteHarness.serving(routes).withStations(stationRepo);
        String text = "x".repeat(DescriptionRequest.MAX_LENGTH + 1);
        var answer = send(
                harness,
                inventoryId,
                "{\"name\": \"Lang\", \"description\": \"%s\", \"position\": 0, \"parts\": [{\"artId\": %d, \"quantity\": 1}]}"
                        .formatted(text, tent),
                StationPermission.INVENTORY_READ,
                StationPermission.INVENTORY_EDIT);
        assertEquals(InventoryRefusal.DESCRIPTION_TOO_LONG, refusalOf(answer));
    }

    /** A set is changed and removed only through its own inventory; through another it is not there. */
    @Test
    void aSetIsReachedOnlyThroughItsInventory() {
        var harness = RouteHarness.serving(routes).withStations(stationRepo);
        int otherInventory = inventoryRepo
                .create(station.id(), "Anderes Material", InventoryType.INTERNAL, false, false)
                .id();
        var made = send(
                harness,
                inventoryId,
                tentSet("Eigenes Paket"),
                StationPermission.INVENTORY_READ,
                StationPermission.INVENTORY_EDIT);
        int setId = json(made).get("id").asInt();
        var editor = signedIn(member, StationPermission.INVENTORY_READ, StationPermission.INVENTORY_EDIT);

        var changed = harness.request(client -> client.put(
                PREFIX + "/inventories/%d/sets/%d".formatted(otherInventory, setId),
                body(tentSet("Gekapert")),
                harness.as(editor)));
        assertEquals(InventoryRefusal.SET_NOT_HERE, refusalOf(changed));
        var removed = harness.request(client -> client.delete(
                PREFIX + "/inventories/%d/sets/%d".formatted(otherInventory, setId), null, harness.as(editor)));
        assertEquals(InventoryRefusal.SET_NOT_HERE, refusalOf(removed));
        assertEquals(
                "Eigenes Paket",
                json(list(harness, StationPermission.INVENTORY_READ))
                        .get(0)
                        .get("name")
                        .asString());

        harness.request(client -> client.delete(
                PREFIX + "/inventories/%d/sets/%d".formatted(inventoryId, setId), null, harness.as(editor)));
    }
}
