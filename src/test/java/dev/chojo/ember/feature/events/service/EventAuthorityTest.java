/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.events.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.EventRefusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.feature.events.entity.EventCategory;
import dev.chojo.ember.feature.events.entity.EventGroup;
import dev.chojo.ember.feature.events.entity.EventGroupDetails;
import dev.chojo.ember.feature.events.entity.EventGroupSetDraft;
import dev.chojo.ember.feature.events.entity.RegistrationDeadline;
import dev.chojo.ember.feature.events.entity.StationEvent;
import dev.chojo.ember.feature.events.repository.EventGroupSettingsRepository;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.restriction.RestrictionAudience;
import dev.chojo.ember.feature.restriction.RestrictionMode;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Who may run an event or event group: the holders of the station-wide rights, and the managers of the
 * category it is filed under, with a part of an event group counting with its own category or else its
 * event group's.
 */
class EventAuthorityTest extends RepositoryTestBase {
    private static final EventGroupSettingsRepository GROUP_SETTINGS = new EventGroupSettingsRepository();

    private static EventAuthority authority;
    private static EventCategoryService categories;
    private static Station station;
    private static Station elsewhere;
    private static StationMember leader;
    private static StationMember editor;
    private static StationMember plain;
    private static EventCategory youth;
    private static EventCategory drills;
    private static EventCategory foreign;

    @BeforeAll
    static void setup() {
        categories = new EventCategoryService(eventCategoryRepo, restrictionService);
        authority = new EventAuthority(categories, GROUP_SETTINGS, restrictionService);
        station = stationRepo.create("Authority Station");
        elsewhere = stationRepo.create("Authority Elsewhere");
        leader = member("authority-leader@test.com");
        editor = member("authority-editor@test.com");
        plain = member("authority-plain@test.com");
        youth = eventCategoryRepo.create(station.id(), "Jugend", 0, null);
        drills = eventCategoryRepo.create(station.id(), "Übungen", 1, null);
        foreign = eventCategoryRepo.create(elsewhere.id(), "Drüben", 0, null);
        categories.setManagers(
                youth,
                new RestrictionAudience(List.of(), List.of(), List.of(), List.of(leader.id()), RestrictionMode.AND));
    }

    @AfterAll
    static void cleanup() {
        stationRepo.delete(station.id());
        stationRepo.delete(elsewhere.id());
    }

    private static StationMember member(String mail) {
        var account = accountRepo.create(mail, "Alex", "Autorität");
        return stationMemberRepo.create(station.id(), account.id());
    }

    private static StationSession asLeader() {
        return stationSession(leader, StationPermission.USER);
    }

    private static StationSession asEditor() {
        return stationSession(editor, StationPermission.USER, StationPermission.EVENT_EDIT);
    }

    private static StationEvent event(String name, @Nullable Integer categoryId) {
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

    private static EventGroup group(String name, @Nullable Integer categoryId) {
        var group = newEventGroupService()
                .create(
                        station.id(),
                        new EventGroupDetails(name, null, null, null, false, null),
                        List.of(new EventGroupSetDraft(null, "Tag", 0)),
                        RestrictionAudience.empty(),
                        RestrictionAudience.empty(),
                        null);
        GROUP_SETTINGS.setOfEventGroup(group.id(), null, categoryId);
        return group;
    }

    private static StationEvent partOf(EventGroup group, String name, @Nullable Integer ownCategoryId) {
        var event = event(name, ownCategoryId);
        int set = newEventGroupService().findSets(group.id()).getFirst().id();
        newEventGroupService().addPart(station.id(), group.id(), event.id(), set);
        return eventRepo.findById(event.id()).orElseThrow();
    }

    @Test
    void aCategoryManagerRunsTheEventsOfTheirCategoryOnly() {
        var mine = event("Jugendabend", youth.id());
        var other = event("Übungsabend", drills.id());
        var none = event("Ohne Kategorie", null);

        assertTrue(authority.mayManage(asLeader(), mine));
        assertTrue(authority.mayHandleSignUps(asLeader(), mine));
        assertFalse(authority.mayManage(asLeader(), other));
        assertFalse(authority.mayManage(asLeader(), none));
        var refused = assertThrows(RefusalResponse.class, () -> authority.requireMayManage(asLeader(), other));
        assertEquals(EventRefusal.EVENT_NOT_YOURS_TO_MANAGE, refused.refusal());
        var signUps = assertThrows(RefusalResponse.class, () -> authority.requireMayHandleSignUps(asLeader(), none));
        assertEquals(EventRefusal.SIGN_UPS_NOT_YOURS_TO_HANDLE, signUps.refusal());
    }

    @Test
    void theStationWideRightsReachEveryEvent() {
        var other = event("Wachabend", drills.id());
        var none = event("Ohne alles", null);

        assertTrue(authority.mayManage(asEditor(), other));
        assertTrue(authority.mayManage(asEditor(), none));
        assertFalse(authority.mayHandleSignUps(asEditor(), other));
        assertTrue(authority.mayHandleSignUps(
                stationSession(plain, StationPermission.USER, StationPermission.EVENT_REGISTRATION), none));
        assertFalse(authority.mayManage(stationSession(plain, StationPermission.USER), other));
    }

    @Test
    void theReachIsReadOnceAndAnswersEveryQuestion() {
        var reach = authority.reachOf(asLeader());

        assertEquals(Set.of(youth.id()), reach.categoryIds());
        assertTrue(reach.createsEvents());
        assertFalse(
                authority.reachOf(stationSession(plain, StationPermission.USER)).createsEvents());
        assertTrue(authority.reachOf(asEditor()).createsEvents());
    }

    @Test
    void filingNeedsACategoryOfTheStationAndForAManagerOneTheyManage() {
        assertDoesNotThrow(() -> authority.requireMayFile(asLeader(), youth.id()));
        assertDoesNotThrow(() -> authority.requireMayFile(asEditor(), drills.id()));
        assertDoesNotThrow(() -> authority.requireMayFile(asEditor(), null));

        var unmanaged = assertThrows(RefusalResponse.class, () -> authority.requireMayFile(asLeader(), drills.id()));
        assertEquals(EventRefusal.EVENT_CATEGORY_NOT_YOURS, unmanaged.refusal());
        var none = assertThrows(RefusalResponse.class, () -> authority.requireMayFile(asLeader(), null));
        assertEquals(EventRefusal.EVENT_CATEGORY_NOT_YOURS, none.refusal());
        var elsewhereForEditor =
                assertThrows(RefusalResponse.class, () -> authority.requireMayFile(asEditor(), foreign.id()));
        assertEquals(EventRefusal.EVENT_CATEGORY_NOT_HERE_FOR_EVENT, elsewhereForEditor.refusal());
        var gone = assertThrows(RefusalResponse.class, () -> authority.requireMayFile(asEditor(), Integer.MAX_VALUE));
        assertEquals(EventRefusal.EVENT_CATEGORY_NOT_HERE_FOR_EVENT, gone.refusal());
    }

    @Test
    void aPartWithoutACategoryOfItsOwnCountsWithItsEventGroups() {
        var camp = group("Zeltlager", youth.id());
        var following = partOf(camp, "Aufbau", null);
        var filedElsewhere = partOf(camp, "Übung im Lager", drills.id());

        assertEquals(youth.id(), authority.categoryOf(camp));
        assertTrue(authority.mayManageGroup(asLeader(), camp));
        assertTrue(authority.mayHandleGroupSignUps(asLeader(), camp));
        assertEquals(youth.id(), authority.effectiveCategory(following));
        assertTrue(authority.mayManage(asLeader(), following));
        assertEquals(drills.id(), authority.effectiveCategory(filedElsewhere));
        assertFalse(authority.mayManage(asLeader(), filedElsewhere));
    }

    @Test
    void aGroupOfAnotherCategoryIsNotTheManagersToRun() {
        var trip = group("Ausflug", drills.id());
        var uncategorised = group("Sammelreihe", null);

        assertFalse(authority.mayManageGroup(asLeader(), trip));
        assertFalse(authority.mayManageGroup(asLeader(), uncategorised));
        var refused = assertThrows(RefusalResponse.class, () -> authority.requireMayManageGroup(asLeader(), trip));
        assertEquals(EventRefusal.EVENT_GROUP_NOT_YOURS_TO_MANAGE, refused.refusal());
        var signUps =
                assertThrows(RefusalResponse.class, () -> authority.requireMayHandleGroupSignUps(asLeader(), trip));
        assertEquals(EventRefusal.SIGN_UPS_NOT_YOURS_TO_HANDLE, signUps.refusal());
        assertTrue(authority.mayManageGroup(asEditor(), uncategorised));
    }

    @Test
    void theManagersOfACategoryAreItsAudienceAndNobodyForNone() {
        var mine = event("Jugendrunde", youth.id());
        var other = event("Übung ohne Verwalter", drills.id());
        var none = event("Ganz ohne", null);

        assertEquals(Set.of(leader.id()), authority.managersOf(mine).memberIds());
        assertTrue(authority.managersOf(other).memberIds().isEmpty());
        assertTrue(authority.managersOf(none).memberIds().isEmpty());
        assertEquals(
                Set.of(leader.id()),
                authority.managersOfGroup(group("Jugendreihe", youth.id())).memberIds());
    }

    @Test
    void holdingBothStationWideRightsReachesEverythingWithoutReadingCategories() {
        var reach = authority.reachOf(stationSession(
                plain, StationPermission.USER, StationPermission.EVENT_EDIT, StationPermission.EVENT_REGISTRATION));

        assertTrue(reach.categoryIds().isEmpty());
        assertTrue(reach.createsEvents());
        assertTrue(reach.mayFile(null));
        assertTrue(reach.mayManage(drills.id()));
        assertTrue(reach.mayHandleSignUps(null));
    }

    @Test
    void theEventManagerRightCountsAsEditingEveryEvent() {
        var manager = stationSession(
                plain,
                StationPermission.expand(Set.of(StationPermission.USER, StationPermission.EVENT_MANAGER))
                        .toArray(StationPermission[]::new));
        var other = event("Verwaltet von allen", drills.id());

        assertTrue(authority.reachOf(manager).editsEvery());
        assertTrue(authority.mayManage(manager, other));
        assertDoesNotThrow(() -> authority.requireMayFile(manager, null));
    }

    @Test
    void oneReachDecidesForAWholeList() {
        var reach = authority.reachOf(asLeader());
        var mine = event("Jugend eins", youth.id());
        var alsoMine = event("Jugend zwei", youth.id());
        var other = event("Übung eins", drills.id());

        var manageable = List.of(mine, other, alsoMine).stream()
                .filter(event -> reach.mayManage(authority.effectiveCategory(event)))
                .map(StationEvent::id)
                .toList();

        assertEquals(List.of(mine.id(), alsoMine.id()), manageable);
        assertDoesNotThrow(() -> authority.requireMayManage(reach, mine));
        assertDoesNotThrow(() -> authority.requireMayFile(reach, station.id(), youth.id()));
        var refused = assertThrows(RefusalResponse.class, () -> authority.requireMayManage(reach, other));
        assertEquals(EventRefusal.EVENT_NOT_YOURS_TO_MANAGE, refused.refusal());
        var filing = assertThrows(RefusalResponse.class, () -> authority.requireMayFile(reach, station.id(), null));
        assertEquals(EventRefusal.EVENT_CATEGORY_NOT_YOURS, filing.refusal());
    }

    @Test
    void refilingCountsWithWhereTheEventThenTakesEffect() {
        var reach = authority.reachOf(asLeader());
        var camp = group("Pfingstlager", youth.id());
        var part = partOf(camp, "Abbau", drills.id());
        var mine = event("Jugendtreff", youth.id());

        assertEquals(youth.id(), authority.categoryAfter(part, null));
        assertEquals(drills.id(), authority.categoryAfter(part, drills.id()));
        assertNull(authority.categoryAfter(mine, null));
        var notManaged = assertThrows(RefusalResponse.class, () -> authority.requireMayRefile(reach, part, null));
        assertEquals(EventRefusal.EVENT_NOT_YOURS_TO_MANAGE, notManaged.refusal());
        var following = partOf(camp, "Aufräumen", null);
        assertDoesNotThrow(() -> authority.requireMayRefile(reach, following, null));
        var away = assertThrows(RefusalResponse.class, () -> authority.requireMayRefile(reach, mine, drills.id()));
        assertEquals(EventRefusal.EVENT_CATEGORY_NOT_YOURS, away.refusal());
        var none = assertThrows(RefusalResponse.class, () -> authority.requireMayRefile(reach, mine, null));
        assertEquals(EventRefusal.EVENT_CATEGORY_NOT_YOURS, none.refusal());
        var foreignCategory =
                assertThrows(RefusalResponse.class, () -> authority.requireMayRefile(reach, mine, foreign.id()));
        assertEquals(EventRefusal.EVENT_CATEGORY_NOT_HERE_FOR_EVENT, foreignCategory.refusal());
    }

    @Test
    void theCategoriesOfTheEventGroupsAreReadAtOnceAndAPlainAppointmentFollowsNoGroup() {
        var filed = group("Herbstlager", youth.id());
        var unfiled = group("Ohne Ablage", null);
        var plain = event("Einzeltermin", null);

        var categories = authority.groupCategoriesAt(station.id());

        assertEquals(youth.id(), categories.get(filed.id()));
        assertFalse(categories.containsKey(unfiled.id()));
        assertTrue(GROUP_SETTINGS.findOfEventGroupOfPart(plain.id()).isEmpty());
        assertTrue(authority.groupCategoriesAt(elsewhere.id()).isEmpty());
    }
}
