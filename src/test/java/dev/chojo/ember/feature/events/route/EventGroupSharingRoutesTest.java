/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.events.route;

import dev.chojo.ember.api.RouteHarness;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.EventRefusal;
import dev.chojo.ember.feature.events.entity.EventGroupShare;
import dev.chojo.ember.feature.events.entity.PartnerPlaces;
import dev.chojo.ember.feature.events.entity.RegistrationStatus;
import dev.chojo.ember.feature.events.service.EventGroupPartnerService;
import dev.chojo.ember.feature.federation.entity.ShareScope;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static dev.chojo.ember.api.RouteHarness.PREFIX;
import static dev.chojo.ember.api.RouteHarness.json;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class EventGroupSharingRoutesTest {
    private static final int STATION_ID = 3;
    private static final int EVENT_GROUP_ID = 70;
    private static final String EVENT_GROUP = PREFIX + "/events/groups/" + EVENT_GROUP_ID;

    private EventGroupPartnerService partners;
    private RouteHarness harness;

    @BeforeEach
    void serve() {
        partners = mock(EventGroupPartnerService.class);
        when(partners.findShare(STATION_ID, EVENT_GROUP_ID))
                .thenReturn(Optional.of(new EventGroupShare(EVENT_GROUP_ID, ShareScope.SPECIFIC, List.of(4))));
        when(partners.signUps(STATION_ID, EVENT_GROUP_ID)).thenReturn(List.of());
        harness = RouteHarness.serving(new EventGroupSharingRoutes(partners));
    }

    @Test
    void onlyWhoeverSharesAppointmentsSharesAnEventGroup() {
        String share = "{\"scope\": \"SPECIFIC\", \"partnerIds\": [4]}";
        assertEquals(
                403,
                harness.call(STATION_ID, "PUT", EVENT_GROUP + "/federation", share, StationPermission.EVENT_EDIT)
                        .code());
        verify(partners, never()).share(anyInt(), anyInt(), any(), anyList(), any());

        assertEquals(
                200,
                harness.call(
                                STATION_ID,
                                "PUT",
                                EVENT_GROUP + "/federation",
                                share,
                                StationPermission.EVENT_EDIT,
                                StationPermission.EVENTS_FEDERATE)
                        .code());
        verify(partners).share(STATION_ID, EVENT_GROUP_ID, ShareScope.SPECIFIC, List.of(4), null);

        var read = json(
                harness.call(STATION_ID, "GET", EVENT_GROUP + "/federation", null, StationPermission.EVENTS_FEDERATE));
        assertEquals("SPECIFIC", read.get("scope").asString());
        assertEquals(
                204,
                harness.call(STATION_ID, "DELETE", EVENT_GROUP + "/federation", null, StationPermission.EVENTS_FEDERATE)
                        .code());
        verify(partners).unshare(STATION_ID, EVENT_GROUP_ID);
    }

    @Test
    void onlyWhoeverHandlesRegistrationsSeesAndDecidesPartnerSignUps() {
        assertEquals(
                403,
                harness.call(STATION_ID, "GET", EVENT_GROUP + "/partner-sign-ups", null, StationPermission.USER)
                        .code());
        assertEquals(
                200,
                harness.call(
                                STATION_ID,
                                "GET",
                                EVENT_GROUP + "/partner-sign-ups",
                                null,
                                StationPermission.EVENT_REGISTRATION)
                        .code());

        String accept = "{\"status\": \"ACCEPTED\"}";
        assertEquals(
                204,
                harness.call(
                                STATION_ID,
                                "PUT",
                                EVENT_GROUP + "/partner-sign-ups/9/status",
                                accept,
                                StationPermission.EVENT_REGISTRATION)
                        .code());
        verify(partners).decide(STATION_ID, EVENT_GROUP_ID, 9, RegistrationStatus.ACCEPTED, false);
    }

    @Test
    void onlyWhoeverHandlesRegistrationsPutsPartnerSignUpsOnTheWaitingListAndReordersIt() {
        String queue = "{\"ids\": [11, 12]}";
        assertEquals(
                403,
                harness.call(STATION_ID, "POST", EVENT_GROUP + "/partner-sign-ups/queue", queue, StationPermission.USER)
                        .code());
        assertEquals(
                204,
                harness.call(
                                STATION_ID,
                                "POST",
                                EVENT_GROUP + "/partner-sign-ups/queue",
                                queue,
                                StationPermission.EVENT_REGISTRATION)
                        .code());
        verify(partners).moveToQueue(STATION_ID, EVENT_GROUP_ID, List.of(11, 12));

        String position = EVENT_GROUP + "/partner-sign-ups/11/queue-position";
        assertEquals(
                EventRefusal.QUEUE_POSITION_MISSING,
                RouteHarness.refusalOf(
                        harness.call(STATION_ID, "PUT", position, "{}", StationPermission.EVENT_REGISTRATION)));
        assertEquals(
                204,
                harness.call(STATION_ID, "PUT", position, "{\"position\": 2}", StationPermission.EVENT_REGISTRATION)
                        .code());
        verify(partners).moveInQueue(STATION_ID, EVENT_GROUP_ID, 11, 2);
    }

    /**
     * Whoever handles registrations reads what each partner was given, with its places taken; only an
     * event manager hands places out. An event group of another station is not there.
     */
    @Test
    void partnerPlacesAreReadByRegistrarsAndSetByEventManagers() {
        when(partners.partnerPlaces(STATION_ID, EVENT_GROUP_ID))
                .thenReturn(List.of(new EventGroupPartnerService.PartnerPlacesTaken(
                        new PartnerPlaces(EVENT_GROUP_ID, 4, 3, true), 2)));
        when(partners.partnerPlaces(STATION_ID, 71)).thenThrow(EventRefusal.EVENT_GROUP_NOT_HERE.raise());
        assertEquals(
                403,
                harness.call(STATION_ID, "GET", EVENT_GROUP + "/partner-places", null, StationPermission.USER)
                        .code());
        var read = json(harness.call(
                        STATION_ID, "GET", EVENT_GROUP + "/partner-places", null, StationPermission.EVENT_REGISTRATION))
                .path(0);
        assertEquals(4, read.path("partnerId").asInt());
        assertEquals(3, read.path("slotBudget").asInt());
        assertEquals(2, read.path("taken").asInt());
        assertEquals(
                404,
                harness.call(
                                STATION_ID,
                                "GET",
                                PREFIX + "/events/groups/71/partner-places",
                                null,
                                StationPermission.EVENT_REGISTRATION)
                        .code());

        String places = "{\"slotBudget\": 3, \"partnerConfirms\": true}";
        assertEquals(
                403,
                harness.call(
                                STATION_ID,
                                "PUT",
                                EVENT_GROUP + "/partner-places/4",
                                places,
                                StationPermission.EVENT_REGISTRATION)
                        .code());
        verify(partners, never()).arrangePartnerPlaces(anyInt(), anyInt(), anyInt(), any(), anyBoolean());
        assertEquals(
                200,
                harness.call(
                                STATION_ID,
                                "PUT",
                                EVENT_GROUP + "/partner-places/4",
                                places,
                                StationPermission.EVENT_MANAGER)
                        .code());
        verify(partners).arrangePartnerPlaces(STATION_ID, EVENT_GROUP_ID, 4, 3, true);
    }
}
