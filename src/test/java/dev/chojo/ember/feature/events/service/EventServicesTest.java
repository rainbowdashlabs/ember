/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.events.service;

import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.auth.StationUserType;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.event.DomainEventBus;
import dev.chojo.ember.feature.account.entity.Account;
import dev.chojo.ember.feature.attendance.entity.AttendanceFieldConfig;
import dev.chojo.ember.feature.content.entity.BlockAudience;
import dev.chojo.ember.feature.events.entity.AppointmentOwner;
import dev.chojo.ember.feature.events.entity.EventFieldDefault;
import dev.chojo.ember.feature.events.entity.EventQuestionSettings;
import dev.chojo.ember.feature.events.entity.EventRegistrationOpening;
import dev.chojo.ember.feature.events.entity.PickerMode;
import dev.chojo.ember.feature.events.entity.RegistrationDeadline;
import dev.chojo.ember.feature.events.entity.RegistrationFieldDraft;
import dev.chojo.ember.feature.events.entity.RegistrationStatus;
import dev.chojo.ember.feature.events.entity.StationEvent;
import dev.chojo.ember.feature.events.entity.UpcomingEventOccurrence;
import dev.chojo.ember.feature.events.repository.EventRegistrationFieldRepository;
import dev.chojo.ember.feature.events.service.EventOccurrenceService.EventKind;
import dev.chojo.ember.feature.events.service.EventOccurrenceService.EventPageQuery;
import dev.chojo.ember.feature.events.service.EventOccurrenceService.EventState;
import dev.chojo.ember.feature.events.service.EventOccurrenceService.OccurrenceQuery;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.question.FieldType;
import dev.chojo.ember.feature.restriction.RestrictionMode;
import dev.chojo.ember.feature.restriction.RestrictionSelection;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.feature.station.entity.StationFormat;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class EventServicesTest extends RepositoryTestBase {
    private static EventCrudService crudService;
    private static EventOccurrenceService occurrenceService;
    private static EventCategoryService categoryService;
    private static EventBreakService breakService;
    private static EventRestrictionService eventRestrictionService;
    private static EventFieldDefaultService fieldDefaultService;
    private static EventRegistrationService registrationService;
    private static EventReminderService reminderService;
    private static Station station;
    private static Account account;
    private static StationMember member;
    private static int eventId;
    private static int categoryId;

    @BeforeAll
    static void setup() {
        var services = newEventServices(new DomainEventBus(Set.of()));
        crudService = services.crud();
        occurrenceService = services.occurrence();
        categoryService = services.category();
        breakService = services.breaks();
        eventRestrictionService = services.restriction();
        fieldDefaultService = services.fieldDefault();
        registrationService = services.registration();
        reminderService = services.reminder();
        station = stationRepo.create("EventStation");
        account = accountRepo.create("event-svc@test.com", "Event", "Tester");
        member = stationMemberRepo.create(station.id(), account.id());
    }

    /**
     * The clock the appointments are read on, which is the station's and never the server's.
     *
     * <p>A station in Berlin is already on the next day for the two hours before midnight UTC, so a
     * test that asked UTC what day it was built its appointment for one day and then looked for it on
     * another. It passed for twenty-two hours out of twenty-four, which is the worst way for a test to
     * be wrong.
     */
    private static ZoneId stationZone() {
        return StationFormat.timezoneOf(stationRepo.findById(station.id()).orElse(null));
    }

    /** Today as the station has it, which is the day every one of these lookups answers about. */
    private static LocalDate stationToday() {
        return LocalDate.now(stationZone());
    }

    /** A page of a listing with no filter and no window, which is what most of these lookups ask for. */
    private static OccurrenceQuery page(int limit, int offset) {
        return new OccurrenceQuery(null, null, false, null, null, null, limit, offset);
    }

    /** The same page, narrowed to what a search field was typed into. */
    private static OccurrenceQuery searchPage(String search) {
        return new OccurrenceQuery(null, null, false, search, null, null, 100, 0);
    }

    /** The same page, narrowed to a stretch of days. */
    private static OccurrenceQuery window(LocalDate from, LocalDate to) {
        return new OccurrenceQuery(null, null, false, null, from, to, 100, 0);
    }

    /** A page of appointments themselves, of one half and one kind. */
    private static EventPageQuery eventPage(EventState state, EventKind kind) {
        return new EventPageQuery(state, kind, page(100, 0));
    }

    /** Today as a given station has it, which is the only clock its appointments are placed on. */
    private static LocalDate todayAt(int stationId) {
        return LocalDate.now(
                StationFormat.timezoneOf(stationRepo.findById(stationId).orElse(null)));
    }

    @AfterAll
    static void cleanup() {
        stationRepo.delete(station.id());
        accountRepo.delete(account.id());
    }

    @Test
    @Order(1)
    void createCategory() {
        var cat = categoryService.create(station.id(), "Training", 0, 3, true, "#ff6421");
        assertNotNull(cat);
        assertEquals("Training", cat.name());
        assertEquals("#ff6421", cat.color());
        assertEquals(3, cat.maxShownEvents());
        assertTrue(cat.isPublic());
        categoryId = cat.id();
    }

    @Test
    @Order(2)
    void findCategories() {
        var cats = categoryService.findByStation(station.id());
        assertTrue(cats.stream().anyMatch(c -> c.id() == categoryId));
    }

    @Test
    @Order(10)
    void createEvent() {
        var start = Instant.now().plus(1, ChronoUnit.DAYS);
        var end = start.plus(2, ChronoUnit.HOURS);
        var event = crudService.create(
                station.id(),
                "Weekly Training",
                "Regular training session",
                StationEvent.EventType.RECURRING,
                3,
                start,
                end,
                null,
                false,
                RegistrationDeadline.none(),
                false,
                categoryId,
                null,
                null,
                null);
        assertNotNull(event);
        assertEquals("Weekly Training", event.name());
        assertEquals(3, event.dayOfWeek());
        eventId = event.id();
    }

    /**
     * An appointment may run past midnight and over several days, so only the one order that cannot
     * happen is refused. It reaches further than the appointment: a sheet takes its times from here.
     */
    @Test
    @Order(10)
    void anAppointmentThatEndsBeforeItStartsIsRefused() {
        var start = Instant.now().plus(1, ChronoUnit.DAYS);

        assertThrows(
                RefusalResponse.class,
                () -> crudService.create(
                        station.id(),
                        "Rückwärts",
                        null,
                        StationEvent.EventType.ONE_TIME,
                        null,
                        start,
                        start.minus(1, ChronoUnit.HOURS),
                        null,
                        false,
                        RegistrationDeadline.none(),
                        false,
                        categoryId,
                        null,
                        null,
                        null));

        assertThrows(
                RefusalResponse.class,
                () -> crudService.update(
                        eventId,
                        "Rückwärts",
                        null,
                        StationEvent.EventType.ONE_TIME,
                        null,
                        start,
                        start.minus(1, ChronoUnit.HOURS),
                        null,
                        false,
                        RegistrationDeadline.none(),
                        false,
                        categoryId,
                        null,
                        null,
                        null,
                        null));
    }

    @Test
    @Order(11)
    void findById() {
        assertTrue(crudService.findById(eventId).isPresent());
        assertTrue(crudService.findById(999999).isEmpty());
    }

    @Test
    @Order(12)
    void findByStation() {
        var events = crudService.findByStation(station.id());
        assertTrue(events.stream().anyMatch(e -> e.id() == eventId));
    }

    @Test
    @Order(13)
    void updateEvent() {
        var start = Instant.now().plus(2, ChronoUnit.DAYS);
        var end = start.plus(2, ChronoUnit.HOURS);
        var result = crudService.update(
                eventId,
                "Updated Training",
                "New desc",
                StationEvent.EventType.RECURRING,
                4,
                start,
                end,
                null,
                true,
                RegistrationDeadline.none(),
                false,
                categoryId,
                false,
                null,
                null,
                null);
        assertTrue(result.isPresent());
        var updated = result.get();
        assertEquals("Updated Training", updated.name());
        assertEquals(4, updated.dayOfWeek());
        assertTrue(updated.requiresRegistration());
    }

    @Test
    @Order(20)
    void registerAndListRegistrations() {
        var start = Instant.now().plus(2, ChronoUnit.DAYS);
        var end = start.plus(2, ChronoUnit.HOURS);
        crudService.update(
                eventId,
                "Updated Training",
                "Desc",
                StationEvent.EventType.RECURRING,
                4,
                start,
                end,
                null,
                true,
                RegistrationDeadline.none(),
                false,
                categoryId,
                false,
                null,
                null,
                null);

        var reg = registrationService.register(
                eventId, member.id(), LocalDate.now().plusDays(7), false, null);
        assertNotNull(reg);
        assertEquals(member.id(), reg.memberId());

        var regs = registrationService.findByEvent(eventId);
        assertTrue(regs.stream().anyMatch(r -> r.memberId() == member.id()));
    }

    @Test
    @Order(21)
    void myRegistrations() {
        var mine = registrationService.findByMember(member.id());
        assertFalse(mine.isEmpty());
    }

    @Test
    @Order(22)
    void aQuestionAddedAfterSigningUpLeavesTheRegistrationShortOfAnAnswer() {
        var fieldRepo = new EventRegistrationFieldRepository();
        var required = new EventQuestionSettings(
                null, null, null, null, null, false, false, true, null, null, null, false, null);
        fieldRepo.replaceFields(
                eventId, List.of(new RegistrationFieldDraft("Allergies", FieldType.TEXT, required, false)));

        var owing = registrationService.findShortOfAnswer(List.of(member.id()));
        assertEquals(1, owing.size());
        var entry = owing.getFirst();
        assertEquals(eventId, entry.eventId());
        assertEquals(member.id(), entry.memberId());
        assertEquals("Updated Training", entry.eventName());

        var fieldId = fieldRepo.findByEvent(eventId).getFirst().id();
        fieldRepo.setValue(entry.registrationId(), fieldId, "none");
        assertTrue(registrationService.findShortOfAnswer(List.of(member.id())).isEmpty());

        fieldRepo.replaceFields(eventId, List.of());
    }

    @Test
    @Order(30)
    void createBreak() {
        var br = breakService.create(station.id(), "Summer", LocalDate.of(2020, 7, 1), LocalDate.of(2020, 8, 31));
        assertNotNull(br);
        var breaks = breakService.findByStation(station.id());
        assertTrue(breaks.stream().anyMatch(b -> b.id() == br.id()));
    }

    @Test
    @Order(31)
    void findBreakById() {
        var br = breakService.create(station.id(), "Winter", LocalDate.of(2020, 12, 20), LocalDate.of(2021, 1, 5));
        var found = breakService.findById(br.id());
        assertTrue(found.isPresent());
        assertEquals(br.id(), found.get().id());
        assertEquals("Winter", found.get().name());
    }

    @Test
    @Order(32)
    void updateBreak() {
        var br = breakService.create(station.id(), "Old Break", LocalDate.of(2020, 11, 1), LocalDate.of(2020, 11, 7));
        var updated = breakService.update(br.id(), "New Break", LocalDate.of(2020, 11, 2), LocalDate.of(2020, 11, 8));
        assertTrue(updated.isPresent());
        assertEquals("New Break", updated.get().name());
        assertEquals(LocalDate.of(2020, 11, 2), updated.get().startDate());
    }

    @Test
    @Order(33)
    void deleteBreak() {
        var br = breakService.create(station.id(), "Short Break", LocalDate.of(2026, 9, 1), LocalDate.of(2026, 9, 7));
        assertTrue(breakService.delete(br.id()));
        assertTrue(breakService.findById(br.id()).isEmpty());
    }

    @Test
    @Order(34)
    void updateBreakNotFound() {
        var updated = breakService.update(
                999999, "X", LocalDate.now(), LocalDate.now().plusDays(1));
        assertTrue(updated.isEmpty());
    }

    @Test
    @Order(40)
    void deleteEvent() {
        assertTrue(crudService.delete(eventId));
        assertTrue(crudService.findById(eventId).isEmpty());
    }

    @Test
    @Order(41)
    void deleteEventNotFound() {
        assertFalse(crudService.delete(999999));
    }

    @Test
    @Order(50)
    void findCategoryById() {
        var found = categoryService.findById(categoryId);
        assertTrue(found.isPresent());
        assertEquals(categoryId, found.get().id());
    }

    @Test
    @Order(51)
    void findCategoryByIdMissing() {
        assertTrue(categoryService.findById(999999).isEmpty());
    }

    @Test
    @Order(52)
    void updateCategory() {
        boolean updated = categoryService.update(categoryId, "Updated Training", 1, null, false, "#73ceff");
        assertTrue(updated);
        var found = categoryService.findById(categoryId).orElseThrow();
        assertEquals("Updated Training", found.name());
        assertEquals("#73ceff", found.color());
    }

    @Test
    @Order(53)
    void reorderCategories() {
        var cat2 = categoryService.create(station.id(), "Category 2", 1, null, false, null);
        categoryService.reorder(station.id(), List.of(cat2.id(), categoryId));
        assertEquals(0, categoryService.findById(cat2.id()).orElseThrow().position());
        assertEquals(1, categoryService.findById(categoryId).orElseThrow().position());
        categoryService.delete(cat2.id());
    }

    @Test
    @Order(54)
    void deleteCategory() {
        var cat = categoryService.create(station.id(), "Temp Cat", 99, null, false, null);
        assertTrue(categoryService.delete(cat.id()));
        assertTrue(categoryService.findById(cat.id()).isEmpty());
    }

    @Test
    @Order(60)
    void updateRegistrationStatus() {
        var start = Instant.now().plus(10, ChronoUnit.DAYS);
        var end = start.plus(2, ChronoUnit.HOURS);
        var event = crudService.create(
                station.id(),
                "Status Event",
                "desc",
                StationEvent.EventType.ONE_TIME,
                null,
                start,
                end,
                null,
                true,
                RegistrationDeadline.none(),
                true,
                categoryId,
                null,
                null,
                null);

        var reg = registrationService.register(event.id(), member.id(), LocalDate.of(2026, 10, 1), false, null);
        assertEquals(RegistrationStatus.PENDING, reg.status());

        boolean updated = registrationService.updateStatus(reg.id(), RegistrationStatus.ACCEPTED);
        assertTrue(updated);

        var found = registrationService.findById(reg.id()).orElseThrow();
        assertEquals(RegistrationStatus.ACCEPTED, found.status());
    }

    /**
     * Giving a place back is something somebody did, and the list has to be able to show who.
     *
     * <p>An unconfirmed place used to be removed outright on the reasoning that nothing had been
     * granted yet, which left whoever runs the appointment with a list one shorter than it was and
     * nothing at all to show who had dropped out of it. Both are kept now, and signing up again writes
     * over the same row rather than being turned away by it. The kept row is also what an undo has to
     * put back, so the story carries on into one.
     */
    @Test
    @Order(61)
    void aPlaceGivenBackIsKeptWhetherItHadBeenConfirmedOrNot() {
        var start = Instant.now().plus(11, ChronoUnit.DAYS);
        var event = crudService.create(
                station.id(),
                "Withdrawal Event",
                "desc",
                StationEvent.EventType.ONE_TIME,
                null,
                start,
                start.plus(2, ChronoUnit.HOURS),
                null,
                true,
                RegistrationDeadline.none(),
                true,
                categoryId,
                null,
                null,
                null);
        LocalDate day = LocalDate.of(2026, 10, 2);

        var confirmed = registrationService.register(event.id(), member.id(), day, true, null);
        assertTrue(registrationService.withdraw(confirmed.id()));
        assertEquals(
                RegistrationStatus.WITHDRAWN,
                registrationService.findById(confirmed.id()).orElseThrow().status());

        var again = registrationService.register(event.id(), member.id(), day, false, null);
        assertEquals(RegistrationStatus.PENDING, again.status(), "the withdrawn row does not stand in the way");

        assertTrue(registrationService.withdraw(again.id()));
        assertEquals(
                RegistrationStatus.WITHDRAWN,
                registrationService
                        .findById(again.id())
                        .orElseThrow(() -> new AssertionError("an unconfirmed place given back is kept too"))
                        .status());

        assertTrue(registrationService.undoWithdrawal(again.id()), "and it can be put back while the window is open");
        assertEquals(
                RegistrationStatus.PENDING,
                registrationService.findById(again.id()).orElseThrow().status(),
                "what comes back is the place that was held, not a fresh answer");
    }

    @Test
    @Order(62)
    void declineRegistration() {
        var start = Instant.now().plus(12, ChronoUnit.DAYS);
        var end = start.plus(2, ChronoUnit.HOURS);
        var event = crudService.create(
                station.id(),
                "Decline Event",
                "desc",
                StationEvent.EventType.ONE_TIME,
                null,
                start,
                end,
                null,
                true,
                RegistrationDeadline.none(),
                false,
                categoryId,
                null,
                null,
                null);

        var reg = registrationService.decline(event.id(), member.id(), LocalDate.of(2026, 10, 3), null);
        assertNotNull(reg);
        assertEquals(RegistrationStatus.DECLINED, reg.status());
    }

    /**
     * Declining a registration event is no promise never to come: somebody with no time on first sight
     * can still register while registration is open, and the registration replaces the decline.
     */
    @Test
    void aDeclineOfARegistrationEventCanBeFollowedByARegistration() {
        var start = Instant.now().plus(14, ChronoUnit.DAYS);
        var event = crudService.create(
                station.id(),
                "Erst abgemeldet",
                "desc",
                StationEvent.EventType.ONE_TIME,
                null,
                start,
                start.plus(2, ChronoUnit.HOURS),
                null,
                true,
                RegistrationDeadline.none(),
                false,
                categoryId,
                null,
                null,
                null);
        LocalDate day = LocalDate.ofInstant(start, stationZone());

        var declined = registrationService.decline(event.id(), member.id(), day, null);
        var registered = registrationService.register(event.id(), member.id(), day, false, null);

        assertEquals(RegistrationStatus.DECLINED, declined.status());
        assertEquals(declined.id(), registered.id(), "the same answer, changed");
        assertEquals(RegistrationStatus.PENDING, registered.status());
    }

    /** Giving up a place is an answer: whoever withdrew is not warned that registration is closing. */
    @Test
    void aMemberWhoGaveUpTheirPlaceIsNotAskedAgain() {
        var start = Instant.now().plus(15, ChronoUnit.DAYS);
        var event = crudService.create(
                station.id(),
                "Platz zurueckgegeben",
                "desc",
                StationEvent.EventType.ONE_TIME,
                null,
                start,
                start.plus(2, ChronoUnit.HOURS),
                null,
                true,
                RegistrationDeadline.none(),
                false,
                categoryId,
                null,
                null,
                null);
        LocalDate day = LocalDate.ofInstant(start, stationZone());
        var registered = registrationService.register(event.id(), member.id(), day, false, null);

        assertTrue(registrationService.withdraw(registered.id()));

        assertFalse(eventRegistrationRepo
                .findUnansweredMemberIds(event.id(), station.id(), day)
                .contains(member.id()));
    }

    /** An appointment that expects everybody, which is answered only with a refusal. */
    private StationEvent appointmentWithoutRegistration(String name, int inDays) {
        var start = Instant.now().plus(inDays, ChronoUnit.DAYS);
        return crudService.create(
                station.id(),
                name,
                "desc",
                StationEvent.EventType.ONE_TIME,
                null,
                start,
                start.plus(2, ChronoUnit.HOURS),
                null,
                false,
                RegistrationDeadline.none(),
                false,
                categoryId,
                null,
                null,
                null);
    }

    /**
     * Where everybody is expected, taking a refusal back leaves the member expected again. The row is
     * kept for the list and the undo, but nothing that asks who stays away finds them on it.
     */
    @Test
    @Order(66)
    void aRefusalTakenBackWhereEverybodyIsExpectedCountsTheMemberIn() {
        var event = appointmentWithoutRegistration("Refusal Taken Back", 14);
        LocalDate day = LocalDate.of(2026, 10, 14);

        var refusal = registrationService.decline(event.id(), member.id(), day, null);
        assertTrue(
                registrationService.findNotAttendingMemberIds(event.id(), day).contains(member.id()));

        assertTrue(registrationService.withdraw(refusal.id()));

        assertEquals(
                RegistrationStatus.WITHDRAWN,
                registrationService.findById(refusal.id()).orElseThrow().status(),
                "the row is kept as the record of what happened");
        assertFalse(
                registrationService.findNotAttendingMemberIds(event.id(), day).contains(member.id()),
                "the member is expected again");
    }

    /**
     * A "no" over a place held on an appointment that expects everybody declines rather than
     * withdraws, so it still keeps the member away.
     */
    @Test
    @Order(67)
    void aNoOverAPlaceWhereEverybodyIsExpectedDeclines() {
        var event = appointmentWithoutRegistration("No Over A Place", 15);
        LocalDate day = LocalDate.of(2026, 10, 15);

        var place = registrationService.register(event.id(), member.id(), day, true, null);
        assertTrue(registrationService.refuse(place.id()));

        assertEquals(
                RegistrationStatus.DECLINED,
                registrationService.findById(place.id()).orElseThrow().status());
        assertTrue(
                registrationService.findNotAttendingMemberIds(event.id(), day).contains(member.id()));
    }

    /** Where the appointment has to be signed up for, giving a place up still withdraws and keeps the member away. */
    @Test
    @Order(68)
    void aPlaceGivenUpWhereRegistrationIsRequiredKeepsTheMemberAway() {
        var start = Instant.now().plus(16, ChronoUnit.DAYS);
        var event = crudService.create(
                station.id(),
                "Place Given Up",
                "desc",
                StationEvent.EventType.ONE_TIME,
                null,
                start,
                start.plus(2, ChronoUnit.HOURS),
                null,
                true,
                RegistrationDeadline.none(),
                false,
                categoryId,
                null,
                null,
                null);
        LocalDate day = LocalDate.of(2026, 10, 16);

        var place = registrationService.register(event.id(), member.id(), day, true, null);
        assertTrue(registrationService.refuse(place.id()));

        assertEquals(
                RegistrationStatus.WITHDRAWN,
                registrationService.findById(place.id()).orElseThrow().status());
        assertTrue(
                registrationService.findNotAttendingMemberIds(event.id(), day).contains(member.id()));
    }

    @Test
    @Order(63)
    void findRegistrationsByDate() {
        var start = Instant.now().plus(13, ChronoUnit.DAYS);
        var end = start.plus(2, ChronoUnit.HOURS);
        var event = crudService.create(
                station.id(),
                "Date Event",
                "desc",
                StationEvent.EventType.ONE_TIME,
                null,
                start,
                end,
                null,
                true,
                RegistrationDeadline.none(),
                false,
                categoryId,
                null,
                null,
                null);

        LocalDate date = LocalDate.of(2026, 11, 1);
        registrationService.register(event.id(), member.id(), date, false, null);

        var regs = registrationService.findByEventAndDate(event.id(), date);
        assertFalse(regs.isEmpty());
        assertTrue(regs.stream().anyMatch(r -> r.memberId() == member.id()));
    }

    @Test
    @Order(64)
    void findPendingRegistrationsByStation() {
        var start = Instant.now().plus(14, ChronoUnit.DAYS);
        var event = crudService.create(
                station.id(),
                "Pending Event",
                "desc",
                StationEvent.EventType.ONE_TIME,
                null,
                start,
                start.plus(2, ChronoUnit.HOURS),
                null,
                true,
                RegistrationDeadline.none(),
                false,
                categoryId,
                null,
                null,
                null);
        var open = registrationService.register(event.id(), member.id(), LocalDate.of(2026, 11, 8), false, null);
        var declined = registrationService.decline(event.id(), member.id(), LocalDate.of(2026, 11, 9), null);

        var pending = registrationService.findPendingByStation(station.id());

        assertTrue(pending.stream().anyMatch(r -> r.id() == open.id()), "the open registration is found");
        assertFalse(pending.stream().anyMatch(r -> r.id() == declined.id()), "a declined one is not");
        assertTrue(pending.stream().allMatch(r -> r.status() == RegistrationStatus.PENDING));
    }

    @Test
    @Order(65)
    void findRegistrationCounts() {
        var counts = registrationService.findCountsByStation(station.id());
        assertNotNull(counts);
    }

    @Test
    @Order(70)
    void setAndFindRestrictions() {
        var start = Instant.now().plus(20, ChronoUnit.DAYS);
        var end = start.plus(2, ChronoUnit.HOURS);
        var event = crudService.create(
                station.id(),
                "Restricted Event",
                "desc",
                StationEvent.EventType.ONE_TIME,
                null,
                start,
                end,
                null,
                false,
                RegistrationDeadline.none(),
                false,
                categoryId,
                null,
                null,
                null);

        eventRestrictionService.setRestrictions(
                event.id(),
                new RestrictionSelection(List.of(StationUserType.MEMBER), List.of(), List.of(), List.of(), null));
        var restrictions = eventRestrictionService.findRestrictions(event.id());
        assertNotNull(restrictions);
    }

    @Test
    @Order(71)
    void updateRestrictionMode() {
        var start = Instant.now().plus(21, ChronoUnit.DAYS);
        var end = start.plus(2, ChronoUnit.HOURS);
        var event = crudService.create(
                station.id(),
                "Mode Event",
                "desc",
                StationEvent.EventType.ONE_TIME,
                null,
                start,
                end,
                null,
                false,
                RegistrationDeadline.none(),
                false,
                categoryId,
                null,
                null,
                null);

        eventRestrictionService.updateRestrictionMode(event.id(), RestrictionMode.OR);
        eventRestrictionService.updateRestrictionMode(event.id(), RestrictionMode.AND);
    }

    /** An audience naming one kind of member and nothing else. */
    private static RestrictionSelection onlyType(StationUserType type) {
        return new RestrictionSelection(List.of(type), List.of(), List.of(), List.of(), RestrictionMode.AND);
    }

    private static StationEvent openEvent(String name) {
        var start = Instant.now().plus(30, ChronoUnit.DAYS);
        return crudService.create(
                station.id(),
                name,
                "desc",
                StationEvent.EventType.ONE_TIME,
                null,
                start,
                start.plus(2, ChronoUnit.HOURS),
                null,
                false,
                RegistrationDeadline.none(),
                false,
                categoryId,
                null,
                null,
                null);
    }

    @Test
    @Order(73)
    void narrowingRegistrationLeavesTheEventVisible() {
        var event = openEvent("Registration Narrowed");
        eventRestrictionService.setRestrictions(event.id(), onlyType(StationUserType.GUARDIAN));

        var none = EnumSet.noneOf(StationPermission.class);
        assertTrue(eventRestrictionService.canView(event.id(), member.id(), none));
        assertFalse(eventRestrictionService.canRegister(event.id(), member.id(), none));
        assertFalse(eventRestrictionService.hasViewRestrictions(event.id()));
    }

    @Test
    @Order(74)
    void narrowingVisibilityHidesTheEvent() {
        var event = openEvent("Visibility Narrowed");
        eventRestrictionService.setViewRestrictions(event.id(), onlyType(StationUserType.GUARDIAN));

        var none = EnumSet.noneOf(StationPermission.class);
        assertFalse(eventRestrictionService.canView(event.id(), member.id(), none));
        assertTrue(eventRestrictionService.hasViewRestrictions(event.id()));
    }

    /**
     * Seeing contains registering. An event whose registration audience names this member but whose
     * view audience does not is closed to them, because there is nothing to answer about something
     * they never meet.
     */
    @Test
    @Order(75)
    void registeringNeedsSeeing() {
        var event = openEvent("Open To Register Only");
        eventRestrictionService.setRestrictions(event.id(), onlyType(StationUserType.MEMBER));
        eventRestrictionService.setViewRestrictions(event.id(), onlyType(StationUserType.GUARDIAN));

        var none = EnumSet.noneOf(StationPermission.class);
        assertFalse(eventRestrictionService.canRegister(event.id(), member.id(), none));
    }

    @Test
    @Order(76)
    void theTwoAudiencesAreStoredApart() {
        var event = openEvent("Two Audiences");
        eventRestrictionService.setRestrictions(event.id(), onlyType(StationUserType.MEMBER));
        eventRestrictionService.setViewRestrictions(event.id(), onlyType(StationUserType.GUARDIAN));

        assertEquals(
                List.of(StationUserType.MEMBER),
                eventRestrictionService.findRestrictions(event.id()).userTypes());
        assertEquals(
                List.of(StationUserType.GUARDIAN),
                eventRestrictionService.findViewRestrictions(event.id()).userTypes());
    }

    /**
     * What the lists hand out, which is the difference the whole split is for. An appointment
     * narrowed for registration stays in the member's calendar and carries no lock; one narrowed for
     * visibility is not handed over at all.
     */
    @Test
    @Order(78)
    void onlyVisibilityKeepsAnEventOutOfTheList() {
        var openToAll = openEvent("Everyone Sees This");
        var registerNarrowed = openEvent("Register Narrowed In List");
        eventRestrictionService.setRestrictions(registerNarrowed.id(), onlyType(StationUserType.GUARDIAN));
        var hidden = openEvent("Hidden From List");
        eventRestrictionService.setViewRestrictions(hidden.id(), onlyType(StationUserType.GUARDIAN));

        var visible = crudService.findByStationForMember(station.id(), member.id()).stream()
                .map(StationEvent::id)
                .toList();

        assertTrue(visible.contains(openToAll.id()));
        assertTrue(visible.contains(registerNarrowed.id()), "narrowing registration must not hide the appointment");
        assertFalse(visible.contains(hidden.id()));
    }

    /** The lock stands for visibility alone, so an appointment only closed to answers carries none. */
    @Test
    @Order(79)
    void theLockFollowsVisibilityOnly() {
        var registerNarrowed = openEvent("No Lock Here");
        eventRestrictionService.setRestrictions(registerNarrowed.id(), onlyType(StationUserType.MEMBER));
        var hidden = openEvent("Lock Here");
        eventRestrictionService.setViewRestrictions(hidden.id(), onlyType(StationUserType.MEMBER));

        assertFalse(crudService.findById(registerNarrowed.id()).orElseThrow().restricted());
        assertTrue(crudService.findById(hidden.id()).orElseThrow().restricted());
    }

    @Test
    @Order(77)
    void theTwoModesAreStoredApart() {
        var event = openEvent("Two Modes");
        eventRestrictionService.updateRestrictionMode(event.id(), RestrictionMode.OR);
        eventRestrictionService.updateViewRestrictionMode(event.id(), RestrictionMode.AND);

        assertEquals(
                RestrictionMode.OR,
                eventRestrictionService.findRestrictions(event.id()).mode());
        assertEquals(
                RestrictionMode.AND,
                eventRestrictionService.findViewRestrictions(event.id()).mode());
    }

    /** Whom the openings name for one event, or null where the event is not answered at all. */
    private static List<Integer> openingFor(StationEvent event, List<Integer> memberIds, Set<StationPermission> perms) {
        return eventRestrictionService.registrationOpenings(List.of(event), memberIds, perms).stream()
                .filter(opening -> opening.eventId() == event.id())
                .findFirst()
                .map(EventRegistrationOpening::memberIds)
                .orElse(null);
    }

    /** An appointment open to everybody is open to the reader, so they are offered to sign up. */
    @Test
    @Order(791)
    void openingsNameTheReaderWhereTheyMayRegister() {
        var event = openEvent("Opening For Everybody");

        assertEquals(
                List.of(member.id()), openingFor(event, List.of(member.id()), EnumSet.noneOf(StationPermission.class)));
    }

    /**
     * An appointment narrowed for registration to somebody else is still answered, with nobody in it.
     * Leaving it out read as open to all, and the reader was offered a sign-up the server refused.
     */
    @Test
    @Order(792)
    void openingsNameNobodyWhereTheReaderMayNotRegister() {
        var event = openEvent("Opening For Guardians Only");
        eventRestrictionService.setRestrictions(event.id(), onlyType(StationUserType.GUARDIAN));

        var none = EnumSet.noneOf(StationPermission.class);
        assertEquals(List.of(), openingFor(event, List.of(member.id()), none));
        assertFalse(eventRestrictionService.canRegister(event.id(), member.id(), none));
    }

    /** Whoever runs the appointments may register anybody, so the restriction does not narrow them. */
    @Test
    @Order(793)
    void openingsNameEverybodyForWhoeverRunsTheEvents() {
        var event = openEvent("Opening For A Manager");
        eventRestrictionService.setRestrictions(event.id(), onlyType(StationUserType.GUARDIAN));

        assertEquals(
                List.of(member.id()),
                openingFor(event, List.of(member.id()), EnumSet.of(StationPermission.EVENT_MANAGER)));
    }

    /** A household is answered member by member: only those the appointment is for are named. */
    @Test
    @Order(794)
    void openingsNameOnlyTheMembersOfAHouseholdItIsFor() {
        var guardianAccount = accountRepo.create("event-opening-guardian@test.com", "Opening", "Guardian");
        var guardian = stationMemberRepo.create(station.id(), guardianAccount.id());
        stationMemberRepo.setUserType(guardian.id(), StationUserType.GUARDIAN);
        try {
            var event = openEvent("Opening For One Of Two");
            eventRestrictionService.setRestrictions(event.id(), onlyType(StationUserType.GUARDIAN));

            assertEquals(
                    List.of(guardian.id()),
                    openingFor(event, List.of(member.id(), guardian.id()), EnumSet.noneOf(StationPermission.class)));
        } finally {
            accountRepo.delete(guardianAccount.id());
        }
    }

    /** An appointment the reader may not even see is not named, since that would show it exists. */
    @Test
    @Order(795)
    void openingsLeaveOutWhatTheReaderCannotSee() {
        var event = openEvent("Opening Hidden");
        eventRestrictionService.setViewRestrictions(event.id(), onlyType(StationUserType.GUARDIAN));

        assertNull(openingFor(event, List.of(member.id()), EnumSet.noneOf(StationPermission.class)));
    }

    @Test
    @Order(72)
    void isMemberEligibleNoRestrictions() {
        var start = Instant.now().plus(22, ChronoUnit.DAYS);
        var end = start.plus(2, ChronoUnit.HOURS);
        var event = crudService.create(
                station.id(),
                "Open Event",
                "desc",
                StationEvent.EventType.ONE_TIME,
                null,
                start,
                end,
                null,
                false,
                RegistrationDeadline.none(),
                false,
                categoryId,
                null,
                null,
                null);

        assertTrue(
                eventRestrictionService.canRegister(event.id(), member.id(), EnumSet.noneOf(StationPermission.class)));
    }

    @Test
    @Order(80)
    void findFieldDefaultsEmptyWhenNoneSet() {
        var start = Instant.now().plus(30, ChronoUnit.DAYS);
        var end = start.plus(2, ChronoUnit.HOURS);
        var event = crudService.create(
                station.id(),
                "Field Default Event",
                "desc",
                StationEvent.EventType.ONE_TIME,
                null,
                start,
                end,
                null,
                false,
                RegistrationDeadline.none(),
                false,
                categoryId,
                null,
                null,
                null);

        var found = fieldDefaultService.find(AppointmentOwner.EVENT, event.id());
        assertTrue(found.isEmpty());

        fieldDefaultService.set(AppointmentOwner.EVENT, event.id(), List.of());
        assertTrue(fieldDefaultService.find(AppointmentOwner.EVENT, event.id()).isEmpty());
    }

    /**
     * What an appointment fills a field of its attendance sheet with lands there as the answer, so
     * it is measured against that field: a choice has to be one the sheet offers.
     */
    @Test
    @Order(81)
    void aPrefilledValueTheSheetWouldRefuseIsRefused() {
        var sheet = attendanceRepo.createTemplate(station.id(), "Bogen mit Auswahl");
        attendanceRepo.createTemplateField(
                sheet.id(),
                "Wetter",
                FieldType.CHOICE,
                AttendanceFieldConfig.parse("{\"options\":[\"trocken\",\"nass\"]}"),
                0);
        int fieldId = attendanceRepo.findTemplateFields(sheet.id()).getFirst().id();

        var start = Instant.now().plus(31, ChronoUnit.DAYS);
        var event = crudService.create(
                station.id(),
                "Bogen-Termin",
                "",
                StationEvent.EventType.ONE_TIME,
                null,
                start,
                start.plus(2, ChronoUnit.HOURS),
                sheet.id(),
                false,
                RegistrationDeadline.none(),
                false,
                categoryId,
                null,
                null,
                null);

        assertThrows(
                RefusalResponse.class,
                () -> fieldDefaultService.set(
                        AppointmentOwner.EVENT,
                        event.id(),
                        List.of(new EventFieldDefault(event.id(), fieldId, "VALUE", "Schnee"))));

        fieldDefaultService.set(
                AppointmentOwner.EVENT,
                event.id(),
                List.of(new EventFieldDefault(event.id(), fieldId, "VALUE", "nass")));
        assertEquals(
                "nass",
                fieldDefaultService
                        .find(AppointmentOwner.EVENT, event.id())
                        .getFirst()
                        .value());

        attendanceRepo.archiveTemplate(sheet.id());
    }

    @Test
    @Order(81)
    void resolveFieldDefaultsEmptyWhenNoDefaults() {
        var start = Instant.now().plus(31, ChronoUnit.DAYS);
        var end = start.plus(2, ChronoUnit.HOURS);
        var event = crudService.create(
                station.id(),
                "Resolve Event No Defaults",
                "Desc",
                StationEvent.EventType.ONE_TIME,
                null,
                start,
                end,
                null,
                false,
                RegistrationDeadline.none(),
                false,
                categoryId,
                null,
                null,
                null);

        var resolved = fieldDefaultService.resolve(event.id());
        assertTrue(resolved.isEmpty());
    }

    @Test
    @Order(82)
    void resolveFieldDefaultsForMissingEvent() {
        var resolved = fieldDefaultService.resolve(999999);
        assertTrue(resolved.isEmpty());
    }

    @Test
    @Order(90)
    void findByStationForMember() {
        var events = crudService.findByStationForMember(station.id(), member.id());
        assertNotNull(events);
    }

    @Test
    @Order(91)
    void autoAcceptRegistration() {
        var start = Instant.now().plus(40, ChronoUnit.DAYS);
        var end = start.plus(2, ChronoUnit.HOURS);
        var event = crudService.create(
                station.id(),
                "AutoAccept Event",
                "desc",
                StationEvent.EventType.ONE_TIME,
                null,
                start,
                end,
                null,
                true,
                RegistrationDeadline.none(),
                false,
                categoryId,
                null,
                null,
                null);

        var reg = registrationService.register(event.id(), member.id(), LocalDate.of(2027, 1, 1), true, null);
        assertEquals(RegistrationStatus.ACCEPTED, reg.status());
    }

    @Test
    @Order(92)
    void findNotAttendingMemberIds() {
        var start = Instant.now().plus(41, ChronoUnit.DAYS);
        var end = start.plus(2, ChronoUnit.HOURS);
        var event = crudService.create(
                station.id(),
                "Declined IDs Event",
                "desc",
                StationEvent.EventType.ONE_TIME,
                null,
                start,
                end,
                null,
                true,
                RegistrationDeadline.none(),
                false,
                categoryId,
                null,
                null,
                null);

        LocalDate date = LocalDate.of(2027, 2, 1);
        registrationService.decline(event.id(), member.id(), date, null);
        var declined = registrationService.findNotAttendingMemberIds(event.id(), date);
        assertTrue(declined.contains(member.id()));
    }

    @Test
    @Order(93)
    void findRegistrationStats() {
        var stats = registrationService.findStatsByEvent(0, null, 6);
        assertNotNull(stats);
    }

    @Test
    @Order(110)
    void findFilteredNoFilters() {
        var start = Instant.now().plus(110, ChronoUnit.DAYS);
        var end = start.plus(2, ChronoUnit.HOURS);
        var event = crudService.create(
                station.id(),
                "Filtered Event",
                "desc",
                StationEvent.EventType.ONE_TIME,
                null,
                start,
                end,
                null,
                false,
                RegistrationDeadline.none(),
                false,
                categoryId,
                null,
                null,
                null);

        var results = crudService.findFiltered(station.id(), null, null, null);
        assertTrue(results.stream().anyMatch(e -> e.id() == event.id()));
    }

    @Test
    @Order(111)
    void findFilteredByCategory() {
        var results = crudService.findFiltered(station.id(), null, categoryId, null);
        assertNotNull(results);
        assertTrue(results.stream().allMatch(e -> e.categoryId() != null && e.categoryId() == categoryId));
    }

    @Test
    @Order(112)
    void findFilteredByMember() {
        var results = crudService.findFiltered(station.id(), member.id(), null, null);
        assertNotNull(results);
    }

    @Test
    @Order(113)
    void findFilteredByRequiresRegistration() {
        var results = crudService.findFiltered(station.id(), null, null, false);
        assertNotNull(results);
        assertTrue(results.stream().noneMatch(StationEvent::requiresRegistration));
    }

    @Test
    @Order(114)
    void findFilteredAllParams() {
        var results = crudService.findFiltered(station.id(), member.id(), categoryId, false);
        assertNotNull(results);
    }

    @Test
    @Order(120)
    void findUpcomingOccurrencesOneTime() {
        var futureDate = stationToday().plusDays(5);
        var start = futureDate.atStartOfDay(stationZone()).toInstant();
        var end = start.plus(2, ChronoUnit.HOURS);

        var event = crudService.create(
                station.id(),
                "Upcoming OneTime",
                "desc",
                StationEvent.EventType.ONE_TIME,
                null,
                start,
                end,
                null,
                false,
                RegistrationDeadline.none(),
                false,
                categoryId,
                null,
                null,
                null);

        var occurrences = occurrenceService.findUpcomingOccurrences(station.id(), null, page(100, 0));
        assertTrue(occurrences.stream().anyMatch(o -> o.event().id() == event.id()));
    }

    /**
     * Recurs on today's weekday, so the first occurrence falls today, before any break an earlier test
     * created.
     */
    @Test
    @Order(121)
    void findUpcomingOccurrencesRecurring() {
        var start = Instant.now().plus(1, ChronoUnit.DAYS);
        var end = start.plus(2, ChronoUnit.HOURS);
        int dow = stationToday().getDayOfWeek().getValue();

        var event = crudService.create(
                station.id(),
                "Upcoming Recurring",
                "desc",
                StationEvent.EventType.RECURRING,
                dow,
                start,
                end,
                null,
                false,
                RegistrationDeadline.none(),
                false,
                categoryId,
                null,
                null,
                null);

        var occurrences = occurrenceService.findUpcomingOccurrences(station.id(), null, page(100, 0));
        assertTrue(occurrences.stream().anyMatch(o -> o.event().id() == event.id()));
    }

    @Test
    @Order(122)
    void findUpcomingOccurrencesWithPagination() {
        var occurrences = occurrenceService.findUpcomingOccurrences(station.id(), null, page(2, 0));
        assertTrue(occurrences.size() <= 2);
    }

    /**
     * An appointment that comes round rarely still reaches the list.
     *
     * <p>The list used to expand a fixed four weeks and slice what came out, so a yearly appointment
     * eleven months away had no date inside the window and was simply absent, while the calendar
     * showed it the moment somebody paged forward to its month. The walk asks day by day instead and
     * stops when the page is full, so how far ahead the date lies no longer decides whether it
     * exists.
     */
    @Test
    @Order(122)
    void findUpcomingOccurrencesReachesARareAppointment() {
        var farAhead = Instant.now().plus(200, ChronoUnit.DAYS);
        var yearly = crudService.create(
                station.id(),
                "Jahreshauptversammlung",
                "desc",
                StationEvent.EventType.YEARLY,
                null,
                farAhead,
                farAhead.plus(2, ChronoUnit.HOURS),
                null,
                false,
                RegistrationDeadline.none(),
                false,
                null,
                null,
                null,
                null);
        try {
            var occurrences = occurrenceService.findUpcomingOccurrences(station.id(), null, page(1000, 0));
            assertTrue(
                    occurrences.stream().anyMatch(o -> o.event().id() == yearly.id()),
                    "an appointment two hundred days out is still upcoming");
        } finally {
            crudService.delete(yearly.id());
        }
    }

    /**
     * Compared by content rather than by size: the list has no fixed end in time, so a page past the first is
     * full again.
     */
    @Test
    @Order(123)
    void findUpcomingOccurrencesWithOffset() {
        var all = occurrenceService.findUpcomingOccurrences(station.id(), null, page(100, 0));
        if (all.size() > 1) {
            var offsetResults = occurrenceService.findUpcomingOccurrences(station.id(), null, page(all.size() - 1, 1));
            assertEquals(all.subList(1, all.size()), offsetResults);
        }
    }

    @Test
    @Order(124)
    void findUpcomingOccurrencesWithFilters() {
        var occurrences = occurrenceService.findUpcomingOccurrences(
                station.id(),
                List.of(member.id()),
                new OccurrenceQuery(categoryId, false, false, null, null, null, 100, 0));
        assertNotNull(occurrences);
    }

    @Test
    @Order(125)
    void findUpcomingOccurrencesMonthlyFirst() {
        var start = Instant.now().plus(1, ChronoUnit.DAYS);
        var end = start.plus(2, ChronoUnit.HOURS);
        int dow = stationToday().plusDays(1).getDayOfWeek().getValue();

        var event = crudService.create(
                station.id(),
                "Monthly First Event",
                "desc",
                StationEvent.EventType.MONTHLY_FIRST,
                dow,
                start,
                end,
                null,
                false,
                RegistrationDeadline.none(),
                false,
                categoryId,
                null,
                null,
                null);

        var occurrences = occurrenceService.findUpcomingOccurrences(station.id(), null, page(100, 0));
        assertNotNull(occurrences);
    }

    @Test
    @Order(126)
    void findUpcomingOccurrencesQuarterly() {
        var start = Instant.now().plus(1, ChronoUnit.DAYS);
        var end = start.plus(2, ChronoUnit.HOURS);
        int dow = stationToday().plusDays(1).getDayOfWeek().getValue();

        var event = crudService.create(
                station.id(),
                "Quarterly Event",
                "desc",
                StationEvent.EventType.QUARTERLY,
                dow,
                start,
                end,
                null,
                false,
                RegistrationDeadline.none(),
                false,
                categoryId,
                null,
                null,
                null);

        var occurrences = occurrenceService.findUpcomingOccurrences(station.id(), null, page(100, 0));
        assertNotNull(occurrences);
    }

    /**
     * Asked for open registrations only, the list leaves out appointments whose deadline has passed and
     * the dates of a series that already closed, and keeps everything a member can still sign up for.
     */
    @Test
    @Order(126)
    void findUpcomingOccurrencesWithOpenRegistrationOnly() {
        LocalDate inAWeek = stationToday().plusDays(7);
        Instant start = inAWeek.atTime(18, 0).atZone(stationZone()).toInstant();
        Instant end = start.plus(2, ChronoUnit.HOURS);
        Instant yesterday = Instant.now().minus(1, ChronoUnit.DAYS);
        Instant tomorrow = Instant.now().plus(1, ChronoUnit.DAYS);

        var closed = crudService.create(
                station.id(),
                "Closed Signup",
                null,
                StationEvent.EventType.ONE_TIME,
                null,
                start,
                end,
                null,
                true,
                RegistrationDeadline.fixed(yesterday),
                false,
                null,
                null,
                null,
                null);
        var open = crudService.create(
                station.id(),
                "Open Signup",
                null,
                StationEvent.EventType.ONE_TIME,
                null,
                start,
                end,
                null,
                true,
                RegistrationDeadline.fixed(tomorrow),
                false,
                null,
                null,
                null,
                null);
        var noSignup = crudService.create(
                station.id(),
                "No Signup",
                null,
                StationEvent.EventType.ONE_TIME,
                null,
                start,
                end,
                null,
                false,
                RegistrationDeadline.none(),
                false,
                null,
                null,
                null,
                null);
        LocalDate seriesStart = stationToday().plusDays(1);
        var series = crudService.create(
                station.id(),
                "Weekly Signup",
                null,
                StationEvent.EventType.RECURRING,
                seriesStart.getDayOfWeek().getValue(),
                seriesStart.atTime(18, 0).atZone(stationZone()).toInstant(),
                seriesStart.atTime(20, 0).atZone(stationZone()).toInstant(),
                null,
                true,
                RegistrationDeadline.relative(4320, RegistrationDeadline.DeadlineAnchor.MIDNIGHT),
                false,
                null,
                null,
                null,
                null);
        try {
            var query = new OccurrenceQuery(null, null, true, null, null, null, 500, 0);
            var found = occurrenceService.findUpcomingOccurrences(station.id(), null, query);
            var ids = found.stream().map(o -> o.event().id()).collect(Collectors.toSet());
            var seriesDates = found.stream()
                    .filter(o -> o.event().id() == series.id())
                    .map(UpcomingEventOccurrence::date)
                    .toList();

            assertTrue(ids.contains(open.id()));
            assertFalse(ids.contains(closed.id()));
            assertFalse(ids.contains(noSignup.id()));
            assertFalse(seriesDates.contains(seriesStart));
            assertTrue(seriesDates.contains(seriesStart.plusWeeks(1)));
        } finally {
            crudService.delete(closed.id());
            crudService.delete(open.id());
            crudService.delete(noSignup.id());
            crudService.delete(series.id());
        }
    }

    /**
     * Asked to, the upcoming list leaves out a date of today that has already begun and keeps the
     * ones still ahead. Unasked it keeps both, since today's running drill is still on today's list.
     */
    @Test
    @Order(127)
    void upcomingLeavesOutWhatHasBegunWhenAsked() {
        var today = stationToday();
        var running = oneTime("Begun Already", today.atStartOfDay(stationZone()).toInstant());
        var later = oneTime(
                "Still Ahead",
                today.plusDays(1).atTime(18, 0).atZone(stationZone()).toInstant());
        var weekly = crudService.create(
                station.id(),
                "Weekly Begun Today",
                null,
                StationEvent.EventType.RECURRING,
                today.getDayOfWeek().getValue(),
                today.atStartOfDay(stationZone()).toInstant(),
                today.atStartOfDay(stationZone()).toInstant().plus(2, ChronoUnit.HOURS),
                null,
                false,
                RegistrationDeadline.none(),
                false,
                null,
                null,
                null,
                null);
        try {
            var notBegun = new OccurrenceQuery(null, null, false, null, null, null, 500, 0, true);
            var ahead = occurrenceService.findUpcomingOccurrences(station.id(), null, notBegun).stream()
                    .map(o -> o.event().id())
                    .collect(Collectors.toSet());
            var all = occurrenceService.findUpcomingOccurrences(station.id(), null, page(500, 0)).stream()
                    .map(o -> o.event().id())
                    .collect(Collectors.toSet());

            assertFalse(ahead.contains(running.id()), "what has begun is left out");
            assertTrue(ahead.contains(later.id()), "what is ahead stays");
            assertTrue(all.contains(running.id()), "unasked, today keeps what is running");
            assertEquals(today.plusWeeks(1), firstDateOf(weekly, notBegun), "a series moves on to its next week");
            assertEquals(today, firstDateOf(weekly, page(500, 0)), "unasked, the series keeps today");
        } finally {
            crudService.delete(weekly.id());
            crudService.delete(running.id());
            crudService.delete(later.id());
        }
    }

    private LocalDate firstDateOf(StationEvent event, OccurrenceQuery query) {
        return occurrenceService.findUpcomingOccurrences(station.id(), null, query).stream()
                .filter(o -> o.event().id() == event.id())
                .map(UpcomingEventOccurrence::date)
                .findFirst()
                .orElseThrow();
    }

    private StationEvent oneTime(String name, Instant start) {
        return crudService.create(
                station.id(),
                name,
                null,
                StationEvent.EventType.ONE_TIME,
                null,
                start,
                start.plus(2, ChronoUnit.HOURS),
                null,
                false,
                RegistrationDeadline.none(),
                false,
                null,
                null,
                null,
                null);
    }

    @Test
    @Order(127)
    void findUpcomingOccurrencesYearly() {
        var futureDate = stationToday().plusDays(10);
        var start = futureDate.atStartOfDay(stationZone()).toInstant();
        var end = start.plus(2, ChronoUnit.HOURS);
        int dow = futureDate.getDayOfWeek().getValue();

        var event = crudService.create(
                station.id(),
                "Yearly Event",
                "desc",
                StationEvent.EventType.YEARLY,
                dow,
                start,
                end,
                null,
                false,
                RegistrationDeadline.none(),
                false,
                categoryId,
                null,
                null,
                null);

        var occurrences = occurrenceService.findUpcomingOccurrences(station.id(), null, page(100, 0));
        assertNotNull(occurrences);
    }

    /**
     * The breaks are removed whatever happens: one left behind covers today, and every later test asking what
     * is on today would fail for this test's reason.
     */
    @Test
    @Order(128)
    void findUpcomingOccurrencesDuringBreak() {
        var breakStart = stationToday();
        var breakEnd = breakStart.plusDays(28);
        var brk = breakService.create(station.id(), "Test Break", breakStart, breakEnd);

        var breakStation = stationRepo.create("BreakStation");
        var breakBreak = breakService.create(breakStation.id(), "Full Break", breakStart, breakEnd);

        try {
            var start = Instant.now().plus(1, ChronoUnit.DAYS);
            var end = start.plus(2, ChronoUnit.HOURS);
            int dow = stationToday().plusDays(1).getDayOfWeek().getValue();

            crudService.create(
                    breakStation.id(),
                    "Break Recurring",
                    "desc",
                    StationEvent.EventType.RECURRING,
                    dow,
                    start,
                    end,
                    null,
                    false,
                    RegistrationDeadline.none(),
                    false,
                    null,
                    null,
                    null,
                    null);

            var occurrences = occurrenceService.findUpcomingOccurrences(breakStation.id(), null, page(100, 0));
            var itsDates = occurrences.stream()
                    .filter(o -> o.event().name().equals("Break Recurring"))
                    .map(UpcomingEventOccurrence::date)
                    .toList();

            assertTrue(
                    itsDates.stream().noneMatch(on -> !on.isBefore(breakStart) && !on.isAfter(breakEnd)),
                    "a break silences every date it covers");
            assertFalse(itsDates.isEmpty(), "and the appointment comes back on the far side of it");
        } finally {
            breakService.delete(brk.id());
            breakService.delete(breakBreak.id());
            stationRepo.delete(breakStation.id());
        }
    }

    /**
     * The list answers "what is coming up", so it reads from the nearest date to the furthest, and
     * within one date from the earliest hour. It runs on a station of its own because the order is
     * the whole assertion, and every other event of the shared station would stand in it.
     */
    @Test
    @Order(1290)
    void upcomingOccurrencesReadFromTheNearestToTheFurthest() {
        var sortStation = stationRepo.create("SortStation");
        var day = stationToday().plusDays(9);

        int evening = oneTimeAt(sortStation.id(), "Abends", day.atTime(19, 0)).id();
        int nextMorning = oneTimeAt(
                        sortStation.id(), "Tags darauf", day.plusDays(1).atTime(9, 0))
                .id();
        int morning = oneTimeAt(sortStation.id(), "Morgens", day.atTime(8, 0)).id();

        var order = occurrenceService.findUpcomingOccurrences(sortStation.id(), null, page(100, 0)).stream()
                .map(occurrence -> occurrence.event().id())
                .toList();

        assertEquals(List.of(morning, evening, nextMorning), order, "nearest date first, and one date by the clock");
        stationRepo.delete(sortStation.id());
    }

    private static StationEvent oneTimeAt(int stationId, String name, LocalDateTime at) {
        var zone = StationFormat.timezoneOf(stationRepo.findById(stationId).orElse(null));
        var start = at.atZone(zone).toInstant();
        return crudService.create(
                stationId,
                name,
                "desc",
                StationEvent.EventType.ONE_TIME,
                null,
                start,
                start.plus(2, ChronoUnit.HOURS),
                null,
                false,
                RegistrationDeadline.none(),
                false,
                null,
                null,
                null,
                null);
    }

    /**
     * A weekly appointment written on a day that has gone by, which is the shape every walk back is
     * tested with. It falls on the weekday of the day it was written, so a day counted in whole weeks
     * from it is one of its dates.
     */
    private static StationEvent weeklyWrittenOn(int stationId, String name, LocalDate written) {
        var zone = StationFormat.timezoneOf(stationRepo.findById(stationId).orElse(null));
        var start = written.atTime(18, 0).atZone(zone).toInstant();
        return crudService.create(
                stationId,
                name,
                "desc",
                StationEvent.EventType.RECURRING,
                written.getDayOfWeek().getValue(),
                start,
                start.plus(2, ChronoUnit.HOURS),
                null,
                false,
                RegistrationDeadline.none(),
                false,
                null,
                null,
                null,
                null);
    }

    /**
     * The walk back holds what has happened and nothing that has not, which is the whole of what
     * "before today" means for a one-off appointment.
     */
    @Test
    @Order(1291)
    void pastOccurrencesHoldYesterdayAndNotTomorrow() {
        var walkStation = stationRepo.create("WalkBackStation");
        try {
            var today = todayAt(walkStation.id());
            int yesterday = oneTimeAt(
                            walkStation.id(), "Gestern", today.minusDays(1).atTime(10, 0))
                    .id();
            int tomorrow = oneTimeAt(
                            walkStation.id(), "Morgen", today.plusDays(1).atTime(10, 0))
                    .id();

            var found = occurrenceService.findPastOccurrences(walkStation.id(), null, page(100, 0));
            var ids = found.stream().map(o -> o.event().id()).toList();

            assertTrue(ids.contains(yesterday), "yesterday has happened");
            assertFalse(ids.contains(tomorrow), "tomorrow has not");
            assertEquals(today.minusDays(1), found.getFirst().date());
        } finally {
            stationRepo.delete(walkStation.id());
        }
    }

    /**
     * A series gives one date a week going back and stops on the day it was written.
     *
     * <p>Nothing in a recurrence rule shows when it started, so a weekly appointment answers for its
     * weekday on every date there has ever been. Going forward that never shows. Going back, without
     * the floor, it would hand out a drill every week since the epoch.
     */
    @Test
    @Order(1292)
    void pastOccurrencesOfAWeeklyAppointmentStopWhereItWasWritten() {
        var walkStation = stationRepo.create("WalkBackWeeklyStation");
        try {
            var today = todayAt(walkStation.id());
            var written = today.minusWeeks(5);
            weeklyWrittenOn(walkStation.id(), "Wöchentliche Übung", written);

            var dates = occurrenceService.findPastOccurrences(walkStation.id(), null, page(100, 0)).stream()
                    .map(UpcomingEventOccurrence::date)
                    .toList();

            assertEquals(
                    List.of(
                            today.minusWeeks(1),
                            today.minusWeeks(2),
                            today.minusWeeks(3),
                            today.minusWeeks(4),
                            written),
                    dates,
                    "one date a week going back, newest first, and nothing before it existed");
        } finally {
            stationRepo.delete(walkStation.id());
        }
    }

    /** A break removes a date going back exactly as it removes one going forward. */
    @Test
    @Order(1293)
    void aBreakRemovesADateGoingBack() {
        var walkStation = stationRepo.create("WalkBackBreakStation");
        try {
            var today = todayAt(walkStation.id());
            var written = today.minusWeeks(4);
            weeklyWrittenOn(walkStation.id(), "Übung mit Pause", written);
            var silenced = today.minusWeeks(2);
            breakService.create(walkStation.id(), "Ferien", silenced, silenced);

            var dates = occurrenceService.findPastOccurrences(walkStation.id(), null, page(100, 0)).stream()
                    .map(UpcomingEventOccurrence::date)
                    .toList();

            assertEquals(
                    List.of(today.minusWeeks(1), today.minusWeeks(3), written),
                    dates,
                    "the covered date is gone and the ones around it stand");
        } finally {
            stationRepo.delete(walkStation.id());
        }
    }

    /** A page of ten is ten, and the next page carries on where it stopped. */
    @Test
    @Order(1294)
    void aPageOfTenPastOccurrencesIsTen() {
        var walkStation = stationRepo.create("WalkBackPageStation");
        try {
            var today = todayAt(walkStation.id());
            weeklyWrittenOn(walkStation.id(), "Lange Reihe", today.minusWeeks(20));

            var first = occurrenceService.findPastOccurrences(walkStation.id(), null, page(10, 0));
            var second = occurrenceService.findPastOccurrences(walkStation.id(), null, page(10, 10));

            assertEquals(10, first.size());
            assertEquals(today.minusWeeks(1), first.getFirst().date());
            assertEquals(today.minusWeeks(10), first.getLast().date());
            assertEquals(today.minusWeeks(11), second.getFirst().date());
        } finally {
            stationRepo.delete(walkStation.id());
        }
    }

    /**
     * The two readings of "past", which are not the same reading and are both needed.
     *
     * <p>A list of occurrences answers about dates: a weekly drill has one behind it for every week
     * it has run. A list of appointments answers about the appointment: that same drill is current,
     * because it comes round again. Reading either question with the other one's answer is the way
     * this goes wrong, so both are asked here on the same day about the same appointment.
     */
    @Test
    @Order(1295)
    void aRepeatingAppointmentIsCurrentOnTheDayItFillsThePast() {
        var walkStation = stationRepo.create("TwoReadingsStation");
        try {
            var today = todayAt(walkStation.id());
            var drill = weeklyWrittenOn(walkStation.id(), "Wöchentlicher Dienst", today.minusWeeks(10));

            var behindIt = occurrenceService.findPastOccurrences(walkStation.id(), null, page(100, 0));
            var current = occurrenceService.findEventsPage(walkStation.id(), null, eventPage(EventState.CURRENT, null));
            var past = occurrenceService.findEventsPage(walkStation.id(), null, eventPage(EventState.PAST, null));

            assertEquals(10, behindIt.size(), "ten occurrences have gone by");
            assertEquals(
                    List.of(drill.id()),
                    current.stream().map(d -> d.event().id()).toList(),
                    "and the appointment is current, because it comes round again");
            assertEquals(today, current.getFirst().nextDate(), "placed on the date it next falls on");
            assertEquals(
                    today.minusWeeks(1),
                    current.getFirst().previousDate(),
                    "and still saying when it last ran, which is not what orders this list");
            assertTrue(past.isEmpty(), "an appointment that still comes round is never past");
        } finally {
            stationRepo.delete(walkStation.id());
        }
    }

    /**
     * A page of appointments splits by what still comes round and by kind, and each half is ordered
     * from the date nearest to now outwards.
     */
    @Test
    @Order(1296)
    void thePagedListSplitsByWhatStillComesRoundAndByKind() {
        var pageStation = stationRepo.create("PagedEventsStation");
        try {
            var today = todayAt(pageStation.id());
            int ran = oneTimeAt(pageStation.id(), "Gelaufen", today.minusDays(3).atTime(10, 0))
                    .id();
            int coming = oneTimeAt(
                            pageStation.id(), "Kommt noch", today.plusDays(3).atTime(10, 0))
                    .id();
            int drill = weeklyWrittenOn(pageStation.id(), "Dienstabend", today.minusWeeks(3))
                    .id();

            var current = occurrenceService.findEventsPage(pageStation.id(), null, eventPage(EventState.CURRENT, null));
            var past = occurrenceService.findEventsPage(pageStation.id(), null, eventPage(EventState.PAST, null));
            var oneTimeOnly = occurrenceService.findEventsPage(
                    pageStation.id(), null, eventPage(EventState.CURRENT, EventKind.ONE_TIME));
            var repeatingOnly = occurrenceService.findEventsPage(
                    pageStation.id(), null, eventPage(EventState.CURRENT, EventKind.REPEATING));

            assertEquals(
                    List.of(drill, coming),
                    current.stream().map(d -> d.event().id()).toList(),
                    "soonest first, which puts today's series before an appointment three days out");
            assertEquals(List.of(ran), past.stream().map(d -> d.event().id()).toList());
            assertNull(past.getFirst().nextDate(), "a past appointment has no next date");
            assertEquals(today.minusDays(3), past.getFirst().previousDate(), "and says when it did run");
            assertEquals(
                    List.of(coming),
                    oneTimeOnly.stream().map(d -> d.event().id()).toList());
            assertEquals(today.plusDays(3), oneTimeOnly.getFirst().nextDate());
            assertNull(oneTimeOnly.getFirst().previousDate(), "something that has not happened has no date behind it");
            assertEquals(
                    List.of(drill),
                    repeatingOnly.stream().map(d -> d.event().id()).toList());
            assertEquals(today.minusWeeks(1), repeatingOnly.getFirst().previousDate());
        } finally {
            stationRepo.delete(pageStation.id());
        }
    }

    /** The next date is the first one from today on, and nothing at all where there is none. */
    @Test
    @Order(1297)
    void theNextDateIsTheFirstOneFromTodayOn() {
        var nextStation = stationRepo.create("NextDateStation");
        try {
            var today = todayAt(nextStation.id());
            var coming =
                    oneTimeAt(nextStation.id(), "Steht an", today.plusDays(4).atTime(9, 0));
            var gone = oneTimeAt(nextStation.id(), "Vorbei", today.minusDays(4).atTime(9, 0));

            assertEquals(today.plusDays(4), occurrenceCalendar.next(coming).orElse(null));
            assertTrue(occurrenceCalendar.next(gone).isEmpty());
        } finally {
            stationRepo.delete(nextStation.id());
        }
    }

    /** A window of days narrows both walks, each from its own end. */
    @Test
    @Order(1298)
    void theWindowNarrowsBothWalks() {
        var windowStation = stationRepo.create("WindowStation");
        try {
            var today = todayAt(windowStation.id());
            weeklyWrittenOn(windowStation.id(), "Reihe", today.minusWeeks(6));

            var upcoming = occurrenceService.findUpcomingOccurrences(
                    windowStation.id(), null, window(today.plusWeeks(2), today.plusWeeks(3)));
            var past = occurrenceService.findPastOccurrences(
                    windowStation.id(), null, window(today.minusWeeks(3), today.minusWeeks(2)));

            assertEquals(
                    List.of(today.plusWeeks(2), today.plusWeeks(3)),
                    upcoming.stream().map(UpcomingEventOccurrence::date).toList());
            assertEquals(
                    List.of(today.minusWeeks(2), today.minusWeeks(3)),
                    past.stream().map(UpcomingEventOccurrence::date).toList());

            var onItsDate = occurrenceService.findEventsPage(
                    windowStation.id(), null, new EventPageQuery(EventState.CURRENT, null, window(today, today)));
            var besideIt = occurrenceService.findEventsPage(
                    windowStation.id(),
                    null,
                    new EventPageQuery(EventState.CURRENT, null, window(today.plusDays(1), today.plusDays(2))));

            assertEquals(1, onItsDate.size(), "a page of appointments is windowed by the date it is ordered by");
            assertTrue(besideIt.isEmpty(), "and an appointment whose next date lies outside it is left out");
        } finally {
            stationRepo.delete(windowStation.id());
        }
    }

    /**
     * A series whose dates are exhausted is past, and past appointments read newest first by the
     * date each of them last fell on.
     */
    @Test
    @Order(1299)
    void pastAppointmentsReadByTheDateTheyLastFellOn() {
        var endedStation = stationRepo.create("EndedSeriesStation");
        try {
            var today = todayAt(endedStation.id());
            var older = weeklyWrittenOn(endedStation.id(), "Alte Reihe", today.minusWeeks(12));
            crudService.setRepeatEnd(older.id(), today.minusWeeks(8), null);
            var newer = weeklyWrittenOn(endedStation.id(), "Neuere Reihe", today.minusWeeks(10));
            crudService.setRepeatEnd(newer.id(), today.minusWeeks(3), null);

            var past = occurrenceService.findEventsPage(
                    endedStation.id(), null, eventPage(EventState.PAST, EventKind.REPEATING));

            assertEquals(
                    List.of(newer.id(), older.id()),
                    past.stream().map(d -> d.event().id()).toList(),
                    "the one that ran most recently first");
            assertNull(past.getFirst().nextDate(), "a series with its dates behind it has none left");
            assertEquals(
                    today.minusWeeks(3),
                    past.getFirst().previousDate(),
                    "and the list shows the date it is ordered by");
        } finally {
            stationRepo.delete(endedStation.id());
        }
    }

    /**
     * Appointments on the same day of the paged list read by the time they begin, the earliest first, however they were
     * written; the past list reads the latest first, as it reads its days.
     */
    @Test
    @Order(1299)
    void appointmentsOnOneDayReadByTheTimeTheyBegin() {
        var dayStation = stationRepo.create("SameDayOrderStation");
        try {
            var day = todayAt(dayStation.id()).plusDays(8);
            var evening = oneTimeAt(dayStation.id(), "Jahresabschluss", day.atTime(17, 30));
            var afternoon = oneTimeAt(dayStation.id(), "Weihnachtsbasar", day.atTime(14, 30));

            var current = occurrenceService.findEventsPage(
                    dayStation.id(), null, eventPage(EventState.CURRENT, EventKind.ONE_TIME));
            assertEquals(
                    List.of(afternoon.id(), evening.id()),
                    current.stream().map(d -> d.event().id()).toList(),
                    "the afternoon comes before the evening");

            var pastDay = todayAt(dayStation.id()).minusDays(8);
            var pastEvening = oneTimeAt(dayStation.id(), "Alter Abend", pastDay.atTime(17, 30));
            var pastAfternoon = oneTimeAt(dayStation.id(), "Alter Nachmittag", pastDay.atTime(14, 30));
            var past = occurrenceService.findEventsPage(
                    dayStation.id(), null, eventPage(EventState.PAST, EventKind.ONE_TIME));
            assertEquals(
                    List.of(pastEvening.id(), pastAfternoon.id()),
                    past.stream().map(d -> d.event().id()).toList(),
                    "the past reads the latest first");
        } finally {
            stationRepo.delete(dayStation.id());
        }
    }

    /** A search on the past searches the past, and not everything the station has ever written. */
    @Test
    @Order(1300)
    void searchNarrowsATabWithoutReachingOutOfIt() {
        var searchStation = stationRepo.create("PastSearchStation");
        try {
            var today = todayAt(searchStation.id());
            int wanted = oneTimeAt(
                            searchStation.id(), "Zeltlager", today.minusDays(2).atTime(10, 0))
                    .id();
            oneTimeAt(searchStation.id(), "Dienstabend", today.minusDays(2).atTime(12, 0));
            oneTimeAt(
                    searchStation.id(),
                    "Zeltlager Vorbereitung",
                    today.plusDays(2).atTime(10, 0));

            var occurrences = occurrenceService.findPastOccurrences(searchStation.id(), null, searchPage("zeltlager"));
            var appointments = occurrenceService.findEventsPage(
                    searchStation.id(), null, new EventPageQuery(EventState.PAST, null, searchPage("zeltlager")));

            assertEquals(
                    List.of(wanted),
                    occurrences.stream().map(o -> o.event().id()).toList(),
                    "the one that matches and has happened");
            assertEquals(
                    List.of(wanted),
                    appointments.stream().map(d -> d.event().id()).toList());
        } finally {
            stationRepo.delete(searchStation.id());
        }
    }

    @Test
    @Order(129)
    void findUpcomingOccurrencesOneTimePastNotIncluded() {
        var pastDate = stationToday().minusDays(5);
        var start = pastDate.atStartOfDay(stationZone()).toInstant();
        var end = start.plus(2, ChronoUnit.HOURS);

        var event = crudService.create(
                station.id(),
                "Past OneTime",
                "desc",
                StationEvent.EventType.ONE_TIME,
                null,
                start,
                end,
                null,
                false,
                RegistrationDeadline.none(),
                false,
                categoryId,
                null,
                null,
                null);

        var occurrences = occurrenceService.findUpcomingOccurrences(station.id(), null, page(100, 0));
        assertTrue(occurrences.stream().noneMatch(o -> o.event().id() == event.id()));
    }

    /**
     * A confirmed place given back is kept and marked, because a station that gave somebody a place
     * needs to see that they gave it up.
     */
    @Test
    @Order(130)
    void withdrawAcceptedRegistration() {
        var start = Instant.now().plus(130, ChronoUnit.DAYS);
        var end = start.plus(2, ChronoUnit.HOURS);
        var event = crudService.create(
                station.id(),
                "Withdraw Accepted Event",
                "desc",
                StationEvent.EventType.ONE_TIME,
                null,
                start,
                end,
                null,
                true,
                RegistrationDeadline.none(),
                false,
                categoryId,
                null,
                null,
                null);

        var reg = registrationService.register(event.id(), member.id(), LocalDate.of(2027, 5, 1), true, null);
        assertEquals(RegistrationStatus.ACCEPTED, reg.status());

        assertTrue(registrationService.withdraw(reg.id()));
        assertEquals(
                RegistrationStatus.WITHDRAWN,
                registrationService.findById(reg.id()).orElseThrow().status());
    }

    @Test
    @Order(131)
    void withdrawNonExistentRegistration() {
        assertFalse(registrationService.withdraw(999999));
    }

    /**
     * Answering no is the same choice wherever it is made: a confirmed place is taken back, and one
     * that was never confirmed declines. The endpoint the member answers through used to make that
     * choice itself and always wrote a declination.
     */
    @Test
    @Order(131)
    void refusingPicksWithdrawnOnlyForAConfirmedPlace() {
        var start = Instant.now().plus(131, ChronoUnit.DAYS);
        var event = crudService.create(
                station.id(),
                "Refuse Event",
                "desc",
                StationEvent.EventType.ONE_TIME,
                null,
                start,
                start.plus(2, ChronoUnit.HOURS),
                null,
                true,
                RegistrationDeadline.none(),
                false,
                categoryId,
                null,
                null,
                null);

        var pending = registrationService.register(event.id(), member.id(), LocalDate.of(2027, 7, 1), false, null);
        assertTrue(registrationService.refuse(pending.id()));
        assertEquals(
                RegistrationStatus.DECLINED,
                registrationService.findById(pending.id()).orElseThrow().status());

        var accepted = registrationService.register(event.id(), member.id(), LocalDate.of(2027, 7, 2), true, null);
        assertTrue(registrationService.refuse(accepted.id()));
        assertEquals(
                RegistrationStatus.WITHDRAWN,
                registrationService.findById(accepted.id()).orElseThrow().status());
    }

    @Test
    @Order(131)
    void refusingANonExistentRegistration() {
        assertFalse(registrationService.refuse(999999));
    }

    /**
     * Saying no to a place that was already confirmed takes it back rather than declining it: only
     * somebody who was never accepted has an invitation left to decline.
     */
    @Test
    @Order(132)
    void declineWithExistingAcceptedRegistration() {
        var start = Instant.now().plus(132, ChronoUnit.DAYS);
        var end = start.plus(2, ChronoUnit.HOURS);
        var event = crudService.create(
                station.id(),
                "Decline Accepted Event",
                "desc",
                StationEvent.EventType.ONE_TIME,
                null,
                start,
                end,
                null,
                true,
                RegistrationDeadline.none(),
                false,
                categoryId,
                null,
                null,
                null);

        LocalDate date = LocalDate.of(2027, 6, 1);
        registrationService.register(event.id(), member.id(), date, true, null);

        var result = registrationService.decline(event.id(), member.id(), date, null);
        assertNotNull(result);
        assertEquals(RegistrationStatus.WITHDRAWN, result.status());
    }

    @Test
    @Order(133)
    void declineWithNoExistingRegistration() {
        var start = Instant.now().plus(133, ChronoUnit.DAYS);
        var end = start.plus(2, ChronoUnit.HOURS);
        var event = crudService.create(
                station.id(),
                "Decline No Prior Event",
                "desc",
                StationEvent.EventType.ONE_TIME,
                null,
                start,
                end,
                null,
                true,
                RegistrationDeadline.none(),
                false,
                categoryId,
                null,
                null,
                null);

        var result = registrationService.decline(event.id(), member.id(), LocalDate.of(2027, 7, 1), null);
        assertNotNull(result);
        assertEquals(RegistrationStatus.DECLINED, result.status());
    }

    @Test
    @Order(140)
    void resolveFieldDefaultsWithEventStartTime() {
        var template = attendanceRepo.createTemplate(station.id(), "StartTimeTemplate");
        attendanceRepo.createTemplateField(
                template.id(), "StartField", FieldType.TEXT, AttendanceFieldConfig.parse("{}"), 0);
        var fields = attendanceRepo.findTemplateFields(template.id());
        int fieldId = fields.getFirst().id();

        var start = Instant.now().plus(140, ChronoUnit.DAYS);
        var end = start.plus(2, ChronoUnit.HOURS);
        var event = crudService.create(
                station.id(),
                "Start Time Event",
                "desc",
                StationEvent.EventType.ONE_TIME,
                null,
                start,
                end,
                null,
                false,
                RegistrationDeadline.none(),
                false,
                categoryId,
                null,
                null,
                null);

        fieldDefaultService.set(
                AppointmentOwner.EVENT,
                event.id(),
                List.of(new EventFieldDefault(event.id(), fieldId, "EVENT_START_TIME", null)));

        var resolved = fieldDefaultService.resolve(event.id());
        assertNotNull(resolved.get(fieldId));
        assertTrue(resolved.get(fieldId).startsWith("\""));
    }

    @Test
    @Order(141)
    void resolveFieldDefaultsWithEventEndTime() {
        var template = attendanceRepo.createTemplate(station.id(), "EndTimeTemplate");
        attendanceRepo.createTemplateField(
                template.id(), "EndField", FieldType.TEXT, AttendanceFieldConfig.parse("{}"), 0);
        var fields = attendanceRepo.findTemplateFields(template.id());
        int fieldId = fields.getFirst().id();

        var start = Instant.now().plus(141, ChronoUnit.DAYS);
        var end = start.plus(2, ChronoUnit.HOURS);
        var event = crudService.create(
                station.id(),
                "End Time Event",
                "desc",
                StationEvent.EventType.ONE_TIME,
                null,
                start,
                end,
                null,
                false,
                RegistrationDeadline.none(),
                false,
                categoryId,
                null,
                null,
                null);

        fieldDefaultService.set(
                AppointmentOwner.EVENT,
                event.id(),
                List.of(new EventFieldDefault(event.id(), fieldId, "EVENT_END_TIME", null)));

        var resolved = fieldDefaultService.resolve(event.id());
        assertNotNull(resolved.get(fieldId));
        assertTrue(resolved.get(fieldId).startsWith("\""));
    }

    /**
     * An event cannot be stored without a start time, so a missing event stands in for one, and resolves to
     * nothing.
     */
    @Test
    @Order(142)
    void resolveFieldDefaultsWithNullStartTime() {
        var template = attendanceRepo.createTemplate(station.id(), "NullStartTemplate");
        attendanceRepo.createTemplateField(
                template.id(), "NullStartField", FieldType.TEXT, AttendanceFieldConfig.parse("{}"), 0);
        var fields = attendanceRepo.findTemplateFields(template.id());
        int fieldId = fields.getFirst().id();

        var start = Instant.now().plus(142, ChronoUnit.DAYS);
        var end = start.plus(2, ChronoUnit.HOURS);
        var event = crudService.create(
                station.id(),
                "StartTime Resolve Event",
                "desc",
                StationEvent.EventType.RECURRING,
                3,
                start,
                end,
                null,
                false,
                RegistrationDeadline.none(),
                false,
                categoryId,
                null,
                null,
                null);

        fieldDefaultService.set(
                AppointmentOwner.EVENT,
                event.id(),
                List.of(new EventFieldDefault(event.id(), fieldId, "EVENT_START_TIME", null)));

        var resolved = fieldDefaultService.resolve(event.id());
        assertTrue(resolved.containsKey(fieldId));
        assertTrue(resolved.get(fieldId).startsWith("\""));
    }

    @Test
    @Order(143)
    void resolveFieldDefaultsWithNullEndTime() {
        var template = attendanceRepo.createTemplate(station.id(), "NullEndTemplate");
        attendanceRepo.createTemplateField(
                template.id(), "NullEndField", FieldType.TEXT, AttendanceFieldConfig.parse("{}"), 0);
        var fields = attendanceRepo.findTemplateFields(template.id());
        int fieldId = fields.getFirst().id();

        var start = Instant.now().plus(143, ChronoUnit.DAYS);
        var end = start.plus(2, ChronoUnit.HOURS);
        var event = crudService.create(
                station.id(),
                "EndTime Resolve Event",
                "desc",
                StationEvent.EventType.RECURRING,
                3,
                start,
                end,
                null,
                false,
                RegistrationDeadline.none(),
                false,
                categoryId,
                null,
                null,
                null);

        fieldDefaultService.set(
                AppointmentOwner.EVENT,
                event.id(),
                List.of(new EventFieldDefault(event.id(), fieldId, "EVENT_END_TIME", null)));

        var resolved = fieldDefaultService.resolve(event.id());
        assertTrue(resolved.containsKey(fieldId));
        assertTrue(resolved.get(fieldId).startsWith("\""));
    }

    @Test
    @Order(150)
    void findRegistrationStatsWithCategory() {
        var stats = registrationService.findStatsByEvent(0, categoryId, 6);
        assertNotNull(stats);
    }

    @Test
    @Order(151)
    void registerWithCreatedBy() {
        var start = Instant.now().plus(151, ChronoUnit.DAYS);
        var end = start.plus(2, ChronoUnit.HOURS);
        var event = crudService.create(
                station.id(),
                "CreatedBy Event",
                "desc",
                StationEvent.EventType.ONE_TIME,
                null,
                start,
                end,
                null,
                true,
                RegistrationDeadline.none(),
                false,
                categoryId,
                null,
                null,
                null);

        var reg = registrationService.register(event.id(), member.id(), LocalDate.of(2027, 8, 1), false, member.id());
        assertNotNull(reg);
        assertEquals(member.id(), reg.createdBy());
    }

    @Test
    @Order(160)
    void findTodayEventsRecurringMatchingToday() {
        int todayDow = stationToday().getDayOfWeek().getValue();
        var start = Instant.now();
        var end = start.plus(2, ChronoUnit.HOURS);

        var event = crudService.create(
                station.id(),
                "Today Recurring",
                "desc",
                StationEvent.EventType.RECURRING,
                todayDow,
                start,
                end,
                null,
                false,
                RegistrationDeadline.none(),
                false,
                categoryId,
                null,
                null,
                null);

        var today = occurrenceService.findTodayEvents(station.id());
        assertTrue(today.stream().anyMatch(e -> e.id() == event.id()));
    }

    @Test
    @Order(161)
    void findTodayEventsOneTimeNonMatchingDate() {
        var tomorrow = stationToday().plusDays(1);
        var start = tomorrow.atStartOfDay(stationZone()).toInstant();
        var end = start.plus(2, ChronoUnit.HOURS);

        var event = crudService.create(
                station.id(),
                "Tomorrow OneTime",
                "desc",
                StationEvent.EventType.ONE_TIME,
                null,
                start,
                end,
                null,
                false,
                RegistrationDeadline.none(),
                false,
                categoryId,
                null,
                null,
                null);

        var today = occurrenceService.findTodayEvents(station.id());
        assertTrue(today.stream().noneMatch(e -> e.id() == event.id()));
    }

    @Test
    @Order(162)
    void findTodayEventsRecurringWithNonMatchingDayOfWeek() {
        int todayDow = stationToday().getDayOfWeek().getValue();
        int otherDow = (todayDow % 7) + 1;
        var start = Instant.now();
        var end = start.plus(2, ChronoUnit.HOURS);

        var event = crudService.create(
                station.id(),
                "Other DOW Recurring",
                "desc",
                StationEvent.EventType.RECURRING,
                otherDow,
                start,
                end,
                null,
                false,
                RegistrationDeadline.none(),
                false,
                categoryId,
                null,
                null,
                null);

        var today = occurrenceService.findTodayEvents(station.id());
        assertTrue(today.stream().noneMatch(e -> e.id() == event.id()));
    }

    @Test
    @Order(163)
    void findTodayEventsMonthlyFirst() {
        LocalDate today = stationToday();
        int todayDow = today.getDayOfWeek().getValue();
        var start = Instant.now();
        var end = start.plus(2, ChronoUnit.HOURS);

        var event = crudService.create(
                station.id(),
                "Monthly First Today",
                "desc",
                StationEvent.EventType.MONTHLY_FIRST,
                todayDow,
                start,
                end,
                null,
                false,
                RegistrationDeadline.none(),
                false,
                categoryId,
                null,
                null,
                null);

        var todayEvents = occurrenceService.findTodayEvents(station.id());
        if (today.getDayOfMonth() <= 7) {
            assertTrue(todayEvents.stream().anyMatch(e -> e.id() == event.id()));
        } else {
            assertTrue(todayEvents.stream().noneMatch(e -> e.id() == event.id()));
        }
    }

    @Test
    @Order(164)
    void findTodayEventsQuarterly() {
        LocalDate today = stationToday();
        int todayDow = today.getDayOfWeek().getValue();
        var start = Instant.now();
        var end = start.plus(2, ChronoUnit.HOURS);

        var event = crudService.create(
                station.id(),
                "Quarterly Today",
                "desc",
                StationEvent.EventType.QUARTERLY,
                todayDow,
                start,
                end,
                null,
                false,
                RegistrationDeadline.none(),
                false,
                categoryId,
                null,
                null,
                null);

        var todayEvents = occurrenceService.findTodayEvents(station.id());
        boolean shouldMatch = today.getDayOfMonth() <= 7;
        if (shouldMatch) {
            assertTrue(todayEvents.stream().anyMatch(e -> e.id() == event.id()));
        } else {
            assertTrue(todayEvents.stream().noneMatch(e -> e.id() == event.id()));
        }
    }

    @Test
    @Order(165)
    void findTodayEventsYearly() {
        LocalDate today = stationToday();
        var start = today.atStartOfDay(stationZone()).toInstant();
        var end = start.plus(2, ChronoUnit.HOURS);

        var event = crudService.create(
                station.id(),
                "Yearly Today",
                "desc",
                StationEvent.EventType.YEARLY,
                null,
                start,
                end,
                null,
                false,
                RegistrationDeadline.none(),
                false,
                categoryId,
                null,
                null,
                null);

        var todayEvents = occurrenceService.findTodayEvents(station.id());
        assertTrue(todayEvents.stream().anyMatch(e -> e.id() == event.id()));
    }

    @Test
    @Order(94)
    void updateNonExistentEvent() {
        var result = crudService.update(
                99999,
                "X",
                "X",
                StationEvent.EventType.ONE_TIME,
                null,
                Instant.now(),
                Instant.now(),
                null,
                false,
                RegistrationDeadline.none(),
                false,
                null,
                false,
                null,
                null,
                null);
        assertTrue(result.isEmpty());
    }

    @Test
    @Order(95)
    void findRestrictionsForMissingEvent() {
        var restrictions = eventRestrictionService.findRestrictions(99999);
        assertNotNull(restrictions);
    }

    @Test
    @Order(96)
    void setRestrictionsWithNulls() {
        var start = Instant.now().plus(50, ChronoUnit.DAYS);
        var end = start.plus(2, ChronoUnit.HOURS);
        var event = crudService.create(
                station.id(),
                "Null Restrictions",
                "desc",
                StationEvent.EventType.ONE_TIME,
                null,
                start,
                end,
                null,
                false,
                RegistrationDeadline.none(),
                false,
                categoryId,
                null,
                null,
                null);

        eventRestrictionService.setRestrictions(event.id(), new RestrictionSelection(null, null, null, null, null));
        var restrictions = eventRestrictionService.findRestrictions(event.id());
        assertNotNull(restrictions);
    }

    @Test
    @Order(97)
    void findTodayEvents() {
        var today = occurrenceService.findTodayEvents(station.id());
        assertNotNull(today);
    }

    @Test
    @Order(98)
    void resolveFieldDefaultsWithAttendanceField() {
        var template = attendanceRepo.createTemplate(station.id(), "EventDefaultTemplate");
        attendanceRepo.createTemplateField(
                template.id(), "FieldA", FieldType.TEXT, AttendanceFieldConfig.parse("{}"), 0);
        attendanceRepo.createTemplateField(
                template.id(), "FieldB", FieldType.TEXT, AttendanceFieldConfig.parse("{}"), 1);
        var fields = attendanceRepo.findTemplateFields(template.id());
        assertFalse(fields.isEmpty());
        int fieldAId = fields.get(0).id();
        int fieldBId = fields.get(1).id();

        var start = Instant.now().plus(70, ChronoUnit.DAYS);
        var end = start.plus(2, ChronoUnit.HOURS);
        var event = crudService.create(
                station.id(),
                "Value Source Event",
                "My Desc",
                StationEvent.EventType.ONE_TIME,
                null,
                start,
                end,
                null,
                false,
                RegistrationDeadline.none(),
                false,
                categoryId,
                null,
                null,
                null);

        fieldDefaultService.set(
                AppointmentOwner.EVENT,
                event.id(),
                List.of(
                        new EventFieldDefault(event.id(), fieldAId, "VALUE", "\"hardcoded\""),
                        new EventFieldDefault(event.id(), fieldBId, "EVENT_NAME", null)));

        var resolved = fieldDefaultService.resolve(event.id());
        assertNotNull(resolved);
        assertEquals("\"hardcoded\"", resolved.get(fieldAId));
        assertEquals("Value Source Event", resolved.get(fieldBId));
    }

    @Test
    @Order(99)
    void resolveFieldDefaultsWithUnknownSource() {
        var template = attendanceRepo.createTemplate(station.id(), "EventDefaultTemplate2");
        attendanceRepo.createTemplateField(
                template.id(), "TestField2", FieldType.TEXT, AttendanceFieldConfig.parse("{}"), 0);
        var fields = attendanceRepo.findTemplateFields(template.id());
        int attendanceFieldId = fields.getFirst().id();

        var start = Instant.now().plus(75, ChronoUnit.DAYS);
        var end = start.plus(2, ChronoUnit.HOURS);
        var event = crudService.create(
                station.id(),
                "Unknown Source Event",
                "desc",
                StationEvent.EventType.RECURRING,
                1,
                start,
                end,
                null,
                false,
                RegistrationDeadline.none(),
                false,
                categoryId,
                null,
                null,
                null);

        fieldDefaultService.set(
                AppointmentOwner.EVENT,
                event.id(),
                List.of(new EventFieldDefault(event.id(), attendanceFieldId, "UNKNOWN_SOURCE", null)));

        var resolved = fieldDefaultService.resolve(event.id());
        assertFalse(resolved.containsKey(attendanceFieldId));
    }

    @Test
    @Order(100)
    void resolveFieldDefaultsWithEventDescriptionSource() {
        var template = attendanceRepo.createTemplate(station.id(), "EventDefaultTemplate3");
        attendanceRepo.createTemplateField(
                template.id(), "TestField3", FieldType.TEXT, AttendanceFieldConfig.parse("{}"), 0);
        var fields = attendanceRepo.findTemplateFields(template.id());
        int attendanceFieldId = fields.getFirst().id();

        var start = Instant.now().plus(72, ChronoUnit.DAYS);
        var end = start.plus(2, ChronoUnit.HOURS);
        var event = crudService.create(
                station.id(),
                "Desc Source Event",
                "My Description",
                StationEvent.EventType.ONE_TIME,
                null,
                start,
                end,
                null,
                false,
                RegistrationDeadline.none(),
                false,
                categoryId,
                null,
                null,
                null);

        fieldDefaultService.set(
                AppointmentOwner.EVENT,
                event.id(),
                List.of(new EventFieldDefault(event.id(), attendanceFieldId, "EVENT_DESCRIPTION", null)));

        var resolved = fieldDefaultService.resolve(event.id());
        assertNotNull(resolved);
        assertEquals("My Description", resolved.get(attendanceFieldId));
    }

    @Test
    @Order(101)
    void updateRegistrationStatusNotFound() {
        assertFalse(registrationService.updateStatus(999999, RegistrationStatus.ACCEPTED));
    }

    @Test
    @Order(102)
    void findTodayEventsWithOneTimeMatchingToday() {
        var todayStart = stationToday().atStartOfDay(stationZone()).toInstant();
        var todayEnd = todayStart.plus(2, ChronoUnit.HOURS);

        var event = crudService.create(
                station.id(),
                "Today ONE_TIME",
                "desc",
                StationEvent.EventType.ONE_TIME,
                null,
                todayStart,
                todayEnd,
                null,
                false,
                RegistrationDeadline.none(),
                false,
                categoryId,
                null,
                null,
                null);

        var today = occurrenceService.findTodayEvents(station.id());
        assertTrue(today.stream().anyMatch(e -> e.id() == event.id()));
    }

    @Test
    @Order(200)
    void updateEventNotFound() {
        var result = crudService.update(
                999999,
                "ghost",
                "ghost",
                StationEvent.EventType.ONE_TIME,
                null,
                Instant.now(),
                Instant.now().plus(1, ChronoUnit.HOURS),
                null,
                false,
                RegistrationDeadline.none(),
                false,
                categoryId,
                false,
                null,
                null,
                null);
        assertTrue(result.isEmpty());
    }

    @Test
    @Order(201)
    void updateCategoryNotFound() {
        assertFalse(categoryService.update(999999, "ghost", 0, null, false, null));
    }

    @Test
    @Order(202)
    void deleteCategoryNotFound() {
        assertFalse(categoryService.delete(999999));
    }

    @Test
    @Order(205)
    void deleteBreakNotFound() {
        assertFalse(breakService.delete(999999));
    }

    @Test
    @Order(206)
    void withdrawRegistrationNotFound() {
        assertFalse(registrationService.withdraw(999999));
    }

    @Test
    @Order(207)
    void findUpcomingOccurrencesWithSearch() {
        int dow = stationToday().getDayOfWeek().getValue();
        var start = Instant.now().plus(1, ChronoUnit.DAYS);
        var end = start.plus(2, ChronoUnit.HOURS);
        var unique = crudService.create(
                station.id(),
                "SearchableUpcoming",
                "needle",
                StationEvent.EventType.RECURRING,
                dow,
                start,
                end,
                null,
                false,
                RegistrationDeadline.none(),
                false,
                categoryId,
                null,
                null,
                null);

        var byName = occurrenceService.findUpcomingOccurrences(station.id(), null, searchPage("searchable"));
        assertTrue(byName.stream().anyMatch(o -> o.event().id() == unique.id()));

        var byDesc = occurrenceService.findUpcomingOccurrences(station.id(), null, searchPage("needle"));
        assertTrue(byDesc.stream().anyMatch(o -> o.event().id() == unique.id()));

        var none = occurrenceService.findUpcomingOccurrences(station.id(), null, searchPage("no-such-string"));
        assertTrue(none.stream().noneMatch(o -> o.event().id() == unique.id()));
    }

    @Test
    @Order(208)
    void setAndFindReminderDays() {
        var start = Instant.now().plus(31, ChronoUnit.DAYS);
        var end = start.plus(2, ChronoUnit.HOURS);
        var event = crudService.create(
                station.id(),
                "ReminderTarget",
                "desc",
                StationEvent.EventType.ONE_TIME,
                null,
                start,
                end,
                null,
                false,
                RegistrationDeadline.none(),
                false,
                categoryId,
                null,
                null,
                null);

        reminderService.setDays(event.id(), List.of(7, 3, 1));
        assertEquals(List.of(1, 3, 7), reminderService.findDays(event.id()));

        reminderService.setDays(event.id(), List.of());
        assertTrue(reminderService.findDays(event.id()).isEmpty());
    }

    @Test
    @Order(209)
    void registrationFeedHelpersDelegate() {
        var start = Instant.now().plus(32, ChronoUnit.DAYS);
        var end = start.plus(2, ChronoUnit.HOURS);
        var event = crudService.create(
                station.id(),
                "FeedHelperEvent",
                "desc",
                StationEvent.EventType.ONE_TIME,
                null,
                start,
                end,
                null,
                true,
                RegistrationDeadline.none(),
                false,
                categoryId,
                null,
                null,
                null);
        var eventDate = start.atZone(stationZone()).toLocalDate();
        registrationService.register(event.id(), member.id(), eventDate, true, null);

        var regs = registrationService.findByMembers(List.of(member.id()));
        assertTrue(regs.stream().anyMatch(r -> r.eventId() == event.id()));

        assertNotNull(crudService.findMaxEventUpdatedAt(station.id()));
        assertNotNull(registrationService.findMaxCreatedAt(List.of(member.id())));
    }

    @Test
    @Order(210)
    void publicUidLookupDelegates() {
        var start = Instant.now().plus(33, ChronoUnit.DAYS);
        var end = start.plus(2, ChronoUnit.HOURS);
        var event = crudService.create(
                station.id(),
                "PublicUidEvent",
                "desc",
                StationEvent.EventType.ONE_TIME,
                null,
                start,
                end,
                null,
                false,
                RegistrationDeadline.none(),
                false,
                categoryId,
                null,
                null,
                null);

        var uids = crudService.findPublicUidsByIds(station.id(), List.of(event.id()));
        var publicUid = uids.get(event.id());
        assertNotNull(publicUid);

        var resolved = crudService.findByPublicUid(station.id(), publicUid);
        assertTrue(resolved.isPresent());
        assertEquals(event.id(), resolved.get().id());
    }

    @Test
    @Order(211)
    void searchEventPickerReturnsPublicEventsOnly() {
        var start = Instant.now().plus(34, ChronoUnit.DAYS);
        var end = start.plus(2, ChronoUnit.HOURS);
        var hidden = createPickerEvent("PickerHidden", start, end);
        var visible = createPickerEvent("PickerVisible", start, end);
        markPublic(visible.id(), true);
        markPublic(hidden.id(), false);

        var results =
                crudService.searchEventPicker(station.id(), BlockAudience.PUBLIC, "pickerv", PickerMode.FUTURE, 10);
        assertTrue(results.stream().anyMatch(e -> "PickerVisible".equals(e.name())));

        var all = crudService.searchEventPicker(station.id(), BlockAudience.PUBLIC, "picker", PickerMode.ALL, 10);
        assertTrue(all.stream().noneMatch(e -> "PickerHidden".equals(e.name())));

        var past = crudService.searchEventPicker(station.id(), BlockAudience.PUBLIC, "pickerv", PickerMode.PAST, 10);
        assertTrue(past.stream().noneMatch(e -> "PickerVisible".equals(e.name())));
    }

    @Test
    @Order(1301)
    void searchEventPickerOffersArticlesEveryEventEveryMemberMaySee() {
        var start = Instant.now().plus(36, ChronoUnit.DAYS);
        var end = start.plus(2, ChronoUnit.HOURS);
        var internal = createPickerEvent("ScopeInternal", start, end);
        var hidden = createPickerEvent("ScopeHidden", start, end);
        markPublic(internal.id(), false);
        markPublic(hidden.id(), false);
        eventRestrictionService.setViewRestrictions(hidden.id(), onlyType(StationUserType.GUARDIAN));

        var results =
                crudService.searchEventPicker(station.id(), BlockAudience.MEMBERS, "scope", PickerMode.FUTURE, 10);

        assertTrue(results.stream().anyMatch(e -> "ScopeInternal".equals(e.name())));
        assertTrue(results.stream().noneMatch(e -> "ScopeHidden".equals(e.name())));
    }

    @Test
    @Order(212)
    void findFilteredForMembersUnionsWithoutDuplicates() {
        var start = Instant.now().plus(35, ChronoUnit.DAYS);
        var end = start.plus(2, ChronoUnit.HOURS);
        var event = createPickerEvent("UnionEvent", start, end);

        var repeated = crudService.findFilteredForMembers(station.id(), List.of(member.id(), member.id()), null, null);
        assertEquals(1, repeated.stream().filter(e -> e.id() == event.id()).count());

        var unrestricted = crudService.findFilteredForMembers(station.id(), null, null, null);
        assertTrue(unrestricted.stream().anyMatch(e -> e.id() == event.id()));

        var noMembers = crudService.findFilteredForMembers(station.id(), List.of(), null, null);
        assertTrue(noMembers.isEmpty());
    }

    /**
     * A series that ends stops turning up, and shows that in one way at a time.
     *
     * <p>Before this, a repeating appointment ran for ever and the only way to end it was to delete
     * it on the day, which nobody remembers to do.
     */
    @Test
    @Order(213)
    void aRepeatingEventEndsOnADayOrAfterANumberOfTimes() {
        var start = Instant.parse("2026-09-02T18:00:00Z");
        var event = crudService.create(
                station.id(),
                "Kurs mit Ende",
                "desc",
                StationEvent.EventType.RECURRING,
                3,
                start,
                start.plus(2, ChronoUnit.HOURS),
                null,
                false,
                RegistrationDeadline.none(),
                false,
                null,
                null,
                null,
                null);

        var counted = crudService.setRepeatEnd(event.id(), null, 3).orElseThrow();
        assertEquals(3, counted.repeatCount());
        var calendar = occurrenceCalendar.forStation(station.id());
        assertEquals(
                LocalDate.parse("2026-09-16"),
                calendar.ruleOf(counted).orElseThrow().last());
        assertFalse(calendar.occursOn(counted, LocalDate.parse("2026-09-23")));

        var dated = crudService
                .setRepeatEnd(event.id(), LocalDate.parse("2026-10-07"), null)
                .orElseThrow();
        assertEquals(LocalDate.parse("2026-10-07"), dated.repeatUntil());
        assertNull(dated.repeatCount(), "the two ways of saying it never stand together");

        var open = crudService.setRepeatEnd(event.id(), null, null).orElseThrow();
        assertNull(calendar.ruleOf(open).orElseThrow().last(), "an end can be taken off again");
    }

    @Test
    @Order(214)
    void anEndThatMakesNoSenseIsRefused() {
        var start = Instant.parse("2026-09-02T18:00:00Z");
        var recurring = crudService.create(
                station.id(),
                "Kurs ohne Ende",
                "desc",
                StationEvent.EventType.RECURRING,
                3,
                start,
                start.plus(2, ChronoUnit.HOURS),
                null,
                false,
                RegistrationDeadline.none(),
                false,
                null,
                null,
                null,
                null);
        var once = createPickerEvent("Einmalig mit Ende", start, start.plus(2, ChronoUnit.HOURS));

        assertThrows(
                RefusalResponse.class,
                () -> crudService.setRepeatEnd(recurring.id(), LocalDate.parse("2026-10-07"), 3),
                "a day and a number of times are two ways of saying the same thing");
        assertThrows(
                RefusalResponse.class,
                () -> crudService.setRepeatEnd(recurring.id(), LocalDate.parse("2026-08-01"), null),
                "a series cannot end before it starts");
        assertThrows(RefusalResponse.class, () -> crudService.setRepeatEnd(recurring.id(), null, 0));
        assertThrows(
                RefusalResponse.class,
                () -> crudService.setRepeatEnd(once.id(), null, 3),
                "a one-off appointment has nothing to repeat");
    }

    private static StationEvent createPickerEvent(String name, Instant start, Instant end) {
        return crudService.create(
                station.id(),
                name,
                "desc",
                StationEvent.EventType.ONE_TIME,
                null,
                start,
                end,
                null,
                false,
                RegistrationDeadline.none(),
                false,
                categoryId,
                null,
                null,
                null);
    }

    private static void markPublic(int id, boolean isPublic) {
        var event = crudService.findById(id).orElseThrow();
        crudService.update(
                id,
                event.name(),
                event.description(),
                event.eventType(),
                event.dayOfWeek(),
                event.startTime(),
                event.endTime(),
                null,
                false,
                RegistrationDeadline.none(),
                false,
                categoryId,
                isPublic,
                null,
                null,
                null);
    }
}
