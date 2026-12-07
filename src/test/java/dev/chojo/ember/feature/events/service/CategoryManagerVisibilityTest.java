/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.events.service;

import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.feature.events.entity.EventCategory;
import dev.chojo.ember.feature.events.entity.EventGroupDetails;
import dev.chojo.ember.feature.events.entity.EventGroupSetDraft;
import dev.chojo.ember.feature.events.entity.RegistrationDeadline;
import dev.chojo.ember.feature.events.entity.StationEvent;
import dev.chojo.ember.feature.events.repository.EventGroupSettingsRepository;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.restriction.RestrictionAudience;
import dev.chojo.ember.feature.restriction.RestrictionMode;
import dev.chojo.ember.feature.restriction.RestrictionType;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The managers of a category see every appointment of it, also one whose view audience leaves them out,
 * in the lists as on the single appointment, and still nothing hidden of another category.
 */
class CategoryManagerVisibilityTest extends RepositoryTestBase {
    private static Station station;
    private static StationMember leader;
    private static StationMember editor;
    private static StationMember plain;
    private static EventCategory youth;
    private static EventCategory drills;
    private static EventRestrictionService visibility;

    @BeforeAll
    static void setup() {
        station = stationRepo.create("Visibility Station");
        leader = member("visibility-leader@test.com");
        editor = member("visibility-editor@test.com");
        plain = member("visibility-plain@test.com");
        youth = eventCategoryRepo.create(station.id(), "Jugend", 0, null);
        drills = eventCategoryRepo.create(station.id(), "Übungen", 1, null);
        new EventCategoryService(eventCategoryRepo, restrictionService)
                .setManagers(
                        youth,
                        new RestrictionAudience(
                                List.of(), List.of(), List.of(), List.of(leader.id()), RestrictionMode.AND));
        visibility = new EventRestrictionService(eventRepo, restrictionService);
    }

    @AfterAll
    static void cleanup() {
        stationRepo.delete(station.id());
    }

    private static StationMember member(String mail) {
        var account = accountRepo.create(mail, "Vera", "Sichtbar");
        return stationMemberRepo.create(station.id(), account.id());
    }

    private static StationEvent hiddenFromAllButTheEditor(String name, @Nullable Integer categoryId) {
        var event = appointment(name, categoryId);
        hideFromAllButTheEditor(event.id());
        return event;
    }

    private static void hideFromAllButTheEditor(int eventId) {
        restrictionService.setAudience(
                RestrictionType.EVENT_VIEW,
                eventId,
                new RestrictionAudience(List.of(), List.of(), List.of(), List.of(editor.id()), RestrictionMode.AND));
    }

    private static StationEvent appointment(String name, @Nullable Integer categoryId) {
        var start = Instant.now().plus(Duration.ofDays(7));
        return eventRepo.create(
                station.id(),
                name,
                null,
                StationEvent.EventType.ONE_TIME,
                null,
                start,
                start.plus(Duration.ofHours(2)),
                null,
                false,
                RegistrationDeadline.none(),
                false,
                categoryId,
                null,
                null,
                null);
    }

    private static Set<Integer> listedFor(StationMember member) {
        return eventRepo.findFiltered(station.id(), member.id(), null, null).stream()
                .map(StationEvent::id)
                .collect(Collectors.toSet());
    }

    @Test
    void aCategoryManagerSeesTheHiddenAppointmentsOfTheirCategory() {
        var mine = hiddenFromAllButTheEditor("Jugendabend intern", youth.id());

        assertTrue(visibility.canView(mine.id(), leader.id(), Set.of(StationPermission.USER)));
        assertTrue(listedFor(leader).contains(mine.id()));
        assertFalse(visibility.canView(mine.id(), plain.id(), Set.of(StationPermission.USER)));
        assertFalse(listedFor(plain).contains(mine.id()));
    }

    @Test
    void aCategoryManagerSeesNothingHiddenOfAnotherCategory() {
        var other = hiddenFromAllButTheEditor("Übung intern", drills.id());
        var none = hiddenFromAllButTheEditor("Ohne Kategorie intern", null);

        assertFalse(visibility.canView(other.id(), leader.id(), Set.of(StationPermission.USER)));
        assertFalse(visibility.canView(none.id(), leader.id(), Set.of(StationPermission.USER)));
        assertFalse(listedFor(leader).contains(other.id()));
        assertFalse(listedFor(leader).contains(none.id()));
        assertTrue(listedFor(editor).contains(other.id()));
    }

    @Test
    void aPartWithoutACategoryOfItsOwnIsSeenByTheManagersOfItsGroupsCategory() {
        var camp = newEventGroupService()
                .create(
                        station.id(),
                        new EventGroupDetails("Zeltlager Sicht", null, null, null, false, null),
                        List.of(new EventGroupSetDraft(null, "Tag", 0)),
                        RestrictionAudience.empty(),
                        RestrictionAudience.empty(),
                        null);
        new EventGroupSettingsRepository().setOfEventGroup(camp.id(), null, youth.id());
        int set = newEventGroupService().findSets(camp.id()).getFirst().id();
        var following = appointment("Aufbau intern", null);
        var filedElsewhere = appointment("Übung im Lager intern", drills.id());
        newEventGroupService().addPart(station.id(), camp.id(), following.id(), set);
        newEventGroupService().addPart(station.id(), camp.id(), filedElsewhere.id(), set);
        hideFromAllButTheEditor(following.id());
        hideFromAllButTheEditor(filedElsewhere.id());

        assertTrue(visibility.canView(following.id(), leader.id(), Set.of(StationPermission.USER)));
        assertTrue(listedFor(leader).contains(following.id()));
        assertFalse(visibility.canView(filedElsewhere.id(), leader.id(), Set.of(StationPermission.USER)));
        assertFalse(listedFor(leader).contains(filedElsewhere.id()));
    }

    @Test
    void theWaitingSignUpsOfSomeCategoriesAreThoseOfTheirOwnAppointmentsOnly() {
        var mine = hiddenFromAllButTheEditor("Jugendtreff wartet", youth.id());
        var other = hiddenFromAllButTheEditor("Übung wartet", drills.id());
        var none = hiddenFromAllButTheEditor("Ohne Kategorie wartet", null);
        var day = LocalDate.now().plusDays(7);
        var waitingMine = eventRegistrationRepo.create(mine.id(), plain.id(), day);
        eventRegistrationRepo.create(other.id(), plain.id(), day);
        eventRegistrationRepo.create(none.id(), plain.id(), day);

        var waiting = eventRegistrationRepo.findPendingByStationInCategories(station.id(), Set.of(youth.id())).stream()
                .map(registration -> registration.id())
                .toList();

        assertTrue(waiting.contains(waitingMine.id()));
        assertEquals(
                Set.of(youth.id()),
                eventRegistrationRepo.findPendingByStationInCategories(station.id(), Set.of(youth.id())).stream()
                        .map(registration -> eventRepo
                                .findById(registration.eventId())
                                .orElseThrow()
                                .categoryId())
                        .collect(Collectors.toSet()));
        assertTrue(eventRegistrationRepo
                .findPendingByStationInCategories(station.id(), Set.of())
                .isEmpty());
        assertEquals(1, eventRegistrationRepo.countPendingByStationInCategories(station.id(), Set.of(youth.id())));
        assertEquals(0, eventRegistrationRepo.countPendingByStationInCategories(station.id(), Set.of()));
    }
}
