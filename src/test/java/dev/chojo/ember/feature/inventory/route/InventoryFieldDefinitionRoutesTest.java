/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.inventory.route;

import dev.chojo.ember.api.RouteHarness;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.feature.account.entity.Account;
import dev.chojo.ember.feature.inventory.entity.InventoryType;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.question.FieldType;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.repository.RepositoryTestBase;
import io.javalin.testtools.Response;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

import java.util.ArrayList;
import java.util.List;

import static dev.chojo.ember.api.RouteHarness.PREFIX;
import static dev.chojo.ember.api.RouteHarness.body;
import static dev.chojo.ember.api.RouteHarness.json;
import static dev.chojo.ember.api.RouteHarness.refusalOf;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The field routes over HTTP: a field is shown in lending only when switched on and never when it
 * names members, and the fields of a piece or a new piece are laid out for a chosen kind of the
 * same inventory.
 */
class InventoryFieldDefinitionRoutesTest extends RepositoryTestBase {
    private static Station station;
    private static Station elsewhere;
    private static Account account;
    private static StationMember member;
    private static int inventoryId;
    private static int radioKindId;
    private static int strangerKindId;
    private static int pieceId;
    private static RouteHarness harness;

    @BeforeAll
    static void setup() {
        station = stationRepo.create("FieldRouteStation");
        elsewhere = stationRepo.create("FieldRouteElsewhere");
        account = accountRepo.create("fieldroute@test.example", "Field", "Route");
        member = stationMemberRepo.create(station.id(), account.id());
        inventoryId = inventoryRepo
                .create(station.id(), "Funk", InventoryType.INTERNAL, false, false)
                .id();
        int strangerInventoryId = inventoryRepo
                .create(elsewhere.id(), "Fremdfunk", InventoryType.INTERNAL, false, false)
                .id();
        radioKindId = artRepo.create(inventoryId, "Handfunkgerät", "", 0).id();
        strangerKindId =
                artRepo.create(strangerInventoryId, "Fremdgerät", "", 0).id();
        pieceId = inventoryRepo
                .createItem(inventoryId, "FR-1", "Gerät 1", null, null)
                .id();
        fieldDefinitionService.create(inventoryId, "note", "Notiz", FieldType.TEXT, false, 0, null);
        fieldDefinitionService.create(inventoryId, radioKindId, null, "band", "Band", FieldType.TEXT, false, 1, null);
        harness = RouteHarness.serving(new InventoryFieldDefinitionRoutes(fieldDefinitionService, inventoryService))
                .withStations(stationRepo);
    }

    @AfterAll
    static void cleanup() {
        stationRepo.delete(station.id());
        stationRepo.delete(elsewhere.id());
        accountRepo.delete(account.id());
    }

    private static Response get(String path, StationPermission... permissions) {
        return harness.request(client -> client.get(PREFIX + path, harness.as(signedIn(member, permissions))));
    }

    private static List<String> keysOf(Response response) {
        assertEquals(200, response.code());
        List<String> keys = new ArrayList<>();
        for (JsonNode field : json(response)) keys.add(field.get("key").asString());
        return keys;
    }

    @Test
    void aPieceIsLaidOutUnderAChosenKindOfItsInventory() {
        String path = "/inventory-items/%d/fields".formatted(pieceId);

        assertEquals(List.of("note"), keysOf(get(path, StationPermission.INVENTORY_READ)));
        assertEquals(
                List.of("note", "band"), keysOf(get(path + "?artId=" + radioKindId, StationPermission.INVENTORY_READ)));
        assertEquals(
                "I-344",
                refusalOf(get(path + "?artId=" + strangerKindId, StationPermission.INVENTORY_READ))
                        .code());
    }

    @Test
    void aNewPieceIsLaidOutUnderAChosenKindOfTheInventory() {
        String path = "/inventories/%d/fields/resolved".formatted(inventoryId);

        assertEquals(List.of("note"), keysOf(get(path, StationPermission.INVENTORY_READ)));
        assertEquals(
                List.of("note", "band"), keysOf(get(path + "?artId=" + radioKindId, StationPermission.INVENTORY_READ)));
        assertEquals(
                "I-345",
                refusalOf(get(path + "?artId=" + strangerKindId, StationPermission.INVENTORY_READ))
                        .code());
    }

    @Test
    void theFieldsOfANewPieceNeedTheRightToReadTheInventory() {
        assertEquals(
                403,
                get("/inventories/%d/fields/resolved".formatted(inventoryId)).code());
    }

    private static JsonNode createField(String sharedPart) {
        Response created = harness.request(client -> client.post(
                PREFIX + "/inventories/%d/fields".formatted(inventoryId),
                body("""
                        {"key": "length", "label": "Länge", "fieldType": "TEXT", "required": false,
                         "sortOrder": 5, "config": {"kind": "TEXT", "multiline": false, "maxLength": 50}%s}""".formatted(sharedPart)),
                harness.as(signedIn(member, StationPermission.INVENTORY_READ, StationPermission.INVENTORY_EDIT))));
        assertEquals(201, created.code());
        return json(created);
    }

    private static JsonNode updateField(int fieldId, String sharedPart) {
        Response updated = harness.request(client -> client.put(
                PREFIX + "/inventories/%d/fields/%d".formatted(inventoryId, fieldId),
                body("""
                        {"label": "Länge", "required": false, "sortOrder": 5,
                         "config": {"kind": "TEXT", "multiline": false, "maxLength": 50}%s}""".formatted(sharedPart)),
                harness.as(signedIn(member, StationPermission.INVENTORY_READ, StationPermission.INVENTORY_EDIT))));
        assertEquals(200, updated.code());
        return json(updated);
    }

    @Test
    void aFieldIsSharedInLendingOnlyWhenSwitchedOn() {
        JsonNode unsaid = createField("");
        assertFalse(unsaid.get("sharedInLending").asBoolean(), "a field created without the switch stays internal");
        fieldDefinitionService.delete(unsaid.get("id").asInt());

        JsonNode field = createField(", \"sharedInLending\": true");
        assertTrue(field.get("sharedInLending").asBoolean());
        int fieldId = field.get("id").asInt();

        assertTrue(
                updateField(fieldId, "").get("sharedInLending").asBoolean(),
                "an update that leaves the switch out keeps it as it was");
        assertFalse(updateField(fieldId, ", \"sharedInLending\": false")
                .get("sharedInLending")
                .asBoolean());
        assertFalse(
                updateField(fieldId, ", \"sharedInLending\": null")
                        .get("sharedInLending")
                        .asBoolean(),
                "an update sending nothing for the switch keeps it as it was");

        fieldDefinitionService.delete(fieldId);
    }

    @Test
    void aPieceOfAKindIsLaidOutWithoutItsKindWhenAskedFor() {
        int radio = inventoryRepo
                .createItem(inventoryId, "FR-2", "Gerät 2", null, radioKindId, null, null, null)
                .id();
        String path = "/inventory-items/%d/fields".formatted(radio);

        assertEquals(List.of("note", "band"), keysOf(get(path, StationPermission.INVENTORY_READ)));
        assertEquals(List.of("note"), keysOf(get(path + "?noKind=true", StationPermission.INVENTORY_READ)));
        assertEquals(
                List.of("note"),
                keysOf(get(path + "?noKind=true&artId=" + radioKindId, StationPermission.INVENTORY_READ)),
                "no kind wins over a kind named beside it");

        inventoryRepo.deleteItem(radio);
    }

    @Test
    void aFieldNamingMembersIsNeverShared() {
        Response refused = harness.request(client -> client.post(
                PREFIX + "/inventories/%d/fields".formatted(inventoryId),
                body("""
                        {"key": "holder", "label": "Halter", "fieldType": "MEMBER", "required": false,
                         "sortOrder": 6, "config": null, "sharedInLending": true}"""),
                harness.as(signedIn(member, StationPermission.INVENTORY_READ, StationPermission.INVENTORY_EDIT))));
        assertEquals("I-343", refusalOf(refused).code());
    }
}
