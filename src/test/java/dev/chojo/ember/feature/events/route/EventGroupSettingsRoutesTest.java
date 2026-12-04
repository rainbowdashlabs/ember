/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.events.route;

import dev.chojo.ember.api.RouteHarness;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.EventRefusal;
import dev.chojo.ember.feature.events.entity.EventFieldDefault;
import dev.chojo.ember.feature.events.entity.EventGroupPartSettings;
import dev.chojo.ember.feature.events.entity.EventGroupSettings;
import dev.chojo.ember.feature.events.service.EventAuthority;
import dev.chojo.ember.feature.events.service.EventCrudService;
import dev.chojo.ember.feature.events.service.EventGroupRegistrationService;
import dev.chojo.ember.feature.events.service.EventGroupService;
import dev.chojo.ember.feature.events.service.EventGroupSettingsService;
import dev.chojo.ember.repository.EventGroupFixtures;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import static dev.chojo.ember.api.RouteHarness.PREFIX;
import static dev.chojo.ember.api.RouteHarness.json;
import static dev.chojo.ember.api.RouteHarness.refusalOf;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class EventGroupSettingsRoutesTest {
    private static final int STATION_ID = 3;
    private static final int EVENT_GROUP_ID = 70;
    private static final String SETTINGS = PREFIX + "/events/groups/" + EVENT_GROUP_ID + "/settings";
    private static final int GROUP_CATEGORY = 6;
    private static final int OTHER_CATEGORY = 7;
    private static final int PART_CATEGORY = 8;

    private EventGroupSettingsService settings;
    private RouteHarness harness;
    private EventGroupRegistrationService signUps;
    private EventGroupService eventGroups;
    private EventCrudService events;

    @BeforeEach
    void serve() {
        settings = mock(EventGroupSettingsService.class);
        var stored = new EventGroupSettings(
                5, 6, List.of(2), List.of(new EventFieldDefault(EVENT_GROUP_ID, 9, "VALUE", "x")));
        when(settings.find(STATION_ID, EVENT_GROUP_ID)).thenReturn(stored);
        when(settings.save(anyInt(), anyInt(), any())).thenReturn(stored);
        when(settings.ofPart(STATION_ID, 11))
                .thenReturn(Optional.of(new EventGroupPartSettings(EVENT_GROUP_ID, null, 8, stored, null, null)));
        when(settings.ofPart(STATION_ID, 12)).thenReturn(Optional.empty());
        signUps = mock(EventGroupRegistrationService.class);
        eventGroups = mock(EventGroupService.class);
        when(eventGroups.requireEventGroup(STATION_ID, EVENT_GROUP_ID))
                .thenReturn(EventGroupFixtures.eventGroup(EVENT_GROUP_ID, STATION_ID, "Jugendflamme 1"));
        events = mock(EventCrudService.class);
        when(events.findById(11)).thenReturn(Optional.of(EventAuthorityStub.event(11, STATION_ID, PART_CATEGORY)));
        serve(EventAuthorityStub.filedUnder(GROUP_CATEGORY, Set.of()));
    }

    private void serve(EventAuthority authority) {
        harness = RouteHarness.serving(new EventGroupSettingsRoutes(settings, signUps, eventGroups, events, authority));
    }

    private static String settingsWith(@Nullable Integer categoryId) {
        return "{\"templateId\": 5, \"categoryId\": " + categoryId + ", \"reminderDays\": [2], \"fieldDefaults\": []}";
    }

    @Test
    void theManagersOfTheGroupsCategoryKeepOrMoveItOnlyBetweenTheirCategories() {
        serve(EventAuthorityStub.filedUnder(GROUP_CATEGORY, Set.of(GROUP_CATEGORY, OTHER_CATEGORY)));

        assertEquals(
                200,
                harness.call(STATION_ID, "GET", SETTINGS, null, StationPermission.USER)
                        .code());
        assertEquals(
                200,
                harness.call(STATION_ID, "PUT", SETTINGS, settingsWith(GROUP_CATEGORY), StationPermission.USER)
                        .code());
        assertEquals(
                200,
                harness.call(STATION_ID, "PUT", SETTINGS, settingsWith(OTHER_CATEGORY), StationPermission.USER)
                        .code());
        assertEquals(
                EventRefusal.EVENT_CATEGORY_NOT_YOURS,
                refusalOf(harness.call(
                        STATION_ID, "PUT", SETTINGS, settingsWith(PART_CATEGORY), StationPermission.USER)));
        assertEquals(
                EventRefusal.EVENT_CATEGORY_NOT_YOURS,
                refusalOf(harness.call(STATION_ID, "PUT", SETTINGS, settingsWith(null), StationPermission.USER)));
        verify(settings, times(2)).save(anyInt(), anyInt(), any());
    }

    @Test
    void theManagersOfAnotherCategoryLeaveTheGroupAlone() {
        serve(EventAuthorityStub.filedUnder(GROUP_CATEGORY, Set.of(OTHER_CATEGORY)));

        assertEquals(
                EventRefusal.EVENT_GROUP_NOT_YOURS_TO_MANAGE,
                refusalOf(harness.call(STATION_ID, "GET", SETTINGS, null, StationPermission.USER)));
        assertEquals(
                EventRefusal.EVENT_GROUP_NOT_YOURS_TO_MANAGE,
                refusalOf(harness.call(
                        STATION_ID, "PUT", SETTINGS, settingsWith(OTHER_CATEGORY), StationPermission.USER)));
        verify(settings, never()).save(anyInt(), anyInt(), any());
    }

    @Test
    void aPartFiledUnderAnotherCategoryStaysWithThatCategorysManagers() {
        String path = PREFIX + "/events/11/group-settings/limit";
        serve(EventAuthorityStub.filedUnder(GROUP_CATEGORY, Set.of(GROUP_CATEGORY)));
        assertEquals(
                EventRefusal.EVENT_NOT_YOURS_TO_MANAGE,
                refusalOf(harness.call(STATION_ID, "PUT", path, "{\"limit\": 4}", StationPermission.USER)));
        assertEquals(
                EventRefusal.EVENT_NOT_YOURS_TO_MANAGE,
                refusalOf(harness.call(
                        STATION_ID, "GET", PREFIX + "/events/11/group-settings", null, StationPermission.USER)));
        verify(settings, never()).setPartLimit(anyInt(), anyInt(), any());

        var stored = new EventGroupSettings(5, 6, List.of(2), List.of());
        when(settings.setPartLimit(STATION_ID, 11, 4))
                .thenReturn(new EventGroupPartSettings(EVENT_GROUP_ID, null, 8, stored, 4, 10));
        serve(EventAuthorityStub.filedUnder(GROUP_CATEGORY, Set.of(PART_CATEGORY)));
        assertEquals(
                200,
                harness.call(STATION_ID, "PUT", path, "{\"limit\": 4}", StationPermission.USER)
                        .code());
    }

    @Test
    void onlyWhoeverEditsAppointmentsSetsWhatAGroupHandsDown() {
        String wanted = "{\"templateId\": 5, \"categoryId\": null, \"reminderDays\": [2],"
                + " \"fieldDefaults\": [{\"fieldId\": 9, \"source\": \"VALUE\", \"value\": \"x\"}]}";
        assertEquals(
                403,
                harness.call(STATION_ID, "PUT", SETTINGS, wanted, StationPermission.USER)
                        .code());
        assertEquals(
                403,
                harness.call(STATION_ID, "GET", SETTINGS, null, StationPermission.USER)
                        .code());
        verify(settings, never()).save(anyInt(), anyInt(), any());

        assertEquals(
                200,
                harness.call(STATION_ID, "PUT", SETTINGS, wanted, StationPermission.EVENT_EDIT)
                        .code());
        verify(settings)
                .save(
                        STATION_ID,
                        EVENT_GROUP_ID,
                        new EventGroupSettings(
                                5, null, List.of(2), List.of(new EventFieldDefault(EVENT_GROUP_ID, 9, "VALUE", "x"))));

        var read = json(harness.call(STATION_ID, "GET", SETTINGS, null, StationPermission.EVENT_EDIT));
        assertEquals(5, read.get("templateId").asInt());
        assertEquals(2, read.get("reminderDays").get(0).asInt());
    }

    @Test
    void aPartSaysWhatItSetsItself() {
        var part = json(harness.call(
                STATION_ID, "GET", PREFIX + "/events/11/group-settings", null, StationPermission.EVENT_EDIT));
        assertEquals(8, part.get("ownCategoryId").asInt());
        assertEquals(5, part.get("eventGroup").get("templateId").asInt());

        assertEquals(
                204,
                harness.call(
                                STATION_ID,
                                "GET",
                                PREFIX + "/events/12/group-settings",
                                null,
                                StationPermission.EVENT_EDIT)
                        .code());
    }

    @Test
    void onlyWhoeverEditsAppointmentsGivesAPartPlacesOfItsOwn() {
        var stored = new EventGroupSettings(5, 6, List.of(2), List.of());
        when(settings.setPartLimit(STATION_ID, 11, 4))
                .thenReturn(new EventGroupPartSettings(EVENT_GROUP_ID, null, 8, stored, 4, 10));
        String path = PREFIX + "/events/11/group-settings/limit";

        assertEquals(
                403,
                harness.call(STATION_ID, "PUT", path, "{\"limit\": 4}", StationPermission.USER)
                        .code());
        verify(settings, never()).setPartLimit(anyInt(), anyInt(), any());

        var part = json(harness.call(STATION_ID, "PUT", path, "{\"limit\": 4}", StationPermission.EVENT_EDIT));
        assertEquals(4, part.get("ownRegistrationLimit").asInt());
        assertEquals(10, part.get("partRegistrationLimit").asInt());
        verify(signUps).moveUp(STATION_ID, EVENT_GROUP_ID);
    }
}
