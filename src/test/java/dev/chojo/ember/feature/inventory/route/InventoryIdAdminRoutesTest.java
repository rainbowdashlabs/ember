/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.inventory.route;

import dev.chojo.ember.api.RouteHarness;
import dev.chojo.ember.api.TestSessions;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.feature.inventory.service.InventoryIdSettings;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static dev.chojo.ember.api.RouteHarness.PREFIX;
import static dev.chojo.ember.api.RouteHarness.body;
import static dev.chojo.ember.api.RouteHarness.json;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** The instance setting on ids of pieces, which only an administrator reads and changes. */
class InventoryIdAdminRoutesTest {
    private static final String PATH = PREFIX + "/admin/inventory/ids";

    private InventoryIdSettings settings;
    private RouteHarness harness;

    @BeforeEach
    void setup() {
        settings = mock(InventoryIdSettings.class);
        when(settings.idsTakenTwiceAcrossInstance()).thenReturn(3);
        harness = RouteHarness.serving(new InventoryIdAdminRoutes(settings));
    }

    @Test
    void anAdministratorSeesTheDuplicatesBeforeTurningItOn() {
        when(settings.uniqueAcrossInstance()).thenReturn(false, true);

        harness.run((server, client) -> {
            var read = json(client.get(PATH, harness.as(TestSessions.administrator())));
            assertEquals(3, read.path("idsTakenTwice").asInt());
            var written = json(client.put(
                    PATH, body("{\"uniqueAcrossInstance\": true}"), harness.as(TestSessions.administrator())));
            assertTrue(written.path("uniqueAcrossInstance").asBoolean());
        });

        verify(settings).setUniqueAcrossInstance(true);
    }

    @Test
    void aStationManagerNeitherReadsNorChangesIt() {
        var manager = TestSessions.member(1, StationPermission.INVENTORY_MANAGER);

        harness.run((server, client) -> {
            assertEquals(403, client.get(PATH, harness.as(manager)).code());
            assertEquals(
                    403,
                    client.put(PATH, body("{\"uniqueAcrossInstance\": true}"), harness.as(manager))
                            .code());
        });

        verify(settings, never()).setUniqueAcrossInstance(anyBoolean());
    }
}
