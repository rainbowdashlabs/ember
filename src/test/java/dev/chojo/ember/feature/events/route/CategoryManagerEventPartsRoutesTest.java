/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.events.route;

import dev.chojo.ember.api.RouteHarness;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.CommentRefusal;
import dev.chojo.ember.api.refusal.EventRefusal;
import dev.chojo.ember.feature.comment.route.NoteRoutes;
import dev.chojo.ember.feature.comment.service.NoteService;
import dev.chojo.ember.feature.events.entity.AppointmentField;
import dev.chojo.ember.feature.events.entity.AppointmentOwner;
import dev.chojo.ember.feature.events.entity.ChangePreview;
import dev.chojo.ember.feature.events.entity.EventAttachment;
import dev.chojo.ember.feature.events.entity.EventQuestionSettings;
import dev.chojo.ember.feature.events.entity.StationEvent;
import dev.chojo.ember.feature.events.service.BatchEventService;
import dev.chojo.ember.feature.events.service.EventAttachmentService;
import dev.chojo.ember.feature.events.service.EventAuthority;
import dev.chojo.ember.feature.events.service.EventBreakService;
import dev.chojo.ember.feature.events.service.EventCancellationService;
import dev.chojo.ember.feature.events.service.EventCategoryService;
import dev.chojo.ember.feature.events.service.EventChangeNotifier;
import dev.chojo.ember.feature.events.service.EventChangePreviewService;
import dev.chojo.ember.feature.events.service.EventCopyService;
import dev.chojo.ember.feature.events.service.EventCrudService;
import dev.chojo.ember.feature.events.service.EventEditScopeService;
import dev.chojo.ember.feature.events.service.EventExportService;
import dev.chojo.ember.feature.events.service.EventFieldDefaultService;
import dev.chojo.ember.feature.events.service.EventFieldRegistrationService;
import dev.chojo.ember.feature.events.service.EventFieldService;
import dev.chojo.ember.feature.events.service.EventGroupService;
import dev.chojo.ember.feature.events.service.EventOccurrenceService;
import dev.chojo.ember.feature.events.service.EventPlaceService;
import dev.chojo.ember.feature.events.service.EventReminderService;
import dev.chojo.ember.feature.events.service.EventRestrictionService;
import dev.chojo.ember.feature.events.service.EventTemplateService;
import dev.chojo.ember.feature.events.service.OccurrenceCalendar;
import dev.chojo.ember.feature.maps.service.GeocodingRateLimiter;
import dev.chojo.ember.feature.media.service.MediaLibraryService;
import dev.chojo.ember.feature.members.service.GuardianPolicy;
import dev.chojo.ember.feature.question.FieldType;
import dev.chojo.ember.feature.restriction.RestrictionMode;
import dev.chojo.ember.feature.restriction.RestrictionSet;
import dev.chojo.ember.repository.EventGroupFixtures;
import io.javalin.testtools.Response;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static dev.chojo.ember.api.RouteHarness.PREFIX;
import static dev.chojo.ember.api.RouteHarness.refusalOf;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * A member who manages one event category runs the parts of an appointment of that category (its batches,
 * audiences, reminders, change notices, restored dates, fields, files and notes) and not those of an
 * appointment of another category. The lookups that only matter to whoever plans appointments (date
 * generation, field names, stored places) stay closed to a member without a category.
 */
class CategoryManagerEventPartsRoutesTest {
    private static final int STATION_ID = 3;
    private static final int YOUTH = 1;
    private static final int DRILLS = 2;
    private static final int YOUTH_EVENT = 40;
    private static final int DRILL_EVENT = 41;
    private static final int EVENT_GROUP_ID = 70;
    private static final String EVENT_BODY = """
            {"name": "Jugendabend", "eventType": "ONE_TIME",
             "startTime": "2027-03-01T17:00:00Z", "endTime": "2027-03-01T19:00:00Z", "categoryId": 1}""";
    private static final String BATCH_BODY = """
            {"name": "Jugendabend", "categoryId": %s,
             "rows": [{"startTime": "2027-03-01T17:00:00Z", "endTime": "2027-03-01T19:00:00Z"}]}""";
    private static final String DATES_BODY = """
            {"intervalType": "RECURRING", "dayOfWeek": 1, "startDate": "2027-03-01", "endDate": "2027-03-31"}""";

    private EventCrudService crudService;
    private BatchEventService batches;
    private EventRestrictionService restrictions;
    private EventReminderService reminders;
    private EventChangeNotifier changeNotifier;
    private EventChangePreviewService previews;
    private EventCancellationService cancellations;
    private EventFieldService fields;
    private EventFieldDefaultService fieldDefaults;
    private EventAttachmentService attachments;
    private EventPlaceService places;
    private EventGroupService eventGroups;
    private NoteService notes;

    @BeforeEach
    void mockServices() {
        crudService = mock(EventCrudService.class);
        var youth = event(YOUTH_EVENT, YOUTH);
        var drill = event(DRILL_EVENT, DRILLS);
        when(crudService.findById(YOUTH_EVENT)).thenReturn(Optional.of(youth));
        when(crudService.findById(DRILL_EVENT)).thenReturn(Optional.of(drill));
        batches = mock(BatchEventService.class);
        when(batches.createBatch(anyInt(), any())).thenReturn(List.of());
        when(batches.generateDates(anyInt(), any(), anyBoolean(), any())).thenReturn(List.of());
        restrictions = mock(EventRestrictionService.class);
        var nobody = new RestrictionSet(List.of(), RestrictionMode.AND);
        when(restrictions.findRestrictions(anyInt())).thenReturn(nobody);
        when(restrictions.findViewRestrictions(anyInt())).thenReturn(nobody);
        reminders = mock(EventReminderService.class);
        when(reminders.findDays(anyInt())).thenReturn(List.of(1));
        changeNotifier = mock(EventChangeNotifier.class);
        previews = mock(EventChangePreviewService.class);
        when(previews.preview(any(), any(), any())).thenReturn(new ChangePreview(0, false, null, 0, 0));
        cancellations = mock(EventCancellationService.class);
        fields = mock(EventFieldService.class);
        when(fields.findDistinctFieldNames(STATION_ID)).thenReturn(List.of("Ausbilder"));
        var field = new AppointmentField(
                7, 0, "Ausbilder", FieldType.TEXT, EventQuestionSettings.empty(), "", 0, false, null, false);
        when(fields.setValueOn(anyInt(), anyInt(), any(), any())).thenReturn(field);
        when(fields.asSeenBy(any(), anyInt(), anyBoolean())).thenReturn(field);
        fieldDefaults = mock(EventFieldDefaultService.class);
        attachments = mock(EventAttachmentService.class);
        var file = new EventAttachment(
                9,
                YOUTH_EVENT,
                5,
                null,
                false,
                0,
                Instant.EPOCH,
                "plan.pdf",
                "application/pdf",
                10,
                "0".repeat(64),
                true);
        when(attachments.attach(any(), anyInt(), anyInt(), anyInt(), any(), anyBoolean()))
                .thenReturn(file);
        when(attachments.find(AppointmentOwner.EVENT, 9)).thenReturn(Optional.of(file));
        when(attachments.detach(AppointmentOwner.EVENT, 9)).thenReturn(true);
        when(attachments.update(eq(AppointmentOwner.EVENT), eq(9), any(), anyBoolean()))
                .thenReturn(true);
        places = mock(EventPlaceService.class);
        when(places.find(eq(STATION_ID), any())).thenReturn(Optional.empty());
        eventGroups = mock(EventGroupService.class);
        when(eventGroups.findById(EVENT_GROUP_ID))
                .thenReturn(Optional.of(EventGroupFixtures.eventGroup(EVENT_GROUP_ID, STATION_ID, "Jugendflamme")));
        notes = mock(NoteService.class);
        when(notes.findNote(any(), anyInt(), anyInt())).thenReturn(Optional.empty());
    }

    private static StationEvent event(int id, @Nullable Integer categoryId) {
        var event = mock(StationEvent.class);
        when(event.id()).thenReturn(id);
        when(event.stationId()).thenReturn(STATION_ID);
        when(event.categoryId()).thenReturn(categoryId);
        return event;
    }

    private RouteHarness serving(EventAuthority authority) {
        var visibility = new EventVisibility(crudService, restrictions, mock(GuardianPolicy.class));
        var eventRoutes = new EventRoutes(
                crudService,
                mock(EventOccurrenceService.class),
                restrictions,
                reminders,
                batches,
                mock(GuardianPolicy.class),
                mock(EventExportService.class),
                mock(EventTemplateService.class),
                mock(EventFieldRegistrationService.class),
                mock(OccurrenceCalendar.class),
                visibility,
                mock(EventEditScopeService.class),
                changeNotifier,
                previews,
                mock(EventCopyService.class),
                authority);
        var cancellationRoutes = new EventCancellationRoutes(
                crudService, cancellations, mock(GuardianPolicy.class), visibility, authority);
        var structureRoutes = new EventStructureRoutes(
                crudService,
                mock(EventCategoryService.class),
                mock(EventBreakService.class),
                fieldDefaults,
                fields,
                mock(OccurrenceCalendar.class),
                visibility,
                authority);
        var attachmentRoutes = new EventAttachmentRoutes(
                attachments, crudService, visibility, mock(MediaLibraryService.class), authority);
        var placeRoutes = new EventPlaceRoutes(places, fields, visibility, mock(GeocodingRateLimiter.class), authority);
        var noteRoutes = new NoteRoutes(notes, crudService, eventGroups, authority);
        return RouteHarness.serving(
                structureRoutes, eventRoutes, cancellationRoutes, attachmentRoutes, placeRoutes, noteRoutes);
    }

    private Response asManager(String method, String path, @Nullable String json) {
        return serving(EventAuthorityStub.managing(YOUTH)).call(STATION_ID, method, path, json, StationPermission.USER);
    }

    private Response asMemberWithoutCategory(String method, String path, @Nullable String json) {
        return serving(EventAuthorityStub.none()).call(STATION_ID, method, path, json, StationPermission.USER);
    }

    private static String eventPath(int eventId, String rest) {
        return PREFIX + "/events/" + eventId + rest;
    }

    @Test
    void theManagerCreatesABatchUnderTheirCategoryOnly() {
        assertEquals(
                EventRefusal.EVENT_CATEGORY_NOT_YOURS,
                refusalOf(asManager("POST", PREFIX + "/events/batch", BATCH_BODY.formatted(DRILLS))));
        verify(batches, never()).createBatch(anyInt(), any());

        assertEquals(
                200,
                asManager("POST", PREFIX + "/events/batch", BATCH_BODY.formatted(YOUTH))
                        .code());
        verify(batches).createBatch(eq(STATION_ID), any());
    }

    @Test
    void datesAreWorkedOutForWhoeverPlansAppointments() {
        assertEquals(
                200,
                asManager("POST", PREFIX + "/events/batch/generate-dates", DATES_BODY)
                        .code());
        assertEquals(
                EventRefusal.EVENTS_NOT_YOURS_TO_RUN,
                refusalOf(asMemberWithoutCategory("POST", PREFIX + "/events/batch/generate-dates", DATES_BODY)));
        verify(batches).generateDates(eq(STATION_ID), any(), anyBoolean(), any());
    }

    @Test
    void theManagerSetsTheAudiencesOfTheirAppointmentsOnly() {
        assertEquals(
                200,
                asManager("PUT", eventPath(YOUTH_EVENT, "/restrictions"), "{}").code());
        assertEquals(
                EventRefusal.EVENT_NOT_YOURS_TO_MANAGE,
                refusalOf(asManager("PUT", eventPath(DRILL_EVENT, "/restrictions"), "{}")));
        verify(restrictions).setRestrictions(eq(YOUTH_EVENT), any());
        verify(restrictions, never()).setRestrictions(eq(DRILL_EVENT), any());
    }

    @Test
    void theManagerSetsTheRemindersOfTheirAppointmentsOnly() {
        String days = "{\"daysBefore\": [1]}";
        assertEquals(
                200,
                asManager("PUT", eventPath(YOUTH_EVENT, "/reminders"), days).code());
        assertEquals(
                EventRefusal.EVENT_NOT_YOURS_TO_MANAGE,
                refusalOf(asManager("PUT", eventPath(DRILL_EVENT, "/reminders"), days)));
        verify(reminders).setDays(YOUTH_EVENT, List.of(1));
        verify(reminders, never()).setDays(eq(DRILL_EVENT), anyList());
    }

    @Test
    void theManagerSendsAndPreviewsChangeNoticesOfTheirAppointmentsOnly() {
        String notice = "{\"tell\": true}";
        assertEquals(
                204,
                asManager("POST", eventPath(YOUTH_EVENT, "/change-notice"), notice)
                        .code());
        assertEquals(
                EventRefusal.EVENT_NOT_YOURS_TO_MANAGE,
                refusalOf(asManager("POST", eventPath(DRILL_EVENT, "/change-notice"), notice)));
        verify(changeNotifier).tellContinued(any(), any());

        assertEquals(
                200,
                asManager("POST", eventPath(YOUTH_EVENT, "/change-notice/preview"), EVENT_BODY)
                        .code());
        assertEquals(
                EventRefusal.EVENT_NOT_YOURS_TO_MANAGE,
                refusalOf(asManager("POST", eventPath(DRILL_EVENT, "/change-notice/preview"), EVENT_BODY)));
        verify(previews).preview(any(), any(), any());
    }

    @Test
    void theManagerRestoresDatesOfTheirAppointmentsOnly() {
        assertEquals(
                204,
                asManager("POST", eventPath(YOUTH_EVENT, "/dates/2027-03-01/restore"), "{}")
                        .code());
        assertEquals(
                EventRefusal.EVENT_NOT_YOURS_TO_MANAGE,
                refusalOf(asManager("POST", eventPath(DRILL_EVENT, "/dates/2027-03-01/restore"), "{}")));
        verify(cancellations).restoreDate(any(), eq(LocalDate.of(2027, 3, 1)));
    }

    @Test
    void theManagerShapesTheFieldsOfTheirAppointmentsOnly() {
        String noFields = "{\"fields\": []}";
        assertEquals(
                200,
                asManager("PUT", eventPath(YOUTH_EVENT, "/fields"), noFields).code());
        assertEquals(
                EventRefusal.EVENT_NOT_YOURS_TO_MANAGE,
                refusalOf(asManager("PUT", eventPath(DRILL_EVENT, "/fields"), noFields)));
        verify(fields).replaceFields(eq(YOUTH_EVENT), anyList());
        verify(fields, never()).replaceFields(eq(DRILL_EVENT), anyList());

        assertEquals(
                200,
                asManager("PUT", eventPath(YOUTH_EVENT, "/field-defaults"), "[]")
                        .code());
        assertEquals(
                EventRefusal.EVENT_NOT_YOURS_TO_MANAGE,
                refusalOf(asManager("PUT", eventPath(DRILL_EVENT, "/field-defaults"), "[]")));
        verify(fieldDefaults).set(eq(AppointmentOwner.EVENT), eq(YOUTH_EVENT), anyList());
        verify(fieldDefaults, never()).set(any(), eq(DRILL_EVENT), anyList());
    }

    @Test
    void theManagerFillsAFieldOnADateOfTheirAppointmentsOnly() {
        String value = "{\"date\": \"2027-03-01\", \"value\": \"Herr Krause\"}";
        assertEquals(
                200,
                asManager("PUT", eventPath(YOUTH_EVENT, "/fields/7/value"), value)
                        .code());
        assertEquals(
                EventRefusal.EVENT_NOT_YOURS_TO_MANAGE,
                refusalOf(asManager("PUT", eventPath(DRILL_EVENT, "/fields/7/value"), value)));
        verify(fields).setValueOn(YOUTH_EVENT, 7, LocalDate.of(2027, 3, 1), "Herr Krause");
        verify(fields, never()).setValueOn(eq(DRILL_EVENT), anyInt(), any(), any());
    }

    @Test
    void fieldNamesAreReadByWhoeverPlansAppointments() {
        assertEquals(200, asManager("GET", PREFIX + "/events/field-names", null).code());
        assertEquals(
                EventRefusal.EVENTS_NOT_YOURS_TO_RUN,
                refusalOf(asMemberWithoutCategory("GET", PREFIX + "/events/field-names", null)));
    }

    @Test
    void theManagerAttachesAndTakesOffFilesOfTheirAppointmentsOnly() {
        String attach = "{\"fileId\": 5, \"label\": null, \"internal\": false}";
        assertEquals(
                201,
                asManager("POST", eventPath(YOUTH_EVENT, "/attachments"), attach)
                        .code());
        assertEquals(
                EventRefusal.EVENT_NOT_YOURS_TO_MANAGE,
                refusalOf(asManager("POST", eventPath(DRILL_EVENT, "/attachments"), attach)));
        verify(attachments).attach(AppointmentOwner.EVENT, YOUTH_EVENT, STATION_ID, 5, null, false);
        verify(attachments, never()).attach(any(), eq(DRILL_EVENT), anyInt(), anyInt(), any(), anyBoolean());

        assertEquals(
                204,
                asManager("DELETE", eventPath(YOUTH_EVENT, "/attachments/9"), null)
                        .code());
        assertEquals(
                EventRefusal.EVENT_NOT_YOURS_TO_MANAGE,
                refusalOf(asManager("DELETE", eventPath(DRILL_EVENT, "/attachments/9"), null)));
        verify(attachments).detach(AppointmentOwner.EVENT, 9);
    }

    @Test
    void storedPlacesAreReadByWhoeverPlansAppointments() {
        String path = PREFIX + "/station/places?text=Wache";
        assertEquals(200, asManager("GET", path, null).code());
        assertEquals(EventRefusal.EVENTS_NOT_YOURS_TO_RUN, refusalOf(asMemberWithoutCategory("GET", path, null)));
        verify(places).find(STATION_ID, "Wache");
    }

    @Test
    void theNotesOfAnEventGroupAreKeptByTheManagersOfItsCategory() {
        String path = PREFIX + "/notes/event_group/" + EVENT_GROUP_ID;
        var mine = serving(EventAuthorityStub.withGroupCategory(YOUTH, YOUTH))
                .call(STATION_ID, "GET", path, null, StationPermission.USER);
        var other = serving(EventAuthorityStub.withGroupCategory(DRILLS, YOUTH))
                .call(STATION_ID, "GET", path, null, StationPermission.USER);

        assertEquals(200, mine.code());
        assertEquals(CommentRefusal.NOTES_NOT_YOURS, refusalOf(other));
        verify(notes).findNote(any(), eq(EVENT_GROUP_ID), eq(STATION_ID));
    }

    @Test
    void theManagerWithoutTheInternalRightNeitherKeepsBackNorOpensAFile() {
        var kept = asManager("PUT", eventPath(YOUTH_EVENT, "/attachments/9"), "{\"label\": null, \"internal\": true}");
        var relabelled = asManager("PUT", eventPath(YOUTH_EVENT, "/attachments/9"), "{\"label\": \"Plan\"}");

        assertEquals(EventRefusal.INTERNAL_FILES_NOT_YOURS, refusalOf(kept));
        assertEquals(204, relabelled.code());
        verify(attachments, never()).update(eq(AppointmentOwner.EVENT), eq(9), any(), eq(true));
    }

    @Test
    void attachingAsksWhetherTheFileIsKeptBackFromTheCaller() {
        asManager("POST", eventPath(YOUTH_EVENT, "/attachments"), "{\"fileId\": 5}");

        verify(attachments).requireMayAttach(eq(STATION_ID), eq(5), any());
    }
}
