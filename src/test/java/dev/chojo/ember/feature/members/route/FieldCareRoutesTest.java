/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.members.route;

import dev.chojo.ember.api.RouteHarness;
import dev.chojo.ember.api.TestSessions;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.feature.members.entity.FieldCare;
import dev.chojo.ember.feature.members.entity.FieldCareAccess;
import dev.chojo.ember.feature.members.service.FieldCareService;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static dev.chojo.ember.api.RouteHarness.PREFIX;
import static dev.chojo.ember.api.RouteHarness.body;
import static dev.chojo.ember.api.RouteHarness.json;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Who looks after a field is set by whoever configures the fields and shown to whoever manages groups. */
class FieldCareRoutesTest {
    private static final int STATION = 3;

    private final FieldCareService care = mock(FieldCareService.class);
    private final RouteHarness harness = RouteHarness.serving(new FieldCareRoutes(care));

    @Test
    void theFieldConfigurationSetsTheCaretakers() {
        var configurer = harness.as(TestSessions.member(STATION, StationPermission.MEMBER_FIELDS));
        var saved = List.of(new FieldCare(5, 4, FieldCareAccess.EDIT), new FieldCare(5, 6, FieldCareAccess.READ));
        when(care.replace(STATION, 5, saved, Set.of(StationPermission.MEMBER_FIELDS)))
                .thenReturn(saved);
        when(care.caretakersOf(STATION, 5)).thenReturn(saved);

        harness.run((server, client) -> {
            var answered = json(client.put(PREFIX + "/profile-fields/5/caretakers", body("""
                            {"caretakers": [{"groupId": 4, "access": "EDIT"}, {"groupId": 6}]}"""), configurer));
            assertEquals(2, answered.size());
            assertEquals("EDIT", answered.get(0).path("access").asString());
            assertEquals(
                    2,
                    json(client.get(PREFIX + "/profile-fields/5/caretakers", configurer))
                            .size());
        });

        verify(care).replace(STATION, 5, saved, Set.of(StationPermission.MEMBER_FIELDS));
    }

    @Test
    void anEmptyRequestLeavesTheFieldToTheManagement() {
        var configurer = harness.as(TestSessions.member(STATION, StationPermission.MEMBER_FIELDS));

        harness.run((server, client) -> assertEquals(
                200,
                client.put(PREFIX + "/profile-fields/5/caretakers", body("{}"), configurer)
                        .code()));

        verify(care).replace(STATION, 5, List.of(), Set.of(StationPermission.MEMBER_FIELDS));
    }

    @Test
    void theGroupPageShowsWhatAGroupLooksAfter() {
        when(care.caredBy(STATION, 4)).thenReturn(List.of(new FieldCare(5, 4, FieldCareAccess.READ)));
        var groupManager = harness.as(TestSessions.member(STATION, StationPermission.MEMBER_MANAGE_GROUP));

        harness.run((server, client) -> assertEquals(
                5,
                json(client.get(PREFIX + "/groups/4/cared-fields", groupManager))
                        .get(0)
                        .path("fieldId")
                        .asInt()));
    }

    @Test
    void nobodyElseReachesThem() {
        var member = harness.as(TestSessions.member(STATION, StationPermission.USER, StationPermission.MEMBER_LIST));

        harness.run((server, client) -> {
            assertEquals(
                    403,
                    client.get(PREFIX + "/profile-fields/5/caretakers", member).code());
            assertEquals(
                    403,
                    client.put(PREFIX + "/profile-fields/5/caretakers", body("{}"), member)
                            .code());
            assertEquals(
                    403, client.get(PREFIX + "/groups/4/cared-fields", member).code());
        });

        verify(care, never()).replace(eq(STATION), eq(5), eq(List.of()), any());
    }
}
