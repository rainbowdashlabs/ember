/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.events.route;

import dev.chojo.ember.api.RouteHarness;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.feature.events.entity.EventGroupDetails;
import dev.chojo.ember.feature.events.entity.EventTemplate;
import dev.chojo.ember.feature.events.entity.RegistrationDeadline;
import dev.chojo.ember.feature.events.entity.WithdrawalDeadlineOwner;
import dev.chojo.ember.feature.events.service.EventCrudService;
import dev.chojo.ember.feature.events.service.EventGroupGuards;
import dev.chojo.ember.feature.events.service.EventGroupService;
import dev.chojo.ember.feature.events.service.EventTemplateService;
import dev.chojo.ember.feature.events.service.WithdrawalDeadlineService;
import dev.chojo.ember.repository.EventGroupFixtures;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;

import static dev.chojo.ember.api.RouteHarness.json;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The withdrawal deadline over HTTP: read with when it closes for a date, and set only by whoever edits appointments,
 * on an appointment, an event group or a template of their own station.
 */
class WithdrawalDeadlineRoutesTest {
    private static final int STATION_ID = 3;
    private static final int EVENT = 9;
    private static final int EVENT_GROUP = 4;
    private static final int TEMPLATE = 12;
    private static final int FOREIGN_TEMPLATE = 13;
    private static final String RELATIVE = "{\"kind\":\"RELATIVE\",\"offsetMinutes\":2880,\"anchor\":\"MIDNIGHT\"}";

    private WithdrawalDeadlineService deadlines;
    private RouteHarness harness;

    @BeforeEach
    void serve() {
        deadlines = mock(WithdrawalDeadlineService.class);
        when(deadlines.get(any(), anyInt())).thenReturn(RegistrationDeadline.none());
        when(deadlines.set(any(), anyInt(), any())).thenAnswer(call -> call.getArgument(2));
        var crudService = mock(EventCrudService.class);
        var event = EventAuthorityStub.event(EVENT, STATION_ID, null);
        when(crudService.findById(EVENT)).thenReturn(Optional.of(event));
        var visibility = mock(EventVisibility.class);
        when(visibility.requireVisibleEvent(any(), anyInt())).thenReturn(event);
        var eventGroups = mock(EventGroupService.class);
        var eventGroup = EventGroupFixtures.eventGroup(
                EVENT_GROUP, STATION_ID, new EventGroupDetails("Lehrgang", null, null, null, false, null, null, null));
        when(eventGroups.requireEventGroup(STATION_ID, EVENT_GROUP)).thenReturn(eventGroup);
        var guards = mock(EventGroupGuards.class);
        when(guards.requireOpen(any(), anyInt())).thenReturn(eventGroup);
        var templates = mock(EventTemplateService.class);
        var own = template(TEMPLATE, STATION_ID);
        var foreign = template(FOREIGN_TEMPLATE, STATION_ID + 1);
        when(templates.findById(TEMPLATE)).thenReturn(Optional.of(own));
        when(templates.findById(FOREIGN_TEMPLATE)).thenReturn(Optional.of(foreign));
        harness = RouteHarness.serving(new WithdrawalDeadlineRoutes(
                deadlines, crudService, visibility, EventAuthorityStub.none(), eventGroups, guards, templates));
    }

    private static EventTemplate template(int id, int stationId) {
        var template = mock(EventTemplate.class);
        when(template.id()).thenReturn(id);
        when(template.stationId()).thenReturn(stationId);
        return template;
    }

    /** A member reads when withdrawing closes for a date, the instant the service works out. */
    @Test
    void aMemberReadsWhenWithdrawingClosesForADate() {
        var date = LocalDate.of(2027, 7, 10);
        when(deadlines.closesAt(EVENT, date)).thenReturn(Optional.of(Instant.parse("2027-07-03T00:00:00Z")));

        var answer = harness.call(
                STATION_ID,
                "GET",
                RouteHarness.PREFIX + "/events/" + EVENT + "/withdrawal-deadline?date=" + date,
                null,
                StationPermission.USER);

        assertEquals(200, answer.code());
        assertEquals("2027-07-03T00:00:00Z", json(answer).get("closesAt").asText());
    }

    /** Only whoever edits appointments sets the deadline of an appointment or an event group. */
    @Test
    void onlyWhoeverEditsAppointmentsSetsTheDeadline() {
        assertEquals(
                403,
                harness.call(
                                STATION_ID,
                                "PUT",
                                RouteHarness.PREFIX + "/events/" + EVENT + "/withdrawal-deadline",
                                RELATIVE,
                                StationPermission.USER)
                        .code());
        assertEquals(
                403,
                harness.call(
                                STATION_ID,
                                "PUT",
                                RouteHarness.PREFIX + "/events/groups/" + EVENT_GROUP + "/withdrawal-deadline",
                                RELATIVE,
                                StationPermission.USER)
                        .code());
        verify(deadlines, never()).set(any(), anyInt(), any());

        assertEquals(
                200,
                harness.call(
                                STATION_ID,
                                "PUT",
                                RouteHarness.PREFIX + "/events/" + EVENT + "/withdrawal-deadline",
                                RELATIVE,
                                StationPermission.USER,
                                StationPermission.EVENT_EDIT)
                        .code());
        verify(deadlines).set(any(WithdrawalDeadlineOwner.class), any(Integer.class), any());
    }

    /** A template of another station is not found, and its deadline is left alone. */
    @Test
    void aTemplateOfAnotherStationIsNotFound() {
        assertEquals(
                200,
                harness.call(
                                STATION_ID,
                                "PUT",
                                RouteHarness.PREFIX + "/event-templates/" + TEMPLATE + "/withdrawal-deadline",
                                RELATIVE,
                                StationPermission.EVENT_MANAGE_TEMPLATE)
                        .code());
        assertEquals(
                404,
                harness.call(
                                STATION_ID,
                                "PUT",
                                RouteHarness.PREFIX + "/event-templates/" + FOREIGN_TEMPLATE + "/withdrawal-deadline",
                                RELATIVE,
                                StationPermission.EVENT_MANAGE_TEMPLATE)
                        .code());
        verify(deadlines, never()).set(eq(WithdrawalDeadlineOwner.TEMPLATE), eq(FOREIGN_TEMPLATE), any());
    }
}
