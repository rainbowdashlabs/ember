/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.events.service;

import dev.chojo.ember.api.refusal.EventRefusal;
import dev.chojo.ember.feature.events.entity.CalendarBreak;
import dev.chojo.ember.feature.events.entity.CalendarBreaks;
import net.fortuna.ical4j.data.CalendarParserImpl;
import net.fortuna.ical4j.data.ContentHandler;
import net.fortuna.ical4j.data.ParserException;
import net.fortuna.ical4j.data.UnfoldingReader;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.io.InputStream;
import java.io.StringReader;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.Period;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Reads the breaks out of a calendar file in the iCalendar format, such as the school holidays a state publishes.
 *
 * <p>The file comes from somebody else, so only its lines are read, never a calendar built from them: building one
 * makes the library look up time zones, over the network where the file holds an address for one. An all-day entry
 * needs no time zone.
 *
 * <p>A long line is folded by its bytes, which can part the bytes of one letter. So the lines are put together one
 * byte per character first, and only a whole value is read as UTF-8.
 *
 * <p>The end a calendar writes for an all-day entry is the day after its last one. An entry without an end, or with
 * one that does not lie after its start, lasts a single day.
 */
public final class BreakCalendarReader {
    /** The most a calendar file may weigh. */
    public static final int MAX_BYTES = 1024 * 1024;

    static final int MAX_ENTRIES = 500;
    static final int MAX_NAME_LENGTH = 200;
    static final int MAX_DAYS = 366;

    private static final int MAX_UID_LENGTH = 500;
    private static final int MAX_DEPTH = 10;
    private static final Charset BYTES = StandardCharsets.ISO_8859_1;
    private static final String BYTE_ORDER_MARK = new String(new byte[] {(byte) 0xEF, (byte) 0xBB, (byte) 0xBF}, BYTES);
    private static final Set<String> REPEATING = Set.of("RRULE", "RDATE", "RECURRENCE-ID");
    private static final String EVENT = "VEVENT";
    private static final Pattern ESCAPED = Pattern.compile("\\\\([\\\\;,nN])");
    private static final Pattern WHITESPACE = Pattern.compile("\\s+");

    private BreakCalendarReader() {}

    /**
     * Reads a calendar file up to the size allowed.
     *
     * @param content the file
     * @return its breaks
     */
    public static CalendarBreaks read(InputStream content) {
        try {
            return read(content.readNBytes(MAX_BYTES + 1));
        } catch (IOException e) {
            throw EventRefusal.BREAK_CALENDAR_UNREADABLE.raise();
        }
    }

    /**
     * Reads a calendar file.
     *
     * @param content the bytes of the file
     * @return its breaks, refused where the file is no calendar, too large or holds too many entries
     */
    public static CalendarBreaks read(byte[] content) {
        if (content.length > MAX_BYTES) throw EventRefusal.BREAK_CALENDAR_TOO_LARGE.raise();
        var lines = new EntryLines();
        String bytes = new String(content, BYTES).strip();
        if (bytes.startsWith(BYTE_ORDER_MARK)) bytes = bytes.substring(BYTE_ORDER_MARK.length());
        try {
            new CalendarParserImpl(true).parse(new UnfoldingReader(new StringReader(bytes + "\r\n"), true), lines);
        } catch (IOException | ParserException | RuntimeException e) {
            throw EventRefusal.BREAK_CALENDAR_UNREADABLE.raise();
        }
        if (lines.found.size() > MAX_ENTRIES) throw EventRefusal.BREAK_CALENDAR_TOO_LARGE.raise();
        return breaksOf(lines.found);
    }

    private static CalendarBreaks breaksOf(List<Map<String, String>> found) {
        var entries = new ArrayList<CalendarBreak>();
        Set<String> taken = new HashSet<>();
        for (var properties : found) {
            entryOf(properties).filter(entry -> taken.add(entry.uid())).ifPresent(entries::add);
        }
        entries.sort(Comparator.comparing(CalendarBreak::startDate).thenComparing(CalendarBreak::name));
        return new CalendarBreaks(List.copyOf(entries), found.size() - entries.size());
    }

    private static Optional<CalendarBreak> entryOf(Map<String, String> properties) {
        boolean repeats = REPEATING.stream().anyMatch(properties::containsKey);
        if (repeats || "CANCELLED".equalsIgnoreCase(properties.get("STATUS"))) return Optional.empty();
        String name = titleOf(properties.getOrDefault("SUMMARY", ""));
        var start = dayOf(properties.get("DTSTART"));
        if (name.isEmpty() || start.isEmpty()) return Optional.empty();
        LocalDate first = start.get();
        LocalDate last;
        try {
            last = lastDay(first, properties);
        } catch (DateTimeException e) {
            return Optional.empty();
        }
        if (ChronoUnit.DAYS.between(first, last) >= MAX_DAYS) return Optional.empty();
        String uid = properties.getOrDefault("UID", "").strip();
        if (uid.isEmpty()) uid = first + " " + name;
        return Optional.of(new CalendarBreak(cut(uid, MAX_UID_LENGTH), name, first, last));
    }

    private static LocalDate lastDay(LocalDate first, Map<String, String> properties) {
        LocalDate after =
                dayOf(properties.get("DTEND")).orElseGet(() -> first.plus(durationOf(properties.get("DURATION"))));
        return after.isAfter(first) ? after.minusDays(1) : first;
    }

    private static Period durationOf(@Nullable String duration) {
        if (duration == null) return Period.ZERO;
        try {
            return Period.parse(duration.strip());
        } catch (DateTimeParseException e) {
            return Period.ZERO;
        }
    }

    /** The day an all-day value stands for, empty where a time of day follows it. */
    private static Optional<LocalDate> dayOf(@Nullable String value) {
        if (value == null) return Optional.empty();
        try {
            return Optional.of(LocalDate.parse(value.strip(), DateTimeFormatter.BASIC_ISO_DATE));
        } catch (DateTimeException e) {
            return Optional.empty();
        }
    }

    private static String titleOf(String written) {
        String plain = ESCAPED.matcher(written).replaceAll(match -> switch (match.group(1)) {
            case "n", "N" -> " ";
            case "\\" -> "\\\\";
            default -> match.group(1);
        });
        return cut(WHITESPACE.matcher(plain).replaceAll(" ").strip(), MAX_NAME_LENGTH);
    }

    private static String cut(String text, int length) {
        if (text.length() <= length) return text;
        int end = Character.isHighSurrogate(text.charAt(length - 1)) ? length - 1 : length;
        return text.substring(0, end).strip();
    }

    /** Collects the properties of every entry, leaving out those of what is nested in one, such as its alarms. */
    private static final class EntryLines implements ContentHandler {
        private final List<Map<String, String>> found = new ArrayList<>();
        private final Deque<String> open = new ArrayDeque<>();
        private Map<String, String> entry = new HashMap<>();
        private String property = "";

        @Override
        public void startCalendar() {
            open.clear();
        }

        @Override
        public void endCalendar() {
            open.clear();
        }

        /** Opens a component. The parser goes one call deeper for each, so a file nested without end is refused. */
        @Override
        public void startComponent(String name) {
            if (open.size() >= MAX_DEPTH) throw EventRefusal.BREAK_CALENDAR_UNREADABLE.raise();
            open.push(name.toUpperCase(Locale.ROOT));
            if (inEntry()) entry = new HashMap<>();
        }

        @Override
        public void endComponent(String name) {
            if (inEntry()) found.add(entry);
            open.poll();
        }

        @Override
        public void startProperty(String name) {
            property = name.toUpperCase(Locale.ROOT);
        }

        @Override
        public void propertyValue(String value) {
            if (inEntry()) entry.putIfAbsent(property, new String(value.getBytes(BYTES), StandardCharsets.UTF_8));
        }

        @Override
        public void endProperty(String name) {
            property = "";
        }

        /** Not needed: whether a value is a day shows in the value itself. */
        @Override
        public void parameter(String name, String value) {}

        private boolean inEntry() {
            return open.size() == 1 && EVENT.equals(open.peek());
        }
    }
}
