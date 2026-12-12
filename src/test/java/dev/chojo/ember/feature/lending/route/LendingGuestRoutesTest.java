/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.route;

import dev.chojo.ember.api.RouteHarness;
import dev.chojo.ember.api.TestSessions;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.feature.lending.service.GuestLoanService;
import org.junit.jupiter.api.Test;

import static dev.chojo.ember.api.RouteHarness.PREFIX;
import static dev.chojo.ember.api.RouteHarness.body;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

class LendingGuestRoutesTest {

    /** Only a lending manager enters a loan for a guest, and it is entered for the manager's station. */
    @Test
    void aLendingManagerLendsToAGuest() {
        var service = mock(GuestLoanService.class);
        var harness = RouteHarness.serving(new LendingGuestRoutes(service));
        String ask = "{\"name\": \"Familie Muster\", \"mail\": \"m@example.test\", \"dateFrom\": \"2030-06-14\","
                + " \"lines\": [{\"inventoryId\": 4, \"quantity\": 2}]}";

        var forbidden = harness.request(client -> client.post(
                PREFIX + "/lending/guest-loans",
                body(ask),
                harness.as(TestSessions.member(3, StationPermission.INVENTORY_LENDING_REQUEST))));
        assertEquals(403, forbidden.code());
        verifyNoInteractions(service);

        harness.request(client -> client.post(
                PREFIX + "/lending/guest-loans",
                body(ask),
                harness.as(TestSessions.member(3, StationPermission.INVENTORY_LENDING_MANAGER))));
        verify(service).lendToGuest(eq(3), anyInt(), any());
    }
}
