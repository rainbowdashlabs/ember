/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.page.route;

import dev.chojo.ember.api.RouteHarness;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.GeneralRefusal;
import dev.chojo.ember.api.refusal.PageRefusal;
import dev.chojo.ember.feature.page.entity.PublicSection;
import dev.chojo.ember.feature.page.service.PublicSectionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static dev.chojo.ember.api.RouteHarness.PREFIX;
import static dev.chojo.ember.api.RouteHarness.json;
import static dev.chojo.ember.api.RouteHarness.refusalOf;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The built-in pages of the public site in the page list, over HTTP: who may read them, move and rename them, and
 * who may show or hide each one.
 */
class PublicSectionRoutesTest {
    private static final int STATION = 3;

    private PublicSectionService sections;
    private RouteHarness harness;

    @BeforeEach
    void setup() {
        sections = mock(PublicSectionService.class);
        when(sections.sections(anyInt()))
                .thenReturn(List.of(
                        new PublicSectionService.SectionEntry(PublicSection.CALENDAR, "Termine", 2, true, true),
                        new PublicSectionService.SectionEntry(PublicSection.RENTAL, null, 5, false, true),
                        new PublicSectionService.SectionEntry(PublicSection.SEAL, null, 6, true, false)));
        harness = RouteHarness.serving(new PublicSectionRoutes(sections));
    }

    @Test
    void thePageListReadsTheBuiltInPagesWithWhatTheReaderMaySwitch() {
        var answer = harness.call(
                STATION,
                "GET",
                PREFIX + "/pages/site/sections",
                null,
                StationPermission.PAGE_EDIT,
                StationPermission.STATION_GENERAL);

        assertEquals(200, answer.code());
        var list = json(answer);
        assertEquals("CALENDAR", list.get(0).path("section").asString());
        assertEquals("Termine", list.get(0).path("title").asString());
        assertTrue(list.get(0).path("canSwitch").asBoolean());
        assertFalse(list.get(1).path("canSwitch").asBoolean(), "the rental needs the lending manager");
        assertFalse(list.get(2).path("canSwitch").asBoolean(), "the seal cannot be hidden");
    }

    @Test
    void showingAPageNeedsThePermissionOfItsSwitch() {
        var refused = harness.call(
                STATION,
                "PUT",
                PREFIX + "/pages/site/sections/calendar/shown",
                "{\"shown\": false}",
                StationPermission.PAGE_EDIT);
        assertEquals(GeneralRefusal.ROUTE_PERMISSION_MISSING, refusalOf(refused));
        verify(sections, never()).setShown(anyInt(), any(), anyBoolean());

        var calendar = harness.call(
                STATION,
                "PUT",
                PREFIX + "/pages/site/sections/calendar/shown",
                "{\"shown\": false}",
                StationPermission.PAGE_EDIT,
                StationPermission.STATION_GENERAL);
        assertEquals(204, calendar.code());
        verify(sections).setShown(STATION, PublicSection.CALENDAR, false);

        var rental = harness.call(
                STATION,
                "PUT",
                PREFIX + "/pages/site/sections/RENTAL/shown",
                "{\"shown\": true}",
                StationPermission.PAGE_EDIT,
                StationPermission.INVENTORY_LENDING_MANAGER);
        assertEquals(204, rental.code());
        verify(sections).setShown(STATION, PublicSection.RENTAL, true);

        var rentalWithoutLending = harness.call(
                STATION,
                "PUT",
                PREFIX + "/pages/site/sections/rental/shown",
                "{\"shown\": false}",
                StationPermission.PAGE_EDIT,
                StationPermission.STATION_GENERAL);
        assertEquals(GeneralRefusal.ROUTE_PERMISSION_MISSING, refusalOf(rentalWithoutLending));

        var withoutPageEdit = harness.call(
                STATION,
                "PUT",
                PREFIX + "/pages/site/sections/calendar/shown",
                "{\"shown\": true}",
                StationPermission.STATION_GENERAL);
        assertEquals(403, withoutPageEdit.code());

        var missing = harness.call(
                STATION,
                "PUT",
                PREFIX + "/pages/site/sections/calendar/shown",
                "{}",
                StationPermission.PAGE_EDIT,
                StationPermission.STATION_GENERAL);
        assertEquals(PageRefusal.PUBLIC_SECTION_SHOWN_MISSING, refusalOf(missing));
    }

    @Test
    void movingAndRenamingIsForPageManagers() {
        var refused = harness.call(
                STATION,
                "PUT",
                PREFIX + "/pages/site/order",
                "{\"entries\": [{\"section\": \"BLOG\"}]}",
                StationPermission.PAGE_EDIT);
        assertEquals(403, refused.code());

        var order = harness.call(
                STATION,
                "PUT",
                PREFIX + "/pages/site/order",
                "{\"entries\": [{\"section\": \"BLOG\"}, {\"pageId\": 7}]}",
                StationPermission.PAGE_MANAGER);
        assertEquals(204, order.code());
        verify(sections)
                .reorder(
                        STATION,
                        List.of(
                                new PublicSectionService.OrderEntry(null, PublicSection.BLOG),
                                new PublicSectionService.OrderEntry(7, null)));

        var rename = harness.call(
                STATION,
                "PUT",
                PREFIX + "/pages/site/sections/blog/title",
                "{\"title\": \"Neues\"}",
                StationPermission.PAGE_MANAGER);
        assertEquals(204, rename.code());
        verify(sections).rename(STATION, PublicSection.BLOG, "Neues");

        var renameRefused = harness.call(
                STATION,
                "PUT",
                PREFIX + "/pages/site/sections/blog/title",
                "{\"title\": \"Neues\"}",
                StationPermission.PAGE_EDIT);
        assertEquals(403, renameRefused.code());
    }

    @Test
    void anOrderWithoutEntriesAndAnUnknownPageAreRefused() {
        var real = new PublicSectionService(null, null, null, null, null, null);
        harness = RouteHarness.serving(new PublicSectionRoutes(real));
        var empty = harness.call(STATION, "PUT", PREFIX + "/pages/site/order", "{}", StationPermission.PAGE_MANAGER);
        assertEquals(PageRefusal.PAGE_ORDER_NOT_READ, refusalOf(empty));
        var nullEntry = harness.call(
                STATION, "PUT", PREFIX + "/pages/site/order", "{\"entries\": [null]}", StationPermission.PAGE_MANAGER);
        assertEquals(PageRefusal.PAGE_ORDER_NOT_READ, refusalOf(nullEntry));

        var unknown = harness.call(
                STATION,
                "PUT",
                PREFIX + "/pages/site/sections/forms/title",
                "{\"title\": \"x\"}",
                StationPermission.PAGE_MANAGER);
        assertEquals(PageRefusal.PUBLIC_SECTION_NOT_AVAILABLE, refusalOf(unknown));
    }
}
