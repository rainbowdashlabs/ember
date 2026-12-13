/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.route;

import dev.chojo.ember.api.RouteHarness;
import dev.chojo.ember.api.TestSessions;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.feature.lending.service.LendingDeposits;
import dev.chojo.ember.feature.lending.service.LendingPeriods;
import org.junit.jupiter.api.Test;

import static dev.chojo.ember.api.RouteHarness.PREFIX;
import static dev.chojo.ember.api.RouteHarness.body;
import static dev.chojo.ember.api.RouteHarness.json;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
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
        var deposits = mock(LendingDeposits.class);
        var harness = RouteHarness.serving(new LendingSettingsRoutes(periods, deposits));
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

    /** The settings carry the most deposit a loan to a member asks; a cap below zero is refused before anything is set. */
    @Test
    void theMemberDepositCapIsSetWithTheSettings() {
        var periods = mock(LendingPeriods.class);
        when(periods.stationDays(3)).thenReturn(14);
        when(periods.setStationDays(3, 14)).thenReturn(14);
        var deposits = mock(LendingDeposits.class);
        when(deposits.memberCap(3)).thenReturn(5000);
        when(deposits.setMemberCap(3, 8000)).thenReturn(8000);
        var harness = RouteHarness.serving(new LendingSettingsRoutes(periods, deposits));
        var manager = harness.as(TestSessions.member(3, StationPermission.INVENTORY_LENDING_MANAGER));

        var read = harness.request(client -> client.get(PREFIX + "/lending/settings", manager));
        assertEquals(5000, json(read).path("memberDepositCapCents").asInt());

        var set = harness.request(client -> client.put(
                PREFIX + "/lending/settings", body("{\"longestDays\": 14, \"memberDepositCapCents\": 8000}"), manager));
        assertEquals(8000, json(set).path("memberDepositCapCents").asInt());

        var negative = harness.request(client -> client.put(
                PREFIX + "/lending/settings", body("{\"longestDays\": 21, \"memberDepositCapCents\": -1}"), manager));
        assertEquals(400, negative.code());
        verify(periods, never()).setStationDays(3, 21);
    }
}
