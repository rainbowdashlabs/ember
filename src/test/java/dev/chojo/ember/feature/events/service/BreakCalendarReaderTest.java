/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.events.service;

import dev.chojo.ember.api.refusal.EventRefusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.feature.events.entity.CalendarBreak;
import dev.chojo.ember.feature.events.entity.CalendarBreaks;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Reading the breaks out of calendar files, those two publishers really serve among them. */
class BreakCalendarReaderTest {

    private static CalendarBreaks readSample(String name) throws IOException {
        try (var in = BreakCalendarReaderTest.class.getResourceAsStream("/events/" + name)) {
            return BreakCalendarReader.read(in);
        }
    }

    private static CalendarBreaks read(String... entries) {
        var text = new StringBuilder("BEGIN:VCALENDAR\r\nVERSION:2.0\r\n");
        for (String entry : entries) {
            text.append("BEGIN:VEVENT\r\n").append(entry.replace("\n", "\r\n")).append("\r\nEND:VEVENT\r\n");
        }
        return readText(text.append("END:VCALENDAR\r\n").toString());
    }

    private static CalendarBreaks readText(String text) {
        return BreakCalendarReader.read(text.getBytes(StandardCharsets.UTF_8));
    }

    private static CalendarBreak only(CalendarBreaks breaks) {
        assertEquals(1, breaks.entries().size());
        return breaks.entries().getFirst();
    }

    private static void assertRefused(EventRefusal refusal, byte[] content) {
        var refused = assertThrows(RefusalResponse.class, () -> BreakCalendarReader.read(content));
        assertEquals(refusal, refused.refusal());
    }

    @Test
    void readsTheHolidaysOfBerlin() throws IOException {
        var breaks = readSample("schulferien-berlin.ics");

        assertEquals(0, breaks.leftOut());
        assertEquals(
                new CalendarBreak(
                        "berlin-ferien-2026-herbst@berlin.de",
                        "Herbstferien",
                        LocalDate.of(2026, 10, 19),
                        LocalDate.of(2026, 10, 31)),
                breaks.entries().getFirst());
        assertTrue(breaks.entries().stream()
                .anyMatch(entry -> entry.name().equals("Unterrichtsfreier Tag")
                        && entry.startDate().equals(LocalDate.of(2027, 5, 7))
                        && entry.endDate().equals(LocalDate.of(2027, 5, 7))));
    }

    @Test
    void readsTheHolidaysOfAPrivatePublisherWithFoldedLines() throws IOException {
        var breaks = readSample("schulferien-niedersachsen.ics");

        assertEquals(7, breaks.entries().size());
        var first = breaks.entries().getFirst();
        assertEquals("Winterferien---Halbjahresferien-Niedersachsen-2026-20260202-schulferien.eu", first.uid());
        assertEquals("Winterferien / Halbjahresferien Niedersachsen 2026", first.name());
        assertEquals(LocalDate.of(2026, 2, 3), first.endDate());
    }

    @Test
    void anEntryWithoutAnEndLastsOneDayOrItsDuration() {
        assertEquals(
                LocalDate.of(2027, 5, 17),
                only(read("UID:a\nSUMMARY:Pfingstmontag\nDTSTART;VALUE=DATE:20270517"))
                        .endDate());
        assertEquals(
                LocalDate.of(2027, 5, 17),
                only(read("UID:a\nSUMMARY:Pfingstmontag\nDTSTART;VALUE=DATE:20270517\nDTEND;VALUE=DATE:20270517"))
                        .endDate());
        assertEquals(
                LocalDate.of(2027, 5, 23),
                only(read("UID:a\nSUMMARY:Lager\nDTSTART;VALUE=DATE:20270517\nDURATION:P1W"))
                        .endDate());
    }

    @Test
    void leavesOutWhatCannotBeABreakAndCountsIt() {
        var breaks = read(
                "UID:1\nSUMMARY:Übung\nDTSTART:20270517T170000Z\nDTEND:20270517T190000Z",
                "UID:2\nSUMMARY:Jeden Tag\nDTSTART;VALUE=DATE:20270517\nRRULE:FREQ=DAILY",
                "UID:3\nSUMMARY:Abgesagt\nDTSTART;VALUE=DATE:20270517\nSTATUS:CANCELLED",
                "UID:4\nSUMMARY: \nDTSTART;VALUE=DATE:20270517",
                "UID:5\nSUMMARY:Endlos\nDTSTART;VALUE=DATE:20270101\nDTEND;VALUE=DATE:20990101",
                "UID:6\nSUMMARY:Ferien\nDTSTART;VALUE=DATE:20270517",
                "UID:6\nSUMMARY:Doppelt\nDTSTART;VALUE=DATE:20270601",
                "UID:7\nSUMMARY:Verschoben\nDTSTART;VALUE=DATE:20270518\nRECURRENCE-ID;VALUE=DATE:20270517",
                "UID:8\nSUMMARY:Überlauf\nDTSTART;VALUE=DATE:20270517\nDURATION:P999999999Y");

        assertEquals("Ferien", only(breaks).name());
        assertEquals(8, breaks.leftOut());
    }

    @Test
    void takesAnEntryOfAYearAndNothingLonger() {
        var year = "UID:1\nSUMMARY:Jahr\nDTSTART;VALUE=DATE:20280101\nDTEND;VALUE=DATE:";

        assertEquals(LocalDate.of(2028, 12, 31), only(read(year + "20290101")).endDate());
        assertTrue(read(year + "20290102").entries().isEmpty());
    }

    @Test
    void readsAFileWithAByteOrderMarkAndBlankLines() {
        var breaks = readText((char) 0xFEFF + "BEGIN:VCALENDAR\r\n\r\nBEGIN:VEVENT\r\nUID:a\r\nSUMMARY:Ferien\r\n"
                + "DTSTART;VALUE=DATE:20270517\r\nEND:VEVENT\r\n\r\nEND:VCALENDAR\r\n");

        assertEquals("Ferien", only(breaks).name());
    }

    @Test
    void readsALetterWhoseBytesAFoldParts() {
        byte[] umlaut = "ü".getBytes(StandardCharsets.UTF_8);
        var file = new ByteArrayOutputStream();
        file.writeBytes("BEGIN:VCALENDAR\r\nBEGIN:VEVENT\r\nUID:a\r\nDTSTART;VALUE=DATE:20270517\r\nSUMMARY:Fr"
                .getBytes(StandardCharsets.UTF_8));
        file.write(umlaut[0]);
        file.writeBytes("\r\n ".getBytes(StandardCharsets.UTF_8));
        file.write(umlaut[1]);
        file.writeBytes("hjahr\r\nEND:VEVENT\r\nEND:VCALENDAR\r\n".getBytes(StandardCharsets.UTF_8));

        assertEquals(
                "Frühjahr", only(BreakCalendarReader.read(file.toByteArray())).name());
    }

    @Test
    void cutsALongTitleWithoutPartingACharacter() {
        String start = "x".repeat(BreakCalendarReader.MAX_NAME_LENGTH - 1);

        assertEquals(
                start,
                only(read("UID:a\nDTSTART;VALUE=DATE:20270517\nSUMMARY:" + start + "🚒 Lager"))
                        .name());
    }

    @Test
    void refusesAFileNestedWithoutEnd() {
        String nested = "BEGIN:VCALENDAR\r\n" + "BEGIN:VEVENT\r\n".repeat(50_000);

        assertRefused(EventRefusal.BREAK_CALENDAR_UNREADABLE, nested.getBytes(StandardCharsets.UTF_8));
    }

    @Test
    void readsATitleAsItIsMeantAndNotThatOfAnAlarm() {
        var entry = only(read("BEGIN:VALARM\nACTION:DISPLAY\nSUMMARY:Alarm\nEND:VALARM\n"
                + "SUMMARY:Ferien\\, Teil 1\\nNord\\; Süd\\\\West\nDTSTART;VALUE=DATE:20270517"));

        assertEquals("Ferien, Teil 1 Nord; Süd\\West", entry.name());
        assertEquals("2027-05-17 Ferien, Teil 1 Nord; Süd\\West", entry.uid());
    }

    @Test
    void refusesWhatIsNoCalendarOrTooLarge() {
        assertRefused(
                EventRefusal.BREAK_CALENDAR_UNREADABLE, "<html>Not found</html>".getBytes(StandardCharsets.UTF_8));
        assertRefused(EventRefusal.BREAK_CALENDAR_UNREADABLE, new byte[0]);
        assertRefused(EventRefusal.BREAK_CALENDAR_TOO_LARGE, new byte[BreakCalendarReader.MAX_BYTES + 1]);

        var many = new String[BreakCalendarReader.MAX_ENTRIES + 1];
        for (int i = 0; i < many.length; i++) many[i] = "UID:" + i + "\nSUMMARY:Tag\nDTSTART;VALUE=DATE:20270517";
        var refused = assertThrows(RefusalResponse.class, () -> read(many));
        assertEquals(EventRefusal.BREAK_CALENDAR_TOO_LARGE, refused.refusal());
    }
}
