/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.route;

import dev.chojo.ember.api.RouteHarness;
import dev.chojo.ember.api.TestSessions;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.FederationRefusal;
import dev.chojo.ember.feature.federation.entity.ShareGrant;
import dev.chojo.ember.feature.federation.entity.ShareLevel;
import dev.chojo.ember.feature.federation.entity.ShareScope;
import dev.chojo.ember.feature.lending.entity.LendingAudience;
import dev.chojo.ember.feature.lending.service.InventoryShareOverviewService;
import dev.chojo.ember.feature.lending.service.InventoryShareOverviewService.ShareDetail;
import dev.chojo.ember.feature.lending.service.InventoryShareOverviewService.SharePartner;
import dev.chojo.ember.feature.lending.service.InventoryShareService;
import dev.chojo.ember.feature.lending.service.InventoryShareService.ShareChange;
import dev.chojo.ember.feature.lending.service.LendingOfferService;
import org.junit.jupiter.api.Test;

import java.util.List;

import static dev.chojo.ember.api.RouteHarness.PREFIX;
import static dev.chojo.ember.api.RouteHarness.body;
import static dev.chojo.ember.api.RouteHarness.json;
import static dev.chojo.ember.api.RouteHarness.refusalOf;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** The overview of what a station offers comes from the overview service, for the asking station. */
class InventoryShareRoutesTest {

    @Test
    void theOverviewListsTheStationsShareRowsAsDescribed() {
        var overview = mock(InventoryShareOverviewService.class);
        when(overview.overview(3, LendingAudience.PARTNERS))
                .thenReturn(List.of(new ShareDetail(
                        null,
                        "Zelte",
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        true,
                        List.of(new SharePartner(7, "Wache Nord")),
                        List.of())));
        var harness = RouteHarness.serving(
                new InventoryShareRoutes(mock(InventoryShareService.class), overview, mock(LendingOfferService.class)));

        var answer = harness.request(client -> client.get(
                PREFIX + "/lending/shares",
                harness.as(TestSessions.member(3, StationPermission.INVENTORY_LENDING_MANAGER))));

        var row = json(answer).path(0);
        assertEquals("Zelte", row.path("inventoryName").asString());
        assertEquals(
                "Wache Nord", row.path("partners").path(0).path("stationName").asString());
    }

    /** The offer is the lending manager's, reads the partner named, and refuses one that is not a number. */
    @Test
    void theOfferReadsThePartnerNamed() {
        var offer = mock(LendingOfferService.class);
        when(offer.offer(anyInt(), any(), any(), anyBoolean())).thenReturn(List.of());
        var harness = RouteHarness.serving(new InventoryShareRoutes(
                mock(InventoryShareService.class), mock(InventoryShareOverviewService.class), offer));

        var forbidden = harness.request(client -> client.get(
                PREFIX + "/lending/offer",
                harness.as(TestSessions.member(3, StationPermission.INVENTORY_LENDING_REQUEST))));
        assertEquals(403, forbidden.code());

        var manager = TestSessions.member(3, StationPermission.INVENTORY_LENDING_MANAGER);
        harness.request(client -> client.get(PREFIX + "/lending/offer?partnerId=9", harness.as(manager)));
        verify(offer).offer(3, LendingAudience.PARTNERS, 9, false);
        var refused =
                harness.request(client -> client.get(PREFIX + "/lending/offer?partnerId=nord", harness.as(manager)));
        assertEquals(FederationRefusal.LENDING_PARTNER_NOT_A_NUMBER, refusalOf(refused));
    }

    /** Bulk changes are the lending manager's and reach the service as one call for the station. */
    @Test
    void bulkChangesAreOneCall() {
        var shares = mock(InventoryShareService.class);
        var harness = RouteHarness.serving(new InventoryShareRoutes(
                shares, mock(InventoryShareOverviewService.class), mock(LendingOfferService.class)));
        String changes =
                "{\"changes\": [{\"level\": \"INVENTORY\", \"id\": 4, \"grant\": null}, {\"level\": \"ART\", \"id\": 5, "
                        + "\"grant\": \"GRANT\", \"scope\": \"ALL_PARTNERS\"}]}";

        var forbidden = harness.request(client -> client.put(
                PREFIX + "/lending/shares/bulk",
                body(changes),
                harness.as(TestSessions.member(3, StationPermission.INVENTORY_LENDING_REQUEST))));
        assertEquals(403, forbidden.code());

        var done = harness.request(client -> client.put(
                PREFIX + "/lending/shares/bulk",
                body(changes),
                harness.as(TestSessions.member(3, StationPermission.INVENTORY_LENDING_MANAGER))));
        assertEquals(204, done.code());
        verify(shares)
                .applyAll(
                        3,
                        LendingAudience.PARTNERS,
                        List.of(
                                new ShareChange(ShareLevel.INVENTORY, 4, null, null, null),
                                new ShareChange(ShareLevel.ART, 5, ShareGrant.GRANT, ShareScope.ALL_PARTNERS, null)));
    }

    /** Every share call names its level; the public offer is read as the public sees it, and no level is made up. */
    @Test
    void theLevelTravelsWithEveryCall() {
        var shares = mock(InventoryShareService.class);
        var offer = mock(LendingOfferService.class);
        when(offer.offer(anyInt(), any(), any(), anyBoolean())).thenReturn(List.of());
        var harness = RouteHarness.serving(
                new InventoryShareRoutes(shares, mock(InventoryShareOverviewService.class), offer));
        var manager = TestSessions.member(3, StationPermission.INVENTORY_LENDING_MANAGER);

        harness.request(
                client -> client.get(PREFIX + "/lending/offer?audience=PUBLIC&viewAs=true", harness.as(manager)));
        verify(offer).offer(3, LendingAudience.PUBLIC, null, true);

        var removed = harness.request(
                client -> client.delete(PREFIX + "/lending/shares/art/5?audience=MEMBERS", null, harness.as(manager)));
        assertEquals(204, removed.code());
        verify(shares).removeArtShare(3, LendingAudience.MEMBERS, 5);

        var refused = harness.request(
                client -> client.delete(PREFIX + "/lending/shares/art/5?audience=FRIENDS", null, harness.as(manager)));
        assertEquals(FederationRefusal.LENDING_AUDIENCE_UNKNOWN, refusalOf(refused));
    }
}
