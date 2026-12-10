/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.route;

import dev.chojo.ember.api.RouteHarness;
import dev.chojo.ember.api.TestSessions;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.feature.lending.entity.RentalSettings;
import dev.chojo.ember.feature.lending.service.RentalSettingsService;
import org.junit.jupiter.api.Test;

import java.util.List;

import static dev.chojo.ember.api.RouteHarness.PREFIX;
import static dev.chojo.ember.api.RouteHarness.body;
import static dev.chojo.ember.api.RouteHarness.json;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class LendingRentalRoutesTest {

    /** The rental settings and questions are the lending manager's, for the manager's own station. */
    @Test
    void theSettingsAreTheLendingManagers() {
        var service = mock(RentalSettingsService.class);
        when(service.settings(3)).thenReturn(RentalSettings.defaults(3));
        when(service.canOpen(3)).thenReturn(true);
        when(service.longestRetentionDays()).thenReturn(180);
        var harness = RouteHarness.serving(new LendingRentalRoutes(service));

        var forbidden = harness.request(client -> client.get(
                PREFIX + "/lending/rental/settings",
                harness.as(TestSessions.member(3, StationPermission.INVENTORY_LENDING_REQUEST))));
        assertEquals(403, forbidden.code());
        verifyNoInteractions(service);

        var manager = TestSessions.member(3, StationPermission.INVENTORY_LENDING_MANAGER);
        var read = harness.request(client -> client.get(PREFIX + "/lending/rental/settings", harness.as(manager)));
        assertTrue(json(read).path("canOpen").asBoolean());
        assertEquals(12, json(read).path("settings").path("horizonMonths").asInt());
        assertEquals(180, json(read).path("longestRetentionDays").asInt());

        var ordered = harness.request(client -> client.put(
                PREFIX + "/lending/rental/fields/order", body("{\"fieldIds\": [5, 4]}"), harness.as(manager)));
        assertEquals(204, ordered.code());
        verify(service).reorderFields(3, List.of(5, 4));

        harness.request(client -> client.delete(PREFIX + "/lending/rental/fields/5", null, harness.as(manager)));
        verify(service).deleteField(eq(3), eq(5));
        harness.request(client -> client.post(
                PREFIX + "/lending/rental/fields",
                body("{\"name\": \"Wofür?\", \"fieldType\": \"TEXT\", \"required\": true}"),
                harness.as(manager)));
        verify(service).addField(eq(3), any());
    }
}
