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
import dev.chojo.ember.feature.comment.entity.NoteEntityType;
import dev.chojo.ember.feature.comment.route.NoteRoutes;
import dev.chojo.ember.feature.comment.service.NoteService;
import dev.chojo.ember.feature.events.entity.EditScope;
import dev.chojo.ember.feature.events.entity.QueueOrder;
import dev.chojo.ember.feature.events.entity.StationEvent;
import dev.chojo.ember.feature.events.service.BatchEventService;
import dev.chojo.ember.feature.events.service.EventAuthority;
import dev.chojo.ember.feature.events.service.EventCancellationService;
import dev.chojo.ember.feature.events.service.EventChangeNotifier;
import dev.chojo.ember.feature.events.service.EventChangePreviewService;
import dev.chojo.ember.feature.events.service.EventCopyService;
import dev.chojo.ember.feature.events.service.EventCrudService;
import dev.chojo.ember.feature.events.service.EventEditScopeService;
import dev.chojo.ember.feature.events.service.EventExportService;
import dev.chojo.ember.feature.events.service.EventFieldRegistrationService;
import dev.chojo.ember.feature.events.service.EventGroupService;
import dev.chojo.ember.feature.events.service.EventOccurrenceService;
import dev.chojo.ember.feature.events.service.EventReminderService;
import dev.chojo.ember.feature.events.service.EventRestrictionService;
import dev.chojo.ember.feature.events.service.EventTemplateService;
import dev.chojo.ember.feature.events.service.OccurrenceCalendar;
import dev.chojo.ember.feature.members.service.GuardianPolicy;
import io.javalin.testtools.HttpClient;
import io.javalin.testtools.Request;
import io.javalin.testtools.Response;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.Optional;
import java.util.function.BiFunction;
import java.util.function.Consumer;

import static dev.chojo.ember.api.RouteHarness.PREFIX;
import static dev.chojo.ember.api.RouteHarness.body;
import static dev.chojo.ember.api.RouteHarness.refusalOf;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * A member who manages one event category runs the appointments of that category through the appointment
 * routes, and nothing else: not another category's appointments, not appointments without a category, and
 * no moving an appointment out of their categories.
 */
class CategoryManagerEventRoutesTest {
    private static final int STATION_ID = 3;
    private static final int YOUTH = 1;
    private static final int DRILLS = 2;
    private static final int YOUTH_EVENT = 40;
    private static final int DRILL_EVENT = 41;
    private static final int PLAIN_EVENT = 42;
    private static final int CREATED = 43;
    private static final String YOUTH_EVENT_BODY = """
            {"name": "Jugendabend", "eventType": "ONE_TIME",
             "startTime": "2027-03-01T17:00:00Z", "endTime": "2027-03-01T19:00:00Z", "categoryId": %s}""";

    private EventCrudService crudService;
    private EventEditScopeService scopeService;
    private EventCancellationService cancellations;
    private NoteService notes;
    private RouteHarness harness;
    private RouteHarness editorHarness;

    @BeforeEach
    void serve() {
        crudService = mock(EventCrudService.class);
        var youth = event(YOUTH_EVENT, YOUTH);
        var drill = event(DRILL_EVENT, DRILLS);
        var plain = event(PLAIN_EVENT, null);
        when(crudService.findById(YOUTH_EVENT)).thenReturn(Optional.of(youth));
        when(crudService.findById(DRILL_EVENT)).thenReturn(Optional.of(drill));
        when(crudService.findById(PLAIN_EVENT)).thenReturn(Optional.of(plain));
        when(crudService.delete(anyInt())).thenReturn(true);
        when(crudService.setQueueOrder(anyInt(), any())).thenReturn(Optional.of(youth));
        var created = event(CREATED, YOUTH);
        when(crudService.createWithoutEvent(
                        eq(STATION_ID),
                        any(),
                        any(),
                        any(),
                        any(),
                        any(),
                        any(),
                        any(),
                        anyBoolean(),
                        any(),
                        anyBoolean(),
                        any(),
                        any(),
                        any(),
                        any()))
                .thenReturn(created);
        when(crudService.setRepeatEnd(anyInt(), any(), any())).thenReturn(Optional.of(created));
        scopeService = mock(EventEditScopeService.class);
        when(scopeService.save(any(), any(), any())).thenAnswer(call -> call.getArgument(0));
        cancellations = mock(EventCancellationService.class);
        notes = mock(NoteService.class);
        when(notes.findNote(any(), anyInt(), anyInt())).thenReturn(Optional.empty());
        harness = serving(EventAuthorityStub.managing(YOUTH));
        editorHarness = serving(EventAuthorityStub.none());
    }

    private RouteHarness serving(EventAuthority authority) {
        var restrictions = mock(EventRestrictionService.class);
        var visibility = new EventVisibility(crudService, restrictions, mock(GuardianPolicy.class));
        var routes = new EventRoutes(
                crudService,
                mock(EventOccurrenceService.class),
                restrictions,
                mock(EventReminderService.class),
                mock(BatchEventService.class),
                mock(GuardianPolicy.class),
                mock(EventExportService.class),
                mock(EventTemplateService.class),
                mock(EventFieldRegistrationService.class),
                mock(OccurrenceCalendar.class),
                visibility,
                scopeService,
                mock(EventChangeNotifier.class),
                mock(EventChangePreviewService.class),
                mock(EventCopyService.class),
                authority);
        var cancellationRoutes = new EventCancellationRoutes(
                crudService, cancellations, mock(GuardianPolicy.class), visibility, authority);
        var noteRoutes = new NoteRoutes(notes, crudService, mock(EventGroupService.class), authority);
        return RouteHarness.serving(routes, cancellationRoutes, noteRoutes);
    }

    private static StationEvent event(int id, @Nullable Integer categoryId) {
        var event = mock(StationEvent.class);
        when(event.id()).thenReturn(id);
        when(event.stationId()).thenReturn(STATION_ID);
        when(event.categoryId()).thenReturn(categoryId);
        return event;
    }

    private Response asManager(BiFunction<HttpClient, Consumer<Request.Builder>, Response> call) {
        return harness.request(
                client -> call.apply(client, harness.as(TestSessions.member(STATION_ID, StationPermission.USER))));
    }

    private Response update(int eventId, @Nullable Integer categoryId) {
        return asManager((client, as) ->
                client.put(PREFIX + "/events/" + eventId, body(YOUTH_EVENT_BODY.formatted(categoryId)), as));
    }

    @Test
    void theManagerChangesAnAppointmentOfTheirCategory() {
        var answer = update(YOUTH_EVENT, YOUTH);

        assertEquals(200, answer.code());
        verify(scopeService).save(any(), any(), eq(EditScope.ALL));
    }

    @Test
    void anAppointmentOfAnotherCategoryOrNoneIsNotTheirs() {
        assertEquals(EventRefusal.EVENT_NOT_YOURS_TO_MANAGE, refusalOf(update(DRILL_EVENT, DRILLS)));
        assertEquals(EventRefusal.EVENT_NOT_YOURS_TO_MANAGE, refusalOf(update(PLAIN_EVENT, null)));
        verify(scopeService, never()).save(any(), any(), any());
    }

    @Test
    void anAppointmentMovesOnlyBetweenCategoriesTheManagerRuns() {
        assertEquals(EventRefusal.EVENT_CATEGORY_NOT_YOURS, refusalOf(update(YOUTH_EVENT, DRILLS)));
        assertEquals(EventRefusal.EVENT_CATEGORY_NOT_YOURS, refusalOf(update(YOUTH_EVENT, null)));
        assertEquals(
                EventRefusal.EVENT_CATEGORY_NOT_HERE_FOR_EVENT,
                refusalOf(update(YOUTH_EVENT, EventAuthorityStub.FOREIGN_CATEGORY)));
        verify(scopeService, never()).save(any(), any(), any());
    }

    @Test
    void whoeverEditsEveryAppointmentStillFilesUnderNone() {
        var answer = editorHarness.request(client -> client.put(
                PREFIX + "/events/" + DRILL_EVENT,
                body(YOUTH_EVENT_BODY.formatted("null")),
                editorHarness.as(TestSessions.member(STATION_ID, StationPermission.EVENT_EDIT))));

        assertEquals(200, answer.code());
    }

    @Test
    void theManagerCreatesUnderTheirCategoryOnly() {
        var made =
                asManager((client, as) -> client.post(PREFIX + "/events", body(YOUTH_EVENT_BODY.formatted(YOUTH)), as));
        var elsewhere = asManager(
                (client, as) -> client.post(PREFIX + "/events", body(YOUTH_EVENT_BODY.formatted(DRILLS)), as));
        var none = asManager(
                (client, as) -> client.post(PREFIX + "/events", body(YOUTH_EVENT_BODY.formatted("null")), as));

        assertEquals(201, made.code());
        assertEquals(EventRefusal.EVENT_CATEGORY_NOT_YOURS, refusalOf(elsewhere));
        assertEquals(EventRefusal.EVENT_CATEGORY_NOT_YOURS, refusalOf(none));
    }

    @Test
    void aMemberWithoutACategoryCreatesNothing() {
        var plainHarness = serving(EventAuthorityStub.none());
        var answer = plainHarness.request(client -> client.post(
                PREFIX + "/events",
                body(YOUTH_EVENT_BODY.formatted(YOUTH)),
                plainHarness.as(TestSessions.member(STATION_ID, StationPermission.USER))));

        assertEquals(EventRefusal.EVENT_CATEGORY_NOT_YOURS, refusalOf(answer));
    }

    @Test
    void theManagerDeletesAndOrdersTheirAppointmentsOnly() {
        assertEquals(
                204,
                asManager((client, as) -> client.delete(PREFIX + "/events/" + YOUTH_EVENT, null, as))
                        .code());
        assertEquals(
                EventRefusal.EVENT_NOT_YOURS_TO_MANAGE,
                refusalOf(asManager((client, as) -> client.delete(PREFIX + "/events/" + DRILL_EVENT, null, as))));
        verify(crudService).delete(YOUTH_EVENT);
        verify(crudService, never()).delete(DRILL_EVENT);

        var ordered = asManager((client, as) -> client.put(
                PREFIX + "/events/" + YOUTH_EVENT + "/queue-order", body("{\"queueOrder\": \"FAIRNESS\"}"), as));
        assertEquals(200, ordered.code());
        verify(crudService).setQueueOrder(YOUTH_EVENT, QueueOrder.FAIRNESS);
    }

    @Test
    void theManagerCallsOffDatesOfTheirAppointmentsOnly() {
        var mine = asManager((client, as) ->
                client.post(PREFIX + "/events/" + YOUTH_EVENT + "/dates/2027-03-01/cancel", body("{}"), as));
        var other = asManager((client, as) ->
                client.post(PREFIX + "/events/" + DRILL_EVENT + "/dates/2027-03-01/cancel", body("{}"), as));
        var series =
                asManager((client, as) -> client.post(PREFIX + "/events/" + DRILL_EVENT + "/cancel", body("{}"), as));

        assertEquals(204, mine.code());
        assertEquals(EventRefusal.EVENT_NOT_YOURS_TO_MANAGE, refusalOf(other));
        assertEquals(EventRefusal.EVENT_NOT_YOURS_TO_MANAGE, refusalOf(series));
        verify(cancellations).cancelDate(any(), eq(LocalDate.of(2027, 3, 1)), any(), any());
        verify(cancellations, never()).cancelSeries(anyInt(), anyInt(), any());
    }

    @Test
    void theManagerKeepsTheNotesOfTheirAppointmentsOnly() {
        var mine = asManager((client, as) -> client.get(PREFIX + "/notes/event/" + YOUTH_EVENT, as));
        var other = asManager((client, as) -> client.get(PREFIX + "/notes/event/" + DRILL_EVENT, as));

        assertEquals(200, mine.code());
        assertEquals(403, other.code());
        verify(notes, never()).findNote(eq(NoteEntityType.EVENT), eq(DRILL_EVENT), anyInt());
    }
}
