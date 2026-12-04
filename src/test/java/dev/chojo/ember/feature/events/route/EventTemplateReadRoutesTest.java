/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.events.route;

import dev.chojo.ember.api.RouteHarness;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.EventRefusal;
import dev.chojo.ember.feature.events.service.EventAuthority;
import dev.chojo.ember.feature.events.service.EventTemplateRestrictionService;
import dev.chojo.ember.feature.events.service.EventTemplateService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static dev.chojo.ember.api.RouteHarness.PREFIX;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The managers of a category read the templates to start their appointments from, while writing a
 * template stays with the keepers of the templates.
 */
class EventTemplateReadRoutesTest {
    private static final int STATION_ID = 3;
    private static final String TEMPLATES = PREFIX + "/event-templates";

    private EventTemplateService templates;

    @BeforeEach
    void setup() {
        templates = mock(EventTemplateService.class);
        when(templates.findByStation(STATION_ID)).thenReturn(List.of());
    }

    private RouteHarness serving(EventAuthority authority) {
        return RouteHarness.serving(
                new EventTemplateRoutes(templates, mock(EventTemplateRestrictionService.class), authority));
    }

    @Test
    void aCategoryManagerListsTheTemplates() {
        var harness = serving(EventAuthorityStub.managing(7));

        assertEquals(
                200,
                harness.call(STATION_ID, "GET", TEMPLATES, null, StationPermission.USER)
                        .code());
    }

    @Test
    void aMemberWhoManagesNoCategoryListsNoTemplates() {
        var harness = serving(EventAuthorityStub.none());

        assertEquals(
                EventRefusal.EVENTS_NOT_YOURS_TO_RUN,
                RouteHarness.refusalOf(harness.call(STATION_ID, "GET", TEMPLATES, null, StationPermission.USER)));
        verify(templates, never()).findByStation(anyInt());
    }

    @Test
    void whoeverEditsAppointmentsListsTheTemplatesAsBefore() {
        var harness = serving(EventAuthorityStub.none());

        assertEquals(
                200,
                harness.call(STATION_ID, "GET", TEMPLATES, null, StationPermission.EVENT_EDIT)
                        .code());
    }

    @Test
    void aCategoryManagerWritesNoTemplate() {
        var harness = serving(EventAuthorityStub.managing(7));

        assertEquals(
                403,
                harness.call(STATION_ID, "POST", TEMPLATES, "{\"name\": \"Jugend\"}", StationPermission.USER)
                        .code());
        verify(templates, never()).create(anyInt(), anyString());
    }
}
