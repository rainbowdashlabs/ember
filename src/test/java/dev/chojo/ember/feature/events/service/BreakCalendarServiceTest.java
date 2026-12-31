/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.events.service;

import dev.chojo.ember.api.refusal.EventRefusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.feature.events.entity.BreakCalendarFailure;
import dev.chojo.ember.feature.events.entity.CalendarBreak;
import dev.chojo.ember.feature.events.entity.CalendarBreaks;
import dev.chojo.ember.feature.events.entity.EventBreak;
import dev.chojo.ember.feature.events.repository.BreakCalendarRepository;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.feature.station.entity.StationModule;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Breaks kept in step with a calendar: what is added, moved and removed, and what is left alone. */
class BreakCalendarServiceTest extends RepositoryTestBase {
    private static final String ADDRESS = "https://ferien.example/berlin.ics";
    private static final Instant NOW = Instant.parse("2026-11-02T09:00:00Z");
    private static final Instant NEXT_DAY = NOW.plus(Duration.ofHours(25));
    private static final CalendarBreak AUTUMN = entry("herbst", "Herbstferien", "2026-10-19", "2026-10-31");
    private static final CalendarBreak RUNNING = entry("bruecke", "Projektwoche", "2026-10-30", "2026-11-05");
    private static final CalendarBreak WINTER = entry("winter", "Winterferien", "2027-02-01", "2027-02-06");
    private static final CalendarBreak EASTER = entry("ostern", "Osterferien", "2027-03-22", "2027-04-02");

    private final BreakCalendarRepository calendars = new BreakCalendarRepository();
    private BreakCalendarFetcher fetcher;
    private BreakCalendarService service;
    private Station station;

    private static CalendarBreak entry(String uid, String name, String from, String to) {
        return new CalendarBreak(uid, name, LocalDate.parse(from), LocalDate.parse(to));
    }

    @BeforeEach
    void setup() {
        station = stationRepo.create("Break Calendar Station");
        fetcher = mock(BreakCalendarFetcher.class);
        service = new BreakCalendarService(calendars, fetcher, occurrenceCalendar);
    }

    @AfterEach
    void cleanup() {
        stationRepo.delete(station.id());
    }

    /** Lets the address answer with these entries, also after it was made to fail. */
    private void serves(CalendarBreak... entries) {
        doReturn(new CalendarBreaks(List.of(entries), 0)).when(fetcher).fetch(any());
    }

    private int subscribe(CalendarBreak... entries) {
        serves(entries);
        return service.subscribe(station.id(), "Berlin", ADDRESS, NOW).id();
    }

    private List<String> names() {
        return eventBreakRepo.findByStation(station.id()).stream()
                .map(EventBreak::name)
                .toList();
    }

    private EventBreak named(String name) {
        return eventBreakRepo.findByStation(station.id()).stream()
                .filter(entry -> entry.name().equals(name))
                .findFirst()
                .orElseThrow();
    }

    private static void assertRefused(EventRefusal refusal, Executable call) {
        assertEquals(refusal, assertThrows(RefusalResponse.class, call).refusal());
    }

    @Test
    void addingACalendarTakesItsBreaksOverExceptThoseThatAreOver() {
        serves(AUTUMN, RUNNING, WINTER);

        var calendar = service.subscribe(station.id(), " Berlin ", "webcal://ferien.example/berlin.ics", NOW);

        verify(fetcher).fetch(ADDRESS);
        assertEquals("Berlin", calendar.name());
        assertEquals(ADDRESS, calendar.address());
        assertEquals(NOW, calendar.lastSuccessAt());
        assertNull(calendar.failure());
        assertEquals(List.of("Projektwoche", "Winterferien"), names());
        assertEquals(calendar.id(), named("Winterferien").calendarId());
        assertTrue(eventBreakRepo.isDateInBreak(station.id(), LocalDate.of(2027, 2, 6)));
    }

    @Test
    void aBreakEnteredBeforeIsTakenOverInsteadOfStandingThereTwice() {
        var own = eventBreakRepo.create(station.id(), WINTER.name(), WINTER.startDate(), WINTER.endDate());
        eventBreakRepo.create(station.id(), "Lager", WINTER.startDate(), WINTER.endDate());

        int id = subscribe(WINTER);

        assertEquals(2, names().size());
        assertEquals(id, eventBreakRepo.findById(own.id()).orElseThrow().calendarId());
        assertNull(named("Lager").calendarId());
    }

    @Test
    void theNextFetchMovesAddsAndRemovesButLeavesWhatHasBegun() {
        subscribe(RUNNING, WINTER);
        int winterId = named("Winterferien").id();
        serves(entry("winter", "Winterferien neu", "2027-02-02", "2027-02-07"), EASTER);

        service.syncDue(NEXT_DAY);

        assertEquals(List.of("Projektwoche", "Winterferien neu", "Osterferien"), names());
        var winter = named("Winterferien neu");
        assertEquals(winterId, winter.id());
        assertEquals(LocalDate.of(2027, 2, 2), winter.startDate());

        serves(EASTER);
        service.syncDue(NEXT_DAY.plus(Duration.ofHours(25)));
        assertEquals(List.of("Projektwoche", "Osterferien"), names());
    }

    @Test
    void aFailedFetchChangesNothingAndIsShownUntilTheNextSuccess() {
        int id = subscribe(WINTER);
        when(fetcher.fetch(any())).thenThrow(EventRefusal.BREAK_CALENDAR_EMPTY.raise());

        service.syncDue(NEXT_DAY);

        assertEquals(List.of("Winterferien"), names());
        var failed = service.findById(id).orElseThrow();
        assertEquals(BreakCalendarFailure.EMPTY, failed.failure());
        assertEquals(NOW, failed.lastSuccessAt());

        serves(WINTER);
        service.syncDue(NEXT_DAY.plus(Duration.ofHours(25)));
        assertNull(service.findById(id).orElseThrow().failure());
    }

    @Test
    void newIdentifiersOfTheSameBreaksNeitherDoubleARunningOneNorBringAHiddenOneBack() {
        subscribe(RUNNING, WINTER);
        service.setHidden(named("Winterferien"), true);
        serves(
                entry("neu-1", RUNNING.name(), "2026-10-30", "2026-11-05"),
                entry("neu-2", WINTER.name(), "2027-02-01", "2027-02-06"));

        service.syncDue(NEXT_DAY);

        assertEquals(List.of("Projektwoche"), names());
        assertEquals(1, service.findHidden(station.id()).size());
    }

    @Test
    void anEntryMovedIntoThePastTakesItsBreakAlong() {
        subscribe(WINTER, EASTER);
        serves(entry("winter", WINTER.name(), "2026-02-01", "2026-02-06"), EASTER);

        service.syncDue(NEXT_DAY);

        assertEquals(List.of("Osterferien"), names());
    }

    @Test
    void aBreakThatIsOverStaysWhereItIsWhenItsIdentifierIsUsedAgain() {
        subscribe(RUNNING);
        serves(entry("bruecke", "Projektwoche", "2027-10-30", "2027-11-05"));

        service.syncDue(Instant.parse("2027-01-10T09:00:00Z"));

        var breaks = eventBreakRepo.findByStation(station.id());
        assertEquals(
                List.of(RUNNING.startDate(), LocalDate.of(2027, 10, 30)),
                breaks.stream().map(EventBreak::startDate).toList());
        assertNull(breaks.getFirst().calendarId());
    }

    @Test
    void theSameCalendarAddedTwiceAtOnceIsRefusedBeforeTheDatabaseRefusesIt() {
        doAnswer(call -> {
                    calendars.create(station.id(), "Schneller", ADDRESS);
                    return new CalendarBreaks(List.of(WINTER), 0);
                })
                .when(fetcher)
                .fetch(any());

        assertRefused(
                EventRefusal.BREAK_CALENDAR_ALREADY_THERE,
                () -> service.subscribe(station.id(), "Berlin", ADDRESS, NOW));
        assertTrue(names().isEmpty());
    }

    @Test
    void aCalendarRemovedWhileItIsFetchedLeavesNothingBehind() {
        int id = subscribe(WINTER);
        doAnswer(call -> {
                    service.remove(service.findById(id).orElseThrow(), false, NOW);
                    return new CalendarBreaks(List.of(WINTER, EASTER), 0);
                })
                .when(fetcher)
                .fetch(any());

        service.syncDue(NEXT_DAY);

        assertTrue(names().isEmpty());
    }

    @Test
    void oneCalendarThatFailsDoesNotKeepTheNextWaiting() {
        subscribe(WINTER);
        serves(EASTER);
        service.subscribe(station.id(), "Zweiter", ADDRESS + "?2", NOW);
        doThrow(new IllegalStateException("broken")).when(fetcher).fetch(ADDRESS);
        doReturn(new CalendarBreaks(List.of(RUNNING), 0)).when(fetcher).fetch(ADDRESS + "?2");

        service.syncDue(NEXT_DAY);

        assertEquals(List.of("Projektwoche", "Winterferien"), names());
    }

    @Test
    void aShutdownIsNoFailureOfTheCalendar() {
        int id = subscribe(WINTER);
        doAnswer(call -> {
                    Thread.currentThread().interrupt();
                    throw EventRefusal.BREAK_CALENDAR_UNREACHABLE.raise();
                })
                .when(fetcher)
                .fetch(any());

        service.syncDue(NEXT_DAY);

        assertTrue(Thread.interrupted());
        assertNull(service.findById(id).orElseThrow().failure());
    }

    @Test
    void aCalendarOfAStationThatJustMovedHereWaitsForItsBreaks() {
        calendars.create(station.id(), "Berlin", ADDRESS);

        assertTrue(calendars.findDue(Instant.now(), Instant.now().minus(Duration.ofHours(6))).stream()
                .noneMatch(calendar -> calendar.stationId() == station.id()));
        assertTrue(calendars.findDue(Instant.now(), Instant.now().plus(Duration.ofHours(6))).stream()
                .anyMatch(calendar -> calendar.stationId() == station.id()));
    }

    @Test
    void nothingIsFetchedForAStationThatMovedAwayOrSwitchedItsAppointmentsOff() {
        subscribe(WINTER);

        stationRepo.setDisabledModules(station.id(), Set.of(StationModule.EVENTS));
        service.syncDue(NEXT_DAY);
        stationRepo.setDisabledModules(station.id(), Set.of());
        stationRepo.markMovedAway(station.id(), "https://elsewhere.example");
        service.syncDue(NEXT_DAY);

        verify(fetcher, times(1)).fetch(any());
    }

    @Test
    void aHiddenBreakThatLostItsCalendarCanBeBroughtBack() {
        int id = subscribe(WINTER);
        var winter = named("Winterferien");
        service.setHidden(winter, true);
        calendars.delete(service.findById(id).orElseThrow());

        service.setHidden(eventBreakRepo.findById(winter.id()).orElseThrow(), false);

        assertEquals(List.of("Winterferien"), names());
    }

    @Test
    void aCalendarIsFetchedOnceADay() {
        subscribe(WINTER);

        service.syncDue(NOW.plus(Duration.ofHours(23)));
        verify(fetcher, times(1)).fetch(any());

        service.syncDue(NEXT_DAY);
        verify(fetcher, times(2)).fetch(any());
    }

    @Test
    void aHiddenBreakSuspendsNothingAndStaysHidden() {
        subscribe(WINTER, EASTER);
        var winter = named("Winterferien");

        service.setHidden(winter, true);
        service.syncDue(NEXT_DAY);

        assertEquals(List.of("Osterferien"), names());
        assertFalse(eventBreakRepo.isDateInBreak(station.id(), WINTER.startDate()));
        assertEquals(
                List.of(winter.id()),
                service.findHidden(station.id()).stream().map(EventBreak::id).toList());

        service.setHidden(winter, false);
        assertEquals(List.of("Winterferien", "Osterferien"), names());
        assertTrue(service.findHidden(station.id()).isEmpty());
    }

    @Test
    void aBreakTheStationWroteCannotBeHidden() {
        var own = eventBreakRepo.create(station.id(), "Lager", WINTER.startDate(), WINTER.endDate());

        assertRefused(EventRefusal.EVENT_BREAK_NOT_FROM_CALENDAR, () -> service.setHidden(own, true));
    }

    @Test
    void removingACalendarTakesItsBreaksAlongExceptThoseThatAreOver() {
        int id = subscribe(RUNNING, WINTER);

        service.remove(service.findById(id).orElseThrow(), false, Instant.parse("2026-11-20T09:00:00Z"));

        assertEquals(List.of("Projektwoche"), names());
        assertNull(named("Projektwoche").calendarId());
        assertTrue(service.findByStation(station.id()).isEmpty());
    }

    @Test
    void removingACalendarCanLeaveItsBreaksWithTheStation() {
        int id = subscribe(WINTER, EASTER);
        service.setHidden(named("Osterferien"), true);

        service.remove(service.findById(id).orElseThrow(), true, NOW);

        assertEquals(List.of("Winterferien"), names());
        assertNull(named("Winterferien").calendarId());
        assertTrue(service.findHidden(station.id()).isEmpty());
    }

    @Test
    void refusesACalendarThatIsIncompleteThereAlreadyOrOneTooMany() {
        assertRefused(EventRefusal.BREAK_CALENDAR_INCOMPLETE, () -> service.subscribe(station.id(), " ", ADDRESS, NOW));
        assertRefused(
                EventRefusal.BREAK_CALENDAR_INCOMPLETE, () -> service.subscribe(station.id(), "Berlin", null, NOW));
        verify(fetcher, never()).fetch(any());

        subscribe(WINTER);
        assertRefused(
                EventRefusal.BREAK_CALENDAR_ALREADY_THERE,
                () -> service.subscribe(station.id(), "Nochmal", ADDRESS, NOW));

        for (int i = 1; i < BreakCalendarService.MAX_CALENDARS; i++) {
            calendars.create(station.id(), "Kalender " + i, ADDRESS + "?" + i);
        }
        assertRefused(
                EventRefusal.BREAK_CALENDARS_TOO_MANY,
                () -> service.subscribe(station.id(), "Elfter", ADDRESS + "?11", NOW));
    }

    @Test
    void aCalendarThatCannotBeFetchedIsNotAdded() {
        when(fetcher.fetch(any())).thenThrow(EventRefusal.BREAK_CALENDAR_UNREACHABLE.raise());

        assertRefused(
                EventRefusal.BREAK_CALENDAR_UNREACHABLE, () -> service.subscribe(station.id(), "Berlin", ADDRESS, NOW));

        assertTrue(service.findByStation(station.id()).isEmpty());
    }
}
