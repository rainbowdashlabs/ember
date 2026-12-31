/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.events.service;

import dev.chojo.ember.event.DomainEventBus;
import dev.chojo.ember.feature.events.entity.DatedEvent;
import dev.chojo.ember.feature.events.entity.EventFieldDraft;
import dev.chojo.ember.feature.events.entity.EventGroupContent;
import dev.chojo.ember.feature.events.entity.EventGroupDetails;
import dev.chojo.ember.feature.events.entity.EventGroupSetDraft;
import dev.chojo.ember.feature.events.entity.EventQuestionSettings;
import dev.chojo.ember.feature.events.entity.RegistrationDeadline;
import dev.chojo.ember.feature.events.entity.StationEvent;
import dev.chojo.ember.feature.events.entity.UpcomingEventOccurrence;
import dev.chojo.ember.feature.events.service.EventOccurrenceService.EventPageQuery;
import dev.chojo.ember.feature.events.service.EventOccurrenceService.EventState;
import dev.chojo.ember.feature.events.service.EventOccurrenceService.OccurrenceQuery;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.question.FieldType;
import dev.chojo.ember.feature.restriction.RestrictionAudience;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

import static dev.chojo.ember.repository.EventGroupFixtures.part;
import static org.junit.jupiter.api.Assertions.assertEquals;

/** The search over a station's appointments reaches the answers of their fields, the way they are shown. */
class EventSearchTest extends RepositoryTestBase {
    private Station station;
    private int accountId;
    private StationMember anna;
    private EventOccurrenceService occurrences;

    @BeforeEach
    void setup() {
        station = stationRepo.create("Event search Station");
        var account = accountRepo.create("anna@eventsearch.test", "Anna", "Brandmeister");
        accountId = account.id();
        anna = stationMemberRepo.create(station.id(), accountId);
        occurrences = newEventServices(new DomainEventBus(Set.of())).occurrence();
    }

    @AfterEach
    void cleanup() {
        stationRepo.delete(station.id());
        accountRepo.delete(accountId);
    }

    private LocalDate today() {
        return LocalDate.now(occurrenceCalendar.zoneOf(station.id()));
    }

    private StationEvent appointment(StationEvent.EventType type, LocalDate first) {
        var start = first.atTime(18, 0)
                .atZone(occurrenceCalendar.zoneOf(station.id()))
                .toInstant();
        return eventRepo.create(
                station.id(),
                "Dienst",
                null,
                type,
                type == StationEvent.EventType.ONE_TIME
                        ? null
                        : first.getDayOfWeek().getValue(),
                start,
                start.plus(Duration.ofHours(2)),
                null,
                false,
                RegistrationDeadline.none(),
                false,
                null,
                null,
                null,
                null);
    }

    private StationEvent appointmentIn(int days) {
        return appointment(StationEvent.EventType.ONE_TIME, today().plusDays(days));
    }

    private static int field(StationEvent event, String name, FieldType type, String config, String value) {
        return eventFieldRepo
                .create(event.id(), name, type, EventQuestionSettings.parse(config), value, 0, false, null, false)
                .id();
    }

    private static OccurrenceQuery search(String text) {
        return new OccurrenceQuery(null, null, false, text, null, null, 50, 0);
    }

    private List<Integer> found(String text) {
        return occurrences
                .findEventsPage(station.id(), null, new EventPageQuery(EventState.CURRENT, null, search(text)))
                .stream()
                .map(DatedEvent::event)
                .map(event -> event.id())
                .toList();
    }

    private static List<LocalDate> dates(List<UpcomingEventOccurrence> listed) {
        return listed.stream().map(UpcomingEventOccurrence::date).toList();
    }

    @Test
    void anAppointmentIsFoundByTheAnswerOfAField() {
        var drill = appointmentIn(3);
        appointmentIn(4);
        field(drill, "Ort", FieldType.LOCATION, "{}", "Schlauchturm Nord");

        assertEquals(List.of(drill.id()), found(" schlauchTURM "));
        assertEquals(List.of(), found("Ort"), "the name of a field is not an answer");
        assertEquals(
                List.of(today().plusDays(3)),
                dates(occurrences.findUpcomingOccurrences(station.id(), null, search("schlauchturm"))));
    }

    @Test
    void membersAreFoundByNameAndDatesAsTheyAreShown() {
        var drill = appointmentIn(3);
        var trip = appointmentIn(4);
        field(drill, "Ausbilder", FieldType.MEMBER_LIST, "{}", "[" + anna.id() + "]");
        field(trip, "Rückmeldung bis", FieldType.DATE, "{}", "2031-05-17");
        field(trip, "Mit Bus", FieldType.BOOLEAN, "{}", "true");

        assertEquals(List.of(drill.id()), found("brandmeister"));
        assertEquals(List.of(trip.id()), found("17.05.2031"));
        assertEquals(List.of(), found("true"));
    }

    @Test
    void anAnswerForOneDateFindsThatDateOnly() {
        var first = today().minusDays(14);
        var weekly = appointment(StationEvent.EventType.RECURRING, first);
        int topic = field(weekly, "Thema", FieldType.TEXT, "{\"perDate\":true}", "");
        eventFieldRepo.updateValueOn(topic, first.plusDays(7), "Knotenkunde");
        eventFieldRepo.updateValueOn(topic, first.plusDays(21), "Knotenkunde");
        eventFieldRepo.updateValueOn(topic, first.plusDays(22), "Knotenkunde");

        assertEquals(
                List.of(first.plusDays(21)),
                dates(occurrences.findUpcomingOccurrences(station.id(), null, search("knoten"))),
                "the next date answered, and not a day the appointment does not fall on");
        assertEquals(
                List.of(first.plusDays(7)),
                dates(occurrences.findPastOccurrences(station.id(), null, search("knoten"))));
        assertEquals(List.of(weekly.id()), found("knoten"));
    }

    @Test
    void aFieldOfTheEventGroupIsFoundUnlessTheAppointmentReplacesIt() {
        var group = newEventGroupService()
                .create(
                        station.id(),
                        new EventGroupDetails("Zeltlager", null, null, RegistrationDeadline.none(), false, null),
                        List.of(new EventGroupSetDraft(null, "Tage", 1)),
                        RestrictionAudience.empty(),
                        RestrictionAudience.empty(),
                        new EventGroupContent(
                                null,
                                List.of(new EventFieldDraft(
                                        null,
                                        "Ort",
                                        FieldType.LOCATION,
                                        EventQuestionSettings.empty(),
                                        "Seewiese",
                                        false,
                                        null,
                                        false))));
        var saturday = part(group, 20);
        var sunday = part(group, 21);
        field(sunday, "ort", FieldType.LOCATION, "{}", "Marktplatz");

        assertEquals(List.of(saturday.id()), found("seewiese"));
        assertEquals(List.of(sunday.id()), found("marktplatz"));
    }
}
