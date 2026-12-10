/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.route;

import dev.chojo.ember.api.RouteHarness;
import dev.chojo.ember.api.TestSessions;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.feature.lending.service.LendingPeriods;
import org.junit.jupiter.api.Test;

import static dev.chojo.ember.api.RouteHarness.PREFIX;
import static dev.chojo.ember.api.RouteHarness.body;
import static dev.chojo.ember.api.RouteHarness.json;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** The station's lending settings are its lending managers' to read and set. */
class LendingSettingsRoutesTest {

    /** A lending manager reads and sets the longest a loan lasts; somebody who only borrows is refused. */
    @Test
    void theLongestPeriodIsTheLendingManagersToSet() {
        var periods = mock(LendingPeriods.class);
        when(periods.stationDays(3)).thenReturn(14);
        when(periods.setStationDays(3, 21)).thenReturn(21);
        var harness = RouteHarness.serving(new LendingSettingsRoutes(periods));
        var manager = harness.as(TestSessions.member(3, StationPermission.INVENTORY_LENDING_MANAGER));

        var forbidden = harness.request(client -> client.put(
                PREFIX + "/lending/settings",
                body("{\"longestDays\": 21}"),
                harness.as(TestSessions.member(3, StationPermission.INVENTORY_LENDING_MEMBER))));
        assertEquals(403, forbidden.code());
        verifyNoInteractions(periods);

        var read = harness.request(client -> client.get(PREFIX + "/lending/settings", manager));
        assertEquals(14, json(read).path("longestDays").asInt());

        var set = harness.request(
                client -> client.put(PREFIX + "/lending/settings", body("{\"longestDays\": 21}"), manager));
        assertEquals(21, json(set).path("longestDays").asInt());
        verify(periods).setStationDays(3, 21);
    }
}
