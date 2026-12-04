/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.generator.route;

import dev.chojo.ember.api.RouteHarness;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.EventRefusal;
import dev.chojo.ember.feature.events.entity.EventGroup;
import dev.chojo.ember.feature.events.route.EventAuthorityStub;
import dev.chojo.ember.feature.events.service.EventAuthority;
import dev.chojo.ember.feature.events.service.EventGroupGuards;
import dev.chojo.ember.feature.events.service.EventGroupService;
import dev.chojo.ember.feature.generator.service.EventRequirementService;
import dev.chojo.ember.repository.EventGroupFixtures;
import io.javalin.testtools.Response;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static dev.chojo.ember.api.RouteHarness.PREFIX;
import static dev.chojo.ember.api.RouteHarness.refusalOf;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class EventGroupRequirementRoutesTest {
    private static final int STATION_ID = 3;
    private static final int EVENT_GROUP_ID = 70;
    private static final String REQUIREMENTS = PREFIX + "/events/groups/" + EVENT_GROUP_ID + "/document-requirements";
    private static final EventGroup GROUP = EventGroupFixtures.eventGroup(EVENT_GROUP_ID, STATION_ID, "Jugendflamme");

    private EventRequirementService requirements;
    private EventGroupGuards readGuards;
    private RouteHarness harness;
    private EventGroupService eventGroups;

    @BeforeEach
    void serve() {
        requirements = mock(EventRequirementService.class);
        readGuards = mock(EventGroupGuards.class);
        eventGroups = mock(EventGroupService.class);
        when(eventGroups.requireEventGroup(STATION_ID, EVENT_GROUP_ID)).thenReturn(GROUP);
        when(readGuards.requireOpen(any(), anyInt())).thenReturn(GROUP);
        when(requirements.forEventGroup(EVENT_GROUP_ID)).thenReturn(List.of());
        when(requirements.setForEventGroup(any(), anyInt(), anyList())).thenReturn(List.of());
        serve(EventAuthorityStub.none());
    }

    private void serve(EventAuthority authority) {
        harness =
                RouteHarness.serving(new EventGroupRequirementRoutes(requirements, eventGroups, readGuards, authority));
    }

    @Test
    void theManagersOfTheGroupsCategorySetItAndNobodyElse() {
        String chosen = "{\"templateIds\": [4]}";
        serve(EventAuthorityStub.filedUnder(6, Set.of(7)));
        assertEquals(
                EventRefusal.EVENT_GROUP_NOT_YOURS_TO_MANAGE, refusalOf(call("PUT", chosen, StationPermission.USER)));
        verify(requirements, never()).setForEventGroup(any(), anyInt(), anyList());

        serve(EventAuthorityStub.filedUnder(6, Set.of(6)));
        assertEquals(200, call("PUT", chosen, StationPermission.USER).code());
        verify(requirements).setForEventGroup(any(), anyInt(), anyList());
    }

    private Response call(String method, String json, StationPermission... permissions) {
        return harness.call(STATION_ID, method, REQUIREMENTS, json, permissions);
    }

    @Test
    void membersReadWhatAGroupTheyMayOpenAsksFor() {
        assertEquals(200, call("GET", null, StationPermission.USER).code());

        when(readGuards.requireOpen(any(), anyInt())).thenThrow(EventRefusal.EVENT_GROUP_NOT_HERE.raise());
        assertEquals(404, call("GET", null, StationPermission.USER).code());
    }

    @Test
    void onlyWhoeverEditsAppointmentsSetsIt() {
        String chosen = "{\"templateIds\": [4, 5]}";
        assertEquals(403, call("PUT", chosen, StationPermission.USER).code());
        verify(requirements, never()).setForEventGroup(any(), anyInt(), anyList());

        assertEquals(200, call("PUT", chosen, StationPermission.EVENT_EDIT).code());
        verify(requirements).setForEventGroup(any(), anyInt(), anyList());
    }
}
