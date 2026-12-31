/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.events.service;

import dev.chojo.ember.api.refusal.EventRefusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.feature.events.entity.BreakCalendar;
import dev.chojo.ember.feature.events.entity.BreakCalendarFailure;
import dev.chojo.ember.feature.events.entity.CalendarBreak;
import dev.chojo.ember.feature.events.entity.EventBreak;
import dev.chojo.ember.feature.events.repository.BreakCalendarRepository;
import dev.chojo.ember.lifecycle.Schedule;
import dev.chojo.ember.lifecycle.ScheduledTask;
import dev.chojo.ember.lifecycle.TaskSource;
import dev.chojo.ember.util.sql.Transactions;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.RejectedExecutionException;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Keeps the breaks of a station in step with calendars published elsewhere, such as the school holidays of a state.
 *
 * <p>Every calendar is fetched once a day. New entries become breaks, changed ones move them, and a break whose entry
 * vanished goes, unless it has begun: publishers drop what is past, and some serve one year only, which would end a
 * break in its middle at the turn of the year. A calendar that cannot be fetched, or suddenly holds nothing, changes
 * nothing.
 */
@Singleton
public class BreakCalendarService implements TaskSource {
    static final int MAX_CALENDARS = 10;
    static final Duration FETCH_AFTER = Duration.ofDays(1);

    /** How long a calendar that came with a moved station waits, so the breaks it already has arrive first. */
    static final Duration ARRIVAL_GRACE = Duration.ofHours(6);

    private static final int MAX_NAME_LENGTH = 100;
    private static final int MAX_ADDRESS_LENGTH = 2000;
    private static final Pattern WEBCAL = Pattern.compile("^webcals?://", Pattern.CASE_INSENSITIVE);
    private static final Logger log = LoggerFactory.getLogger(BreakCalendarService.class);

    private final BreakCalendarRepository calendars;
    private final BreakCalendarFetcher fetcher;
    private final OccurrenceCalendar occurrences;

    @Inject
    public BreakCalendarService(
            BreakCalendarRepository calendars, BreakCalendarFetcher fetcher, OccurrenceCalendar occurrences) {
        this.calendars = calendars;
        this.fetcher = fetcher;
        this.occurrences = occurrences;
    }

    @Override
    public List<ScheduledTask> scheduledTasks() {
        return List.of(new ScheduledTask(
                "break-calendars",
                Schedule.fixedDelay(Duration.ofMinutes(10), Duration.ofHours(1)),
                () -> syncDue(Instant.now())));
    }

    /** The calendars of a station. */
    public List<BreakCalendar> findByStation(int stationId) {
        return calendars.findByStation(stationId);
    }

    /** One calendar. */
    public Optional<BreakCalendar> findById(int id) {
        return calendars.findById(id);
    }

    /** The breaks from calendars a station set aside. */
    public List<EventBreak> findHidden(int stationId) {
        return calendars.findHidden(stationId);
    }

    /**
     * Adds a calendar and takes its breaks over at once, so somebody who entered a wrong address learns it here.
     *
     * @param stationId the station
     * @param name      what the station calls it
     * @param address   where it is; {@code webcal://} is read as {@code https://}
     * @param now       the moment it is added
     * @return the calendar, or refused with nothing written
     */
    public BreakCalendar subscribe(int stationId, @Nullable String name, @Nullable String address, Instant now) {
        String title = name == null ? "" : name.strip();
        String target = address == null ? "" : WEBCAL.matcher(address.strip()).replaceFirst("https://");
        if (title.isEmpty()
                || title.length() > MAX_NAME_LENGTH
                || target.isEmpty()
                || target.length() > MAX_ADDRESS_LENGTH) {
            throw EventRefusal.BREAK_CALENDAR_INCOMPLETE.raise();
        }
        requireRoomFor(stationId, target);
        var entries = fetcher.fetch(target).entries();
        return Transactions.call(() -> {
            calendars.lockStation(stationId);
            requireRoomFor(stationId, target);
            var calendar = calendars.create(stationId, title, target);
            takeOver(calendar, entries, now);
            log.info("Station {} added break calendar {} with {} entries", stationId, calendar.id(), entries.size());
            return calendars.findById(calendar.id()).orElseThrow();
        });
    }

    /**
     * Asked before the calendar is fetched and again right before it is written, since another request can add the
     * same one meanwhile. The database would refuse it too, but its message carries the address into the log.
     */
    private void requireRoomFor(int stationId, String address) {
        var present = calendars.findByStation(stationId);
        if (present.stream().anyMatch(calendar -> calendar.address().equals(address))) {
            throw EventRefusal.BREAK_CALENDAR_ALREADY_THERE.raise();
        }
        if (present.size() >= MAX_CALENDARS) throw EventRefusal.BREAK_CALENDARS_TOO_MANY.raise();
    }

    /**
     * Removes a calendar.
     *
     * @param calendar   the calendar
     * @param keepBreaks whether its breaks stay as breaks of the station; otherwise only those that are over stay
     * @param now        the moment it is removed
     */
    public void remove(BreakCalendar calendar, boolean keepBreaks, Instant now) {
        Transactions.run(() -> {
            if (!calendars.lock(calendar.id())) return;
            if (!keepBreaks) calendars.deleteBreaksFrom(calendar.id(), today(calendar, now));
            calendars.releaseBreaks(calendar.id());
            calendars.delete(calendar);
        });
        log.info("Removed break calendar {}", calendar.id());
    }

    /**
     * Sets a break of a calendar aside, so appointments take place in it again, or brings it back. The calendar
     * itself cannot be changed here, so this is the one thing a station decides about its breaks. Any hidden break
     * can be brought back, also one that lost its calendar.
     *
     * @param entry  the break
     * @param hidden whether it is set aside
     */
    public void setHidden(EventBreak entry, boolean hidden) {
        if (hidden && entry.calendarId() == null) throw EventRefusal.EVENT_BREAK_NOT_FROM_CALENDAR.raise();
        calendars.setHidden(entry.id(), hidden);
    }

    /**
     * Fetches every calendar that is due. One that fails is recorded as failed and never keeps the others waiting.
     * A shutdown ends the round, and what is left of it is still due afterwards.
     *
     * @param now the moment the fetching counts from
     */
    void syncDue(Instant now) {
        for (var calendar : calendars.findDue(now.minus(FETCH_AFTER), now.minus(ARRIVAL_GRACE))) {
            try {
                sync(calendar, now);
                if (Thread.currentThread().isInterrupted()) return;
            } catch (RejectedExecutionException e) {
                return;
            } catch (RuntimeException e) {
                log.warn("Break calendar {} could not be taken over", calendar.id(), e);
            }
        }
    }

    private void sync(BreakCalendar calendar, Instant now) {
        List<CalendarBreak> entries;
        try {
            entries = fetcher.fetch(calendar.address()).entries();
        } catch (RefusalResponse e) {
            if (Thread.currentThread().isInterrupted()) return;
            var failure = BreakCalendarFailure.of(e.refusal());
            calendars.recordFailure(calendar.id(), now, failure);
            log.info("Break calendar {} could not be fetched: {}", calendar.id(), failure);
            return;
        }
        Transactions.run(() -> {
            if (calendars.lock(calendar.id())) takeOver(calendar, entries, now);
        });
    }

    private void takeOver(BreakCalendar calendar, List<CalendarBreak> entries, Instant now) {
        LocalDate today = today(calendar, now);
        var current = entries.stream()
                .filter(entry -> !entry.endDate().isBefore(today))
                .toList();
        letGoOfPast(calendar, current, today);
        followNewUids(calendar, current);
        var held = uidsOf(current);
        for (var known : calendars.findEntries(calendar.id())) {
            if (known.startDate().isAfter(today) && !held.contains(known.uid())) {
                calendars.deleteEntry(calendar.id(), known.uid());
            }
        }
        for (var entry : current) {
            if (!calendars.adopt(calendar, entry)) calendars.upsert(calendar, entry);
        }
        calendars.recordSuccess(calendar.id(), now);
    }

    /**
     * Hands breaks that are over to the station where the calendar uses their identifier for something new. Some
     * publishers call the autumn holidays of every year the same, and last year's would move to this year.
     */
    private void letGoOfPast(BreakCalendar calendar, List<CalendarBreak> current, LocalDate today) {
        var held = uidsOf(current);
        calendars.findEntries(calendar.id()).stream()
                .filter(known -> known.endDate().isBefore(today) && held.contains(known.uid()))
                .forEach(known -> calendars.releaseEntry(calendar.id(), known.uid()));
    }

    /**
     * Recognises entries whose identifier changed by their name and days. Some publishers make up new identifiers
     * with every answer: a hidden break would come back, and a running one would be added again every day.
     */
    private void followNewUids(BreakCalendar calendar, List<CalendarBreak> current) {
        var held = uidsOf(current);
        var known = calendars.findEntries(calendar.id());
        var knownUids = uidsOf(known);
        var unclaimed = known.stream()
                .filter(entry -> !held.contains(entry.uid()))
                .collect(Collectors.toCollection(ArrayList::new));
        for (var entry : current) {
            if (knownUids.contains(entry.uid())) continue;
            unclaimed.stream().filter(entry::isSameBreak).findFirst().ifPresent(match -> {
                unclaimed.remove(match);
                calendars.rekey(calendar.id(), match.uid(), entry.uid());
            });
        }
    }

    private static Set<String> uidsOf(List<CalendarBreak> entries) {
        return entries.stream().map(CalendarBreak::uid).collect(Collectors.toSet());
    }

    private LocalDate today(BreakCalendar calendar, Instant now) {
        return now.atZone(occurrences.zoneOf(calendar.stationId())).toLocalDate();
    }
}
