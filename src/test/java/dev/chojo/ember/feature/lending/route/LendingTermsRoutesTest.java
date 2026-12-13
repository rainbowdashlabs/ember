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
import dev.chojo.ember.feature.federation.entity.ShareLevel;
import dev.chojo.ember.feature.lending.entity.LendingAudience;
import dev.chojo.ember.feature.lending.entity.LendingTerms;
import dev.chojo.ember.feature.lending.entity.LinePrice;
import dev.chojo.ember.feature.lending.entity.PriceUnit;
import dev.chojo.ember.feature.lending.service.LendingTermsService;
import dev.chojo.ember.feature.lending.service.LendingTermsService.BulkTermsChange;
import dev.chojo.ember.feature.lending.service.LendingTermsService.TermsChange;
import org.junit.jupiter.api.Test;

import java.util.List;

import static dev.chojo.ember.api.RouteHarness.PREFIX;
import static dev.chojo.ember.api.RouteHarness.body;
import static dev.chojo.ember.api.RouteHarness.json;
import static dev.chojo.ember.api.RouteHarness.refusalOf;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class LendingTermsRoutesTest {

    private static final LendingTerms ROW = new LendingTerms(
            1, 3, LendingAudience.PUBLIC, null, 5, null, LinePrice.of(PriceUnit.PER_DAY, 700, null), 10, null, 0, null);

    /** Terms are the lending manager's; each call reaches the service with its level and its gear. */
    @Test
    void termsAreSetPerLevelAndGear() {
        var service = mock(LendingTermsService.class);
        when(service.set(anyInt(), any(), any(), anyInt(), any())).thenReturn(ROW);
        when(service.list(3, LendingAudience.PUBLIC)).thenReturn(List.of(ROW));
        var harness = RouteHarness.serving(new LendingTermsRoutes(service));
        var manager = TestSessions.member(3, StationPermission.INVENTORY_LENDING_MANAGER);
        String terms = "{\"dayCents\": 700, \"weekCents\": 3000, \"maxPerRequest\": 10}";

        var forbidden = harness.request(client -> client.put(
                PREFIX + "/lending/terms/art/5?audience=PUBLIC",
                body(terms),
                harness.as(TestSessions.member(3, StationPermission.INVENTORY_LENDING_REQUEST))));
        assertEquals(403, forbidden.code());
        verifyNoInteractions(service);

        var set = harness.request(client ->
                client.put(PREFIX + "/lending/terms/art/5?audience=PUBLIC", body(terms), harness.as(manager)));
        assertEquals(700, json(set).path("price").path("dayCents").asInt());
        verify(service)
                .set(
                        3,
                        LendingAudience.PUBLIC,
                        ShareLevel.ART,
                        5,
                        new TermsChange(700, null, 3000, null, null, 10, null, null, null));

        var listed =
                harness.request(client -> client.get(PREFIX + "/lending/terms?audience=PUBLIC", harness.as(manager)));
        assertEquals(5, json(listed).path(0).path("artId").asInt());

        var removed = harness.request(
                client -> client.delete(PREFIX + "/lending/terms/item/8?audience=MEMBERS", null, harness.as(manager)));
        assertEquals(204, removed.code());
        verify(service).remove(3, LendingAudience.MEMBERS, ShareLevel.ITEM, 8);
    }

    /** Bulk changes reach the service as one call of the level named. */
    @Test
    void bulkChangesAreOneCall() {
        var service = mock(LendingTermsService.class);
        var harness = RouteHarness.serving(new LendingTermsRoutes(service));
        String changes = "{\"changes\": [{\"level\": \"INVENTORY\", \"id\": 4, \"rentalCents\": 100}]}";

        var done = harness.request(client -> client.put(
                PREFIX + "/lending/terms/bulk?audience=MEMBERS",
                body(changes),
                harness.as(TestSessions.member(3, StationPermission.INVENTORY_LENDING_MANAGER))));

        assertEquals(204, done.code());
        verify(service)
                .applyAll(
                        eq(3),
                        eq(LendingAudience.MEMBERS),
                        eq(List.of(new BulkTermsChange(
                                ShareLevel.INVENTORY, 4, null, null, null, 100, null, null, null, false, null))));
    }

    /** A level has to be named, and terms holding nothing remove their row. */
    @Test
    void theLevelIsNamedAndEmptyTermsRemoveTheRow() {
        var service = mock(LendingTermsService.class);
        var harness = RouteHarness.serving(new LendingTermsRoutes(service));
        var manager = TestSessions.member(3, StationPermission.INVENTORY_LENDING_MANAGER);

        var missing = harness.request(client -> client.get(PREFIX + "/lending/terms", harness.as(manager)));
        assertEquals(FederationRefusal.LENDING_AUDIENCE_UNKNOWN, refusalOf(missing));
        var unknown =
                harness.request(client -> client.get(PREFIX + "/lending/terms?audience=FRIENDS", harness.as(manager)));
        assertEquals(FederationRefusal.LENDING_AUDIENCE_UNKNOWN, refusalOf(unknown));
        verifyNoInteractions(service);

        var cleared = harness.request(client ->
                client.put(PREFIX + "/lending/terms/item/8?audience=PUBLIC", body("{}"), harness.as(manager)));
        assertEquals(204, cleared.code());
    }
}
