/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.events.route;

import dev.chojo.ember.api.RouteHarness;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.EventRefusal;
import dev.chojo.ember.feature.events.entity.EventCategory;
import dev.chojo.ember.feature.events.service.EventBreakService;
import dev.chojo.ember.feature.events.service.EventCategoryService;
import dev.chojo.ember.feature.events.service.EventCrudService;
import dev.chojo.ember.feature.events.service.EventFieldDefaultService;
import dev.chojo.ember.feature.events.service.EventFieldService;
import dev.chojo.ember.feature.events.service.OccurrenceCalendar;
import dev.chojo.ember.feature.restriction.RestrictionAudience;
import dev.chojo.ember.feature.restriction.RestrictionMode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static dev.chojo.ember.api.RouteHarness.PREFIX;
import static dev.chojo.ember.api.RouteHarness.json;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Who manages an event category is read and set by whoever keeps the categories, for the categories of
 * their own station, and is never handed out with the category list every member reads.
 */
class CategoryManagerRoutesTest {
    private static final int STATION_ID = 3;
    private static final EventCategory YOUTH = new EventCategory(7, STATION_ID, "Jugend", 0, null, false, null);
    private static final EventCategory DRILLS = new EventCategory(8, STATION_ID, "Übungen", 1, null, false, null);
    private static final EventCategory ELSEWHERE = new EventCategory(9, 4, "Drüben", 0, null, false, null);
    private static final RestrictionAudience LEADERS =
            new RestrictionAudience(List.of(), List.of(12), List.of(), List.of(21), RestrictionMode.OR);
    private static final String LEADERS_JSON = """
            {"userTypes": [], "groupIds": [12], "tagIds": [], "memberIds": [21], "mode": "OR"}""";

    private EventCategoryService categories;
    private RouteHarness harness;

    @BeforeEach
    void setup() {
        categories = mock(EventCategoryService.class);
        when(categories.findByStation(STATION_ID)).thenReturn(List.of(YOUTH, DRILLS));
        when(categories.findById(7)).thenReturn(Optional.of(YOUTH));
        when(categories.findById(9)).thenReturn(Optional.of(ELSEWHERE));
        when(categories.managersAt(STATION_ID)).thenReturn(Map.of(7, LEADERS));
        when(categories.managersOf(7)).thenReturn(LEADERS);
        harness = RouteHarness.serving(new EventStructureRoutes(
                mock(EventCrudService.class),
                categories,
                mock(EventBreakService.class),
                mock(EventFieldDefaultService.class),
                mock(EventFieldService.class),
                mock(OccurrenceCalendar.class),
                mock(EventVisibility.class),
                EventAuthorityStub.none()));
    }

    @Test
    void theKeeperOfTheCategoriesReadsWhoManagesEach() {
        var listed = json(harness.call(
                STATION_ID,
                "GET",
                PREFIX + "/events/categories/managers",
                null,
                StationPermission.EVENT_MANAGE_CATEGORY));

        assertEquals(2, listed.size());
        assertEquals(7, listed.get(0).get("categoryId").asInt());
        assertEquals(12, listed.get(0).get("managers").get("groupIds").get(0).asInt());
        assertEquals(21, listed.get(0).get("managers").get("memberIds").get(0).asInt());
        assertEquals(8, listed.get(1).get("categoryId").asInt());
        assertEquals(0, listed.get(1).get("managers").get("memberIds").size());
    }

    @Test
    void theKeeperOfTheCategoriesSetsWhoManagesOne() {
        var set = json(harness.call(
                STATION_ID,
                "PUT",
                PREFIX + "/events/categories/7/managers",
                LEADERS_JSON,
                StationPermission.EVENT_MANAGE_CATEGORY));

        assertEquals(7, set.get("categoryId").asInt());
        verify(categories).setManagers(YOUTH, LEADERS);
    }

    @Test
    void theManagersOfAnotherStationsCategoryAreNotSet() {
        var answer = harness.call(
                STATION_ID,
                "PUT",
                PREFIX + "/events/categories/9/managers",
                LEADERS_JSON,
                StationPermission.EVENT_MANAGE_CATEGORY);

        assertEquals(404, answer.code());
        verify(categories, never()).setManagers(any(), any());
    }

    @Test
    void managersOfAnotherStationAreRefused() {
        doThrow(EventRefusal.EVENT_CATEGORY_MANAGERS_ELSEWHERE.raise())
                .when(categories)
                .setManagers(eq(YOUTH), any());

        assertEquals(
                EventRefusal.EVENT_CATEGORY_MANAGERS_ELSEWHERE,
                RouteHarness.refusalOf(harness.call(
                        STATION_ID,
                        "PUT",
                        PREFIX + "/events/categories/7/managers",
                        LEADERS_JSON,
                        StationPermission.EVENT_MANAGE_CATEGORY)));
    }

    @Test
    void aMemberNeitherReadsNorSetsTheManagers() {
        assertEquals(
                403,
                harness.call(STATION_ID, "GET", PREFIX + "/events/categories/managers", null, StationPermission.USER)
                        .code());
        assertEquals(
                403,
                harness.call(
                                STATION_ID,
                                "PUT",
                                PREFIX + "/events/categories/7/managers",
                                LEADERS_JSON,
                                StationPermission.USER,
                                StationPermission.EVENT_EDIT)
                        .code());
        verify(categories, never()).setManagers(any(), any());
    }

    @Test
    void theCategoryListEveryMemberReadsCarriesNoManagers() {
        var listed = json(harness.call(STATION_ID, "GET", PREFIX + "/events/categories", null, StationPermission.USER));

        assertEquals(2, listed.size());
        assertTrue(listed.get(0).path("managers").isMissingNode());
    }
}
