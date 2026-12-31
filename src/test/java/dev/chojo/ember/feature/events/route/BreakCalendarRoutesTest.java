/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.events.route;

import dev.chojo.ember.api.RouteHarness;
import dev.chojo.ember.api.TestSessions;
import dev.chojo.ember.api.TestUploads;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.EventRefusal;
import dev.chojo.ember.feature.events.entity.BreakCalendar;
import dev.chojo.ember.feature.events.entity.EventBreak;
import dev.chojo.ember.feature.events.service.BreakCalendarReader;
import dev.chojo.ember.feature.events.service.BreakCalendarService;
import dev.chojo.ember.feature.events.service.EventBreakService;
import dev.chojo.ember.feature.events.service.EventCategoryService;
import dev.chojo.ember.feature.events.service.EventCrudService;
import dev.chojo.ember.feature.events.service.EventFieldDefaultService;
import dev.chojo.ember.feature.events.service.EventFieldService;
import dev.chojo.ember.feature.events.service.OccurrenceCalendar;
import io.javalin.testtools.Response;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static dev.chojo.ember.api.RouteHarness.PREFIX;
import static dev.chojo.ember.api.RouteHarness.json;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** Breaks taken from a calendar file or address, by whoever keeps the breaks of the station. */
class BreakCalendarRoutesTest {
    private static final int STATION_ID = 3;
    private static final String FILE = PREFIX + "/events/breaks/calendar-file";
    private static final String CALENDAR = """
            BEGIN:VCALENDAR
            BEGIN:VEVENT
            UID:herbst
            SUMMARY:Herbstferien
            DTSTART;VALUE=DATE:20261019
            DTEND;VALUE=DATE:20261101
            END:VEVENT
            END:VCALENDAR
            """.replace("\n", "\r\n");

    private static final String CALENDARS = PREFIX + "/events/breaks/calendars";
    private static final BreakCalendar BERLIN =
            new BreakCalendar(5, STATION_ID, "Berlin", "https://ferien.example/geheim.ics", null, null);
    private static final BreakCalendar ELSEWHERE =
            new BreakCalendar(6, 4, "Drüben", "https://ferien.example/drueben.ics", null, null);
    private static final EventBreak WINTER =
            new EventBreak(8, STATION_ID, "Winter", LocalDate.of(2027, 2, 1), LocalDate.of(2027, 2, 6), 5);
    private static final EventBreak WINTER_ELSEWHERE =
            new EventBreak(9, 4, "Winter", LocalDate.of(2027, 2, 1), LocalDate.of(2027, 2, 6), 6);

    private BreakCalendarService calendars;
    private EventBreakService breaks;
    private RouteHarness harness;

    @BeforeEach
    void setup() {
        calendars = mock(BreakCalendarService.class);
        when(calendars.findById(5)).thenReturn(Optional.of(BERLIN));
        when(calendars.findById(6)).thenReturn(Optional.of(ELSEWHERE));
        breaks = mock(EventBreakService.class);
        when(breaks.findById(8)).thenReturn(Optional.of(WINTER));
        when(breaks.findById(9)).thenReturn(Optional.of(WINTER_ELSEWHERE));
        harness = RouteHarness.serving(new BreakCalendarRoutes(calendars, breaks));
    }

    private Response call(String method, String path, String body, StationPermission permission) {
        return harness.call(STATION_ID, method, path, body, permission);
    }

    @Test
    void whoeverEditsAppointmentsReadsTheCalendarsAndTheHiddenBreaks() {
        when(calendars.findByStation(STATION_ID)).thenReturn(List.of(BERLIN));
        when(calendars.findHidden(STATION_ID)).thenReturn(List.of(WINTER));

        var read = json(call("GET", CALENDARS, null, StationPermission.EVENT_EDIT));

        assertEquals("Berlin", read.get("calendars").get(0).get("name").asString());
        assertEquals(8, read.get("hidden").get(0).get("id").asInt());
    }

    @Test
    void aMemberReachesNoneOfTheCalendars() {
        String request = "{\"name\": \"Berlin\", \"address\": \"https://ferien.example/a.ics\"}";

        assertEquals(403, call("GET", CALENDARS, null, StationPermission.USER).code());
        assertEquals(
                403, call("POST", CALENDARS, request, StationPermission.USER).code());
        assertEquals(
                403,
                call("DELETE", CALENDARS + "/5", null, StationPermission.USER).code());
        assertEquals(
                403,
                call("PUT", PREFIX + "/events/breaks/8/hidden", "{\"hidden\": true}", StationPermission.USER)
                        .code());
        verifyNoInteractions(calendars);
    }

    @Test
    void aCalendarIsAddedForTheStationOfTheCaller() {
        when(calendars.subscribe(eq(STATION_ID), eq("Berlin"), eq(BERLIN.address()), any()))
                .thenReturn(BERLIN);

        var added = call(
                "POST",
                CALENDARS,
                "{\"name\": \"Berlin\", \"address\": \"" + BERLIN.address() + "\"}",
                StationPermission.EVENT_EDIT);

        assertEquals(201, added.code());
        assertEquals(5, json(added).get("id").asInt());
    }

    @Test
    void anAddressThatDoesNotAnswerIsAMistakeToCorrectAndNoFaultOfTheServer() {
        when(calendars.subscribe(anyInt(), any(), any(), any()))
                .thenThrow(EventRefusal.BREAK_CALENDAR_UNREACHABLE.raise());

        assertEquals(
                400,
                call(
                                "POST",
                                CALENDARS,
                                "{\"name\": \"Berlin\", \"address\": \"https://ferien.example/falsch\"}",
                                StationPermission.EVENT_EDIT)
                        .code());
    }

    @Test
    void aCalendarIsRemovedWithItsBreaksUnlessTheyAreKept() {
        assertEquals(
                204,
                call("DELETE", CALENDARS + "/5", null, StationPermission.EVENT_EDIT)
                        .code());
        verify(calendars).remove(eq(BERLIN), eq(false), any());

        assertEquals(
                204,
                call("DELETE", CALENDARS + "/5?keepBreaks=true", null, StationPermission.EVENT_EDIT)
                        .code());
        verify(calendars).remove(eq(BERLIN), eq(true), any());
    }

    @Test
    void whatBelongsToAnotherStationIsNotFound() {
        assertEquals(
                404,
                call("DELETE", CALENDARS + "/6", null, StationPermission.EVENT_EDIT)
                        .code());
        assertEquals(
                404,
                call("PUT", PREFIX + "/events/breaks/9/hidden", "{\"hidden\": true}", StationPermission.EVENT_EDIT)
                        .code());
        verify(calendars, never()).remove(any(), anyBoolean(), any());
        verify(calendars, never()).setHidden(any(), anyBoolean());
    }

    @Test
    void aBreakOfACalendarIsHidden() {
        assertEquals(
                204,
                call("PUT", PREFIX + "/events/breaks/8/hidden", "{\"hidden\": true}", StationPermission.EVENT_EDIT)
                        .code());

        verify(calendars).setHidden(WINTER, true);
    }

    @Test
    void aBreakOfACalendarIsNeitherChangedNorDeleted() {
        harness = RouteHarness.serving(new EventStructureRoutes(
                mock(EventCrudService.class),
                mock(EventCategoryService.class),
                breaks,
                mock(EventFieldDefaultService.class),
                mock(EventFieldService.class),
                mock(OccurrenceCalendar.class),
                mock(EventVisibility.class),
                EventAuthorityStub.none()));
        String changed = "{\"name\": \"Neu\", \"startDate\": \"2027-02-01\", \"endDate\": \"2027-02-02\"}";

        assertEquals(
                409,
                call("PUT", PREFIX + "/events/breaks/8", changed, StationPermission.EVENT_EDIT)
                        .code());
        assertEquals(
                409,
                call("DELETE", PREFIX + "/events/breaks/8", null, StationPermission.EVENT_EDIT)
                        .code());
        verify(breaks, never()).update(anyInt(), any(), any(), any());
        verify(breaks, never()).delete(anyInt());
    }

    private Response upload(String content, StationPermission permission) {
        var session = harness.as(TestSessions.member(STATION_ID, permission));
        var file = TestUploads.multipart("ferien.ics", content.getBytes(StandardCharsets.UTF_8));
        return harness.request(client -> client.request(FILE, session.andThen(file)));
    }

    @Test
    void whoeverEditsAppointmentsReadsTheBreaksOfAFile() {
        var read = json(upload(CALENDAR, StationPermission.EVENT_EDIT));

        assertEquals(0, read.get("leftOut").asInt());
        var entry = read.get("entries").get(0);
        assertEquals("Herbstferien", entry.get("name").asString());
        assertEquals("2026-10-19", entry.get("startDate").asString());
        assertEquals("2026-10-31", entry.get("endDate").asString());
    }

    @Test
    void aMemberDoesNotReadCalendarFiles() {
        assertEquals(403, upload(CALENDAR, StationPermission.USER).code());
    }

    @Test
    void aFileThatIsNoCalendarIsRefused() {
        assertEquals(400, upload("<html></html>", StationPermission.EVENT_EDIT).code());
    }

    @Test
    void aFileThatIsTooLargeIsRefused() {
        String padded = CALENDAR + "X".repeat(BreakCalendarReader.MAX_BYTES);

        assertEquals(413, upload(padded, StationPermission.EVENT_EDIT).code());
    }

    @Test
    void aRequestWithoutAFileIsRefused() {
        assertEquals(
                400,
                harness.call(STATION_ID, "POST", FILE, null, StationPermission.EVENT_EDIT)
                        .code());
    }
}
