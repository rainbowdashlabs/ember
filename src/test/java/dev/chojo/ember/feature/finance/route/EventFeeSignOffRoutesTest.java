/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.route;

import dev.chojo.ember.api.RouteHarness;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.EventRefusal;
import dev.chojo.ember.feature.events.route.EventAuthorityStub;
import dev.chojo.ember.feature.events.service.EventAuthority;
import dev.chojo.ember.feature.events.service.EventCrudService;
import dev.chojo.ember.feature.events.service.EventGroupService;
import dev.chojo.ember.feature.finance.service.EventDuesService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.Optional;

import static dev.chojo.ember.api.RouteHarness.refusalOf;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Keeping a withdrawn member's fee owed is for whoever runs the appointment or handles its sign-ups. */
class EventFeeSignOffRoutesTest {
    private static final int STATION_ID = 3;
    private static final int EVENT = 9;
    private static final int FOREIGN_EVENT = 10;
    private static final int CATEGORY = 7;
    private static final String KEEP = "{\"eventId\":9,\"date\":\"2027-07-10\",\"memberId\":21}";

    private EventDuesService eventDues;
    private EventCrudService crudService;

    @BeforeEach
    void serve() {
        eventDues = mock(EventDuesService.class);
        crudService = mock(EventCrudService.class);
        when(crudService.findById(EVENT))
                .thenReturn(Optional.of(EventAuthorityStub.event(EVENT, STATION_ID, CATEGORY)));
        when(crudService.findById(FOREIGN_EVENT))
                .thenReturn(Optional.of(EventAuthorityStub.event(FOREIGN_EVENT, STATION_ID + 1, CATEGORY)));
    }

    private RouteHarness serving(EventAuthority authority) {
        return RouteHarness.serving(
                new EventFeeSignOffRoutes(eventDues, crudService, authority, mock(EventGroupService.class)));
    }

    @Test
    void aMemberWhoRunsNothingIsRefusedAndAnEventManagerKeepsTheFee() {
        var harness = serving(EventAuthorityStub.none());
        var refused = harness.call(
                STATION_ID,
                "POST",
                RouteHarness.PREFIX + "/finance/dues/plans/event/keep",
                KEEP,
                StationPermission.USER);
        assertEquals(EventRefusal.EVENTS_NOT_YOURS_TO_RUN, refusalOf(refused));
        verify(eventDues, never()).keepAfterSignOff(any(), anyInt(), anyInt(), any());

        var kept = harness.call(
                STATION_ID,
                "POST",
                RouteHarness.PREFIX + "/finance/dues/plans/event/keep",
                KEEP,
                StationPermission.USER,
                StationPermission.EVENT_MANAGER);
        assertEquals(204, kept.code());
        verify(eventDues).keepAfterSignOff(any(), eq(EVENT), eq(21), eq(LocalDate.of(2027, 7, 10)));
    }

    /** Whoever handles the sign-ups of the appointment's category keeps the fee without being an event manager. */
    @Test
    void whoeverHandlesTheSignUpsKeepsTheFee() {
        var harness = serving(EventAuthorityStub.managing(CATEGORY));

        var kept = harness.call(
                STATION_ID,
                "POST",
                RouteHarness.PREFIX + "/finance/dues/plans/event/keep",
                KEEP,
                StationPermission.USER);

        assertEquals(204, kept.code());
        verify(eventDues).keepAfterSignOff(any(), eq(EVENT), eq(21), eq(LocalDate.of(2027, 7, 10)));
    }

    /** An appointment of another station is not found, whoever asks. */
    @Test
    void anAppointmentOfAnotherStationIsNotFound() {
        var harness = serving(EventAuthorityStub.managing(CATEGORY));

        var answer = harness.call(
                STATION_ID,
                "POST",
                RouteHarness.PREFIX + "/finance/dues/plans/event/keep",
                "{\"eventId\":10,\"date\":\"2027-07-10\",\"memberId\":21}",
                StationPermission.USER,
                StationPermission.EVENT_MANAGER);

        assertEquals(404, answer.code());
        verify(eventDues, never()).keepAfterSignOff(any(), anyInt(), anyInt(), any());
    }
}
