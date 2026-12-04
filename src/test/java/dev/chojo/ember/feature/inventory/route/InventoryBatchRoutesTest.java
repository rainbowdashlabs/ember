/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.inventory.route;

import dev.chojo.ember.api.RouteHarness;
import dev.chojo.ember.api.TestSessions;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.GeneralRefusal;
import dev.chojo.ember.feature.inventory.entity.Inventory;
import dev.chojo.ember.feature.inventory.entity.InventoryType;
import dev.chojo.ember.feature.inventory.entity.ItemFieldValues;
import dev.chojo.ember.feature.inventory.service.InventoryBatchService;
import dev.chojo.ember.feature.inventory.service.InventoryBatchService.PieceBatchResult;
import dev.chojo.ember.feature.inventory.service.InventoryService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static dev.chojo.ember.api.RouteHarness.PREFIX;
import static dev.chojo.ember.api.RouteHarness.body;
import static dev.chojo.ember.api.RouteHarness.json;
import static dev.chojo.ember.api.RouteHarness.refusalOf;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Changes to several pieces at once, over HTTP: the station's own inventory only, with the right rights. */
class InventoryBatchRoutesTest {
    private static final int STATION = 3;
    private static final int INVENTORY = 5;
    private static final String BASE = PREFIX + "/inventories/" + INVENTORY + "/items";

    private InventoryBatchService batch;
    private RouteHarness harness;

    @BeforeEach
    void setup() {
        batch = mock(InventoryBatchService.class);
        var inventory = mock(InventoryService.class);
        when(inventory.findById(INVENTORY))
                .thenReturn(Optional.of(new Inventory(
                        INVENTORY,
                        STATION,
                        "Kabel",
                        InventoryType.INTERNAL,
                        false,
                        false,
                        false,
                        null,
                        null,
                        null,
                        "")));
        harness = RouteHarness.serving(new InventoryBatchRoutes(batch, inventory));
    }

    @Test
    void theThreeChangesReachTheService() {
        when(batch.place(anyInt(), anyInt(), any(), any())).thenReturn(new PieceBatchResult(2, 1));
        when(batch.setField(anyInt(), any(), any(), any(), any())).thenReturn(new PieceBatchResult(2, 0));
        when(batch.clearIds(anyInt(), any(), any())).thenReturn(new PieceBatchResult(1, 1));
        var storage = harness.as(TestSessions.member(STATION, StationPermission.INVENTORY_STORAGE));
        var editor = harness.as(TestSessions.member(STATION, StationPermission.INVENTORY_EDIT));

        harness.run((server, client) -> {
            var placed = json(client.post(
                    BASE + "/container/batch", body("{\"itemIds\": [1, 2, 3], \"containerId\": 9}"), storage));
            assertEquals(2, placed.path("set").asInt());
            assertEquals(1, placed.path("skipped").asInt());
            assertEquals(
                    2,
                    json(client.post(
                                    BASE + "/field/batch",
                                    body("{\"itemIds\": [1, 2], \"key\": \"length\", "
                                            + "\"value\": {\"kind\": \"TEXT\", \"value\": \"20 m\"}}"),
                                    editor))
                            .path("set")
                            .asInt());
            assertEquals(
                    1,
                    json(client.post(BASE + "/internal-id/clear", body("{\"itemIds\": [1, 2]}"), editor))
                            .path("set")
                            .asInt());
        });

        verify(batch).place(STATION, INVENTORY, List.of(1, 2, 3), 9);
        verify(batch).setField(INVENTORY, List.of(1, 2), "length", new ItemFieldValues.ItemTextValue("20 m"), null);
        verify(batch).clearIds(INVENTORY, List.of(1, 2), null);
    }

    @Test
    void theSharedFieldsOfTheSelectionAreListed() {
        when(batch.commonFields(INVENTORY, List.of(1, 2))).thenReturn(List.of());
        var editor = harness.as(TestSessions.member(STATION, StationPermission.INVENTORY_EDIT));

        harness.run((server, client) -> assertEquals(
                200,
                client.post(BASE + "/field/common", body("{\"itemIds\": [1, 2]}"), editor)
                        .code()));

        verify(batch).commonFields(INVENTORY, List.of(1, 2));
    }

    @Test
    void anotherStationsInventoryAndMissingRightsAreRefused() {
        var foreign = harness.as(TestSessions.member(4, StationPermission.INVENTORY_EDIT));
        var reader = harness.as(TestSessions.member(STATION, StationPermission.INVENTORY_READ));

        harness.run((server, client) -> {
            assertEquals(
                    GeneralRefusal.NOT_YOURS_TO_OPEN,
                    refusalOf(client.post(BASE + "/internal-id/clear", body("{\"itemIds\": [1]}"), foreign)));
            assertEquals(
                    403,
                    client.post(BASE + "/field/batch", body("{\"itemIds\": [1], \"key\": \"x\"}"), reader)
                            .code());
            assertEquals(
                    403,
                    client.post(BASE + "/container/batch", body("{\"itemIds\": [1]}"), reader)
                            .code());
        });

        verify(batch, never()).clearIds(anyInt(), any(), any());
        verify(batch, never()).setField(anyInt(), any(), any(), any(), any());
    }
}
