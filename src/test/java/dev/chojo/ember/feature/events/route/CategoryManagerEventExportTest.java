/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.events.route;

import dev.chojo.ember.api.RouteHarness;
import dev.chojo.ember.api.TestSessions;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.EventRefusal;
import dev.chojo.ember.feature.events.service.BatchEventService;
import dev.chojo.ember.feature.events.service.EventAuthority;
import dev.chojo.ember.feature.events.service.EventChangeNotifier;
import dev.chojo.ember.feature.events.service.EventChangePreviewService;
import dev.chojo.ember.feature.events.service.EventCopyService;
import dev.chojo.ember.feature.events.service.EventCrudService;
import dev.chojo.ember.feature.events.service.EventEditScopeService;
import dev.chojo.ember.feature.events.service.EventExportService;
import dev.chojo.ember.feature.events.service.EventExportService.ExportSelection;
import dev.chojo.ember.feature.events.service.EventFieldRegistrationService;
import dev.chojo.ember.feature.events.service.EventOccurrenceService;
import dev.chojo.ember.feature.events.service.EventReminderService;
import dev.chojo.ember.feature.events.service.EventRestrictionService;
import dev.chojo.ember.feature.events.service.EventTemplateService;
import dev.chojo.ember.feature.events.service.OccurrenceCalendar;
import dev.chojo.ember.feature.members.service.GuardianPolicy;
import dev.chojo.ember.util.ExportedDocument;
import io.javalin.testtools.Response;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;
import java.util.Optional;

import static dev.chojo.ember.api.RouteHarness.PREFIX;
import static dev.chojo.ember.api.RouteHarness.body;
import static dev.chojo.ember.api.RouteHarness.refusalOf;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The event list as a file for a member who manages one event category: it holds the appointments of the
 * categories they manage among those asked for, all of them where none is asked for, and nothing at all
 * where only other categories are asked for. Whoever edits every appointment draws what they ask for.
 */
class CategoryManagerEventExportTest {
    private static final int STATION_ID = 3;
    private static final int YOUTH = 1;
    private static final int DRILLS = 2;
    private static final String EXPORT = PREFIX + "/events/export";
    private static final String REQUEST = """
            {"categoryIds": %s, "columns": [], "from": "2027-01-01", "to": "2027-12-31"}""";

    private EventExportService exports;

    @BeforeEach
    void mockExports() {
        exports = mock(EventExportService.class);
        when(exports.exportPdf(anyInt(), any(), anyList(), any(), any(), anyString()))
                .thenReturn(Optional.of(new ExportedDocument(new byte[] {1, 2}, "termine.pdf")));
    }

    private RouteHarness serving(EventAuthority authority) {
        var crudService = mock(EventCrudService.class);
        var restrictions = mock(EventRestrictionService.class);
        var visibility = new EventVisibility(crudService, restrictions, mock(GuardianPolicy.class));
        return RouteHarness.serving(new EventRoutes(
                crudService,
                mock(EventOccurrenceService.class),
                restrictions,
                mock(EventReminderService.class),
                mock(BatchEventService.class),
                mock(GuardianPolicy.class),
                exports,
                mock(EventTemplateService.class),
                mock(EventFieldRegistrationService.class),
                mock(OccurrenceCalendar.class),
                visibility,
                mock(EventEditScopeService.class),
                mock(EventChangeNotifier.class),
                mock(EventChangePreviewService.class),
                mock(EventCopyService.class),
                authority));
    }

    private Response export(EventAuthority authority, String categoryIds, StationPermission... permissions) {
        var harness = serving(authority);
        return harness.request(client -> client.post(
                EXPORT,
                body(REQUEST.formatted(categoryIds)),
                harness.as(TestSessions.member(STATION_ID, permissions))));
    }

    private ExportSelection exported() {
        var selection = ArgumentCaptor.forClass(ExportSelection.class);
        verify(exports).exportPdf(eq(STATION_ID), selection.capture(), anyList(), any(), any(), anyString());
        return selection.getValue();
    }

    private List<Integer> exportedCategories() {
        return exported().categoryIds();
    }

    @Test
    void theChosenAudienceIsHandedOn() {
        var harness = serving(EventAuthorityStub.none());
        var answer = harness.request(client -> client.post(
                EXPORT, body("""
                        {"categoryIds": [], "columns": [], "from": "2027-01-01", "to": "2027-12-31",
                         "audience": {"userTypes": [], "groupIds": [7], "tagIds": [], "memberIds": [], "mode": "OR"},
                         "openToAll": false}"""), harness.as(TestSessions.member(STATION_ID, StationPermission.EVENT_EDIT))));

        assertEquals(200, answer.code());
        assertEquals(List.of(7), exported().audience().groupIds());
        assertFalse(exported().openToAll());
    }

    @Test
    void withoutAnAudienceEveryAppointmentIsDrawn() {
        export(EventAuthorityStub.none(), "[]", StationPermission.EVENT_EDIT);

        assertTrue(exported().audience().namesNobody());
        assertTrue(exported().openToAll());
    }

    @Test
    void theManagerGetsOnlyTheirCategoryAmongThoseAskedFor() {
        var answer = export(EventAuthorityStub.managing(YOUTH), "[1, 2]", StationPermission.USER);

        assertEquals(200, answer.code());
        assertEquals(List.of(YOUTH), exportedCategories());
    }

    @Test
    void theManagerAskingForNoCategoryGetsTheirOwn() {
        var answer = export(EventAuthorityStub.managing(YOUTH), "[]", StationPermission.USER);

        assertEquals(200, answer.code());
        assertEquals(List.of(YOUTH), exportedCategories());
    }

    @Test
    void theManagerAskingOnlyForOtherCategoriesGetsNothing() {
        var withoutCategory = export(EventAuthorityStub.managing(YOUTH), "[-1]", StationPermission.USER);
        var drills = export(EventAuthorityStub.managing(YOUTH), "[" + DRILLS + "]", StationPermission.USER);

        assertEquals(403, withoutCategory.code());
        assertEquals(EventRefusal.EVENT_NOT_YOURS_TO_MANAGE, refusalOf(withoutCategory));
        assertEquals(EventRefusal.EVENT_NOT_YOURS_TO_MANAGE, refusalOf(drills));
        verify(exports, never()).exportPdf(anyInt(), any(), anyList(), any(), any(), anyString());
    }

    @Test
    void aMemberWithoutACategoryExportsNothing() {
        var answer = export(EventAuthorityStub.none(), "[]", StationPermission.USER);

        assertEquals(EventRefusal.EVENT_NOT_YOURS_TO_MANAGE, refusalOf(answer));
        verify(exports, never()).exportPdf(anyInt(), any(), anyList(), any(), any(), anyString());
    }

    @Test
    void whoeverEditsEveryAppointmentExportsWhatTheyAskFor() {
        var answer = export(EventAuthorityStub.none(), "[2, -1]", StationPermission.EVENT_EDIT);

        assertEquals(200, answer.code());
        assertEquals(List.of(DRILLS, -1), exportedCategories());
    }
}
