/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.generator.route;

import dev.chojo.ember.api.RouteHarness;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.EventRefusal;
import dev.chojo.ember.feature.events.entity.StationEvent;
import dev.chojo.ember.feature.events.route.EventAuthorityStub;
import dev.chojo.ember.feature.events.route.EventVisibility;
import dev.chojo.ember.feature.events.service.EventAuthority;
import dev.chojo.ember.feature.events.service.EventTemplateService;
import dev.chojo.ember.feature.generator.service.AppointmentDocumentService;
import dev.chojo.ember.feature.generator.service.EventRequirementService;
import dev.chojo.ember.feature.generator.service.ParticipantCopyService;
import dev.chojo.ember.feature.generator.service.TemplateQuery;
import io.javalin.testtools.Response;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static dev.chojo.ember.api.RouteHarness.PREFIX;
import static dev.chojo.ember.api.RouteHarness.refusalOf;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The documents an appointment asks for, kept by a member who manages one event category: those of an
 * appointment of their category and none of another category's. The templates on offer stay closed to a
 * member without a category.
 */
class CategoryManagerAppointmentDocumentRoutesTest {
    private static final int STATION_ID = 3;
    private static final int YOUTH = 1;
    private static final int DRILLS = 2;
    private static final int YOUTH_EVENT = 40;
    private static final int DRILL_EVENT = 41;
    private static final String CHOSEN = "{\"templateIds\": [4]}";

    private EventRequirementService requirements;
    private EventVisibility visibility;

    @BeforeEach
    void mockServices() {
        requirements = mock(EventRequirementService.class);
        when(requirements.forEvent(anyInt())).thenReturn(List.of());
        when(requirements.setForEvent(any(), anyInt(), anyList())).thenReturn(List.of());
        when(requirements.offered(any(), any())).thenReturn(new TemplateQuery.TemplatePage(List.of(), 0, 0, 20));
        visibility = mock(EventVisibility.class);
        var youth = event(YOUTH_EVENT, YOUTH);
        var drill = event(DRILL_EVENT, DRILLS);
        when(visibility.requireVisibleEvent(any(), eq(YOUTH_EVENT))).thenReturn(youth);
        when(visibility.requireVisibleEvent(any(), eq(DRILL_EVENT))).thenReturn(drill);
    }

    private static StationEvent event(int id, @Nullable Integer categoryId) {
        var event = mock(StationEvent.class);
        when(event.id()).thenReturn(id);
        when(event.stationId()).thenReturn(STATION_ID);
        when(event.categoryId()).thenReturn(categoryId);
        return event;
    }

    private Response call(EventAuthority authority, String method, String path, @Nullable String json) {
        var harness = RouteHarness.serving(new AppointmentDocumentRoutes(
                requirements,
                mock(AppointmentDocumentService.class),
                mock(ParticipantCopyService.class),
                visibility,
                mock(EventTemplateService.class),
                authority));
        return harness.call(STATION_ID, method, PREFIX + path, json, StationPermission.USER);
    }

    private Response asManager(String method, String path, @Nullable String json) {
        return call(EventAuthorityStub.managing(YOUTH), method, path, json);
    }

    @Test
    void theManagerReadsTheDocumentsTheirAppointmentsAskForOnly() {
        assertEquals(
                200,
                asManager("GET", "/events/" + YOUTH_EVENT + "/document-requirements", null)
                        .code());
        assertEquals(
                EventRefusal.EVENT_NOT_YOURS_TO_MANAGE,
                refusalOf(asManager("GET", "/events/" + DRILL_EVENT + "/document-requirements", null)));
        verify(requirements).forEvent(YOUTH_EVENT);
        verify(requirements, never()).forEvent(DRILL_EVENT);
    }

    @Test
    void theManagerSetsTheDocumentsTheirAppointmentsAskForOnly() {
        assertEquals(
                200,
                asManager("PUT", "/events/" + YOUTH_EVENT + "/document-requirements", CHOSEN)
                        .code());
        assertEquals(
                EventRefusal.EVENT_NOT_YOURS_TO_MANAGE,
                refusalOf(asManager("PUT", "/events/" + DRILL_EVENT + "/document-requirements", CHOSEN)));
        verify(requirements).setForEvent(any(), eq(YOUTH_EVENT), eq(List.of(4)));
        verify(requirements, never()).setForEvent(any(), eq(DRILL_EVENT), anyList());
    }

    @Test
    void theTemplatesOnOfferAreReadByWhoeverPlansAppointments() {
        assertEquals(
                200, asManager("GET", "/document-requirements/templates", null).code());
        assertEquals(
                EventRefusal.EVENTS_NOT_YOURS_TO_RUN,
                refusalOf(call(EventAuthorityStub.none(), "GET", "/document-requirements/templates", null)));
        verify(requirements).offered(any(), any());
    }
}
