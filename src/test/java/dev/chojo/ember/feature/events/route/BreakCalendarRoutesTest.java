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
import dev.chojo.ember.feature.events.service.BreakCalendarReader;
import io.javalin.testtools.Response;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static dev.chojo.ember.api.RouteHarness.PREFIX;
import static dev.chojo.ember.api.RouteHarness.json;
import static org.junit.jupiter.api.Assertions.assertEquals;

/** Breaks taken from a calendar file, by whoever keeps the breaks of the station. */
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

    private RouteHarness harness;

    @BeforeEach
    void setup() {
        harness = RouteHarness.serving(new BreakCalendarRoutes());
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
