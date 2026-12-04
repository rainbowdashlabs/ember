/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.equipment.route;

import dev.chojo.ember.api.RouteHarness;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.EventRefusal;
import dev.chojo.ember.feature.equipment.entity.EquipmentChoices;
import dev.chojo.ember.feature.equipment.entity.EquipmentNeed;
import dev.chojo.ember.feature.equipment.service.EquipmentChoiceService;
import dev.chojo.ember.feature.equipment.service.EquipmentNeedService;
import dev.chojo.ember.feature.events.entity.StationEvent;
import dev.chojo.ember.feature.events.route.EventAuthorityStub;
import dev.chojo.ember.feature.events.route.EventVisibility;
import dev.chojo.ember.feature.events.service.EventCrudService;
import io.javalin.testtools.Response;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static dev.chojo.ember.api.RouteHarness.PREFIX;
import static dev.chojo.ember.api.RouteHarness.refusalOf;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The equipment an appointment needs, written by a member who manages one event category: lines of an
 * appointment of their category, and none of an appointment of another category.
 */
class CategoryManagerEquipmentNeedRoutesTest {
    private static final int STATION_ID = 3;
    private static final int YOUTH = 1;
    private static final int DRILLS = 2;
    private static final int YOUTH_EVENT = 40;
    private static final int DRILL_EVENT = 41;
    private static final int YOUTH_NEED = 9;
    private static final int DRILL_NEED = 10;
    private static final String LINE = "{\"inventoryId\": 1, \"quantity\": 2}";

    private EquipmentNeedService needs;
    private EquipmentChoiceService choices;
    private RouteHarness harness;

    @BeforeEach
    void serve() {
        var events = mock(EventCrudService.class);
        var youth = event(YOUTH_EVENT, YOUTH);
        var drill = event(DRILL_EVENT, DRILLS);
        when(events.findById(YOUTH_EVENT)).thenReturn(Optional.of(youth));
        when(events.findById(DRILL_EVENT)).thenReturn(Optional.of(drill));
        var visibility = mock(EventVisibility.class);
        when(visibility.canSee(any(), any())).thenReturn(true);
        needs = mock(EquipmentNeedService.class);
        var youthNeed = need(YOUTH_NEED, YOUTH_EVENT);
        var drillNeed = need(DRILL_NEED, DRILL_EVENT);
        when(needs.findById(YOUTH_NEED)).thenReturn(Optional.of(youthNeed));
        when(needs.findById(DRILL_NEED)).thenReturn(Optional.of(drillNeed));
        when(needs.delete(anyInt())).thenReturn(true);
        when(needs.add(anyInt(), anyInt(), any(), any(), anyInt(), anyInt(), anyInt()))
                .thenReturn(youthNeed);
        choices = mock(EquipmentChoiceService.class);
        when(choices.choicesFor(STATION_ID)).thenReturn(new EquipmentChoices(List.of(), List.of(), List.of()));
        harness = RouteHarness.serving(
                new EquipmentNeedRoutes(needs, choices, events, visibility, EventAuthorityStub.managing(YOUTH)));
    }

    private static StationEvent event(int id, @Nullable Integer categoryId) {
        var event = mock(StationEvent.class);
        when(event.id()).thenReturn(id);
        when(event.stationId()).thenReturn(STATION_ID);
        when(event.categoryId()).thenReturn(categoryId);
        return event;
    }

    private static EquipmentNeed need(int id, int eventId) {
        return new EquipmentNeed(id, eventId, null, null, null, 1, 2, 60, 60, 0);
    }

    private Response asManager(String method, String path, @Nullable String json) {
        return harness.call(STATION_ID, method, PREFIX + path, json, StationPermission.USER);
    }

    @Test
    void theManagerWritesLinesOntoTheirAppointmentsOnly() {
        assertEquals(
                201,
                asManager("POST", "/events/" + YOUTH_EVENT + "/equipment", LINE).code());
        assertEquals(
                EventRefusal.EVENT_NOT_YOURS_TO_MANAGE,
                refusalOf(asManager("POST", "/events/" + DRILL_EVENT + "/equipment", LINE)));
        verify(needs).add(eq(YOUTH_EVENT), eq(STATION_ID), any(), any(), eq(2), anyInt(), anyInt());
        verify(needs, never()).add(eq(DRILL_EVENT), anyInt(), any(), any(), anyInt(), anyInt(), anyInt());
    }

    @Test
    void theManagerTakesLinesOffTheirAppointmentsOnly() {
        assertEquals(
                204,
                asManager("DELETE", "/events/" + YOUTH_EVENT + "/equipment/" + YOUTH_NEED, null)
                        .code());
        assertEquals(
                EventRefusal.EVENT_NOT_YOURS_TO_MANAGE,
                refusalOf(asManager("DELETE", "/events/" + DRILL_EVENT + "/equipment/" + DRILL_NEED, null)));
        verify(needs).delete(YOUTH_NEED);
        verify(needs, never()).delete(DRILL_NEED);
    }

    @Test
    void theManagerReadsWhatALineCanAskForOnTheirAppointmentsOnly() {
        assertEquals(
                200,
                asManager("GET", "/events/" + YOUTH_EVENT + "/equipment/choices", null)
                        .code());
        assertEquals(
                EventRefusal.EVENT_NOT_YOURS_TO_MANAGE,
                refusalOf(asManager("GET", "/events/" + DRILL_EVENT + "/equipment/choices", null)));
        verify(choices).choicesFor(STATION_ID);
    }
}
