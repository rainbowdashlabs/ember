/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.inventory.route;

import dev.chojo.ember.api.RouteHarness;
import dev.chojo.ember.api.TestSessions;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.InventoryRefusal;
import dev.chojo.ember.feature.inventory.entity.ItemLoss;
import dev.chojo.ember.feature.inventory.service.ItemLossService;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static dev.chojo.ember.api.RouteHarness.PREFIX;
import static dev.chojo.ember.api.RouteHarness.body;
import static dev.chojo.ember.api.RouteHarness.json;
import static dev.chojo.ember.api.RouteHarness.refusalOf;
import static dev.chojo.ember.api.TestSessions.MEMBER_ID;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Booking pieces as replaced and reading a member's losses over HTTP, and who may do either. */
class ItemLossRoutesTest {
    private static final int STATION = 3;

    private static ItemLoss jacket() {
        return new ItemLoss(
                11,
                STATION,
                5,
                "Jacken",
                21,
                "Rita",
                "Jacke",
                "J-1",
                "52",
                Instant.EPOCH,
                null,
                null,
                Instant.EPOCH,
                null);
    }

    @Test
    void aPieceIsBookedAsReplacedOnlyByWhoeverEditsTheInventoryAndOnlyAtItsStation() {
        var losses = mock(ItemLossService.class);
        when(losses.markReplaced(STATION, 7, MEMBER_ID, null)).thenReturn(jacket());
        when(losses.markReplaced(STATION, 8, MEMBER_ID, null))
                .thenThrow(InventoryRefusal.REPLACED_PIECE_NOT_HERE.raise());
        var harness = RouteHarness.serving(new ItemLossRoutes(losses));
        var editor = harness.as(TestSessions.member(STATION, StationPermission.INVENTORY_EDIT));
        var reader = harness.as(TestSessions.member(STATION, StationPermission.INVENTORY_READ));

        harness.run((server, client) -> {
            var booked = client.put(PREFIX + "/inventory-items/7/replaced", body(""), editor);
            assertEquals(200, booked.code());
            assertEquals("J-1", json(booked).path("internalId").asText());
            assertEquals(
                    InventoryRefusal.REPLACED_PIECE_NOT_HERE,
                    refusalOf(client.put(PREFIX + "/inventory-items/8/replaced", body(""), editor)));
            assertEquals(
                    403,
                    client.put(PREFIX + "/inventory-items/7/replaced", body(""), reader)
                            .code());
        });
    }

    @Test
    void aMembersLossesAreReadOnlyByWhoeverReadsTheInventory() {
        var losses = mock(ItemLossService.class);
        when(losses.lossesOf(STATION, 21)).thenReturn(List.of(jacket()));
        var harness = RouteHarness.serving(new ItemLossRoutes(losses));
        var reader = harness.as(TestSessions.member(STATION, StationPermission.INVENTORY_READ));
        var buyer = harness.as(TestSessions.member(STATION, StationPermission.INVENTORY_PROCUREMENT));

        harness.run((server, client) -> {
            var read = client.get(PREFIX + "/station-members/21/inventory-losses", reader);
            assertEquals(200, read.code());
            assertEquals("Jacke", json(read).get(0).path("itemName").asText());
            assertEquals(
                    403,
                    client.get(PREFIX + "/station-members/21/inventory-losses", buyer)
                            .code());
        });
    }
}
