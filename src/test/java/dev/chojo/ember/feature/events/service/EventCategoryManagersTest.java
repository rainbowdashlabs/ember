/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.events.service;

import dev.chojo.ember.api.auth.StationUserType;
import dev.chojo.ember.api.refusal.EventRefusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.feature.account.entity.Account;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.restriction.RestrictionAudience;
import dev.chojo.ember.feature.restriction.RestrictionMode;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Who manages an event category: read, set, checked against the station, and found per member. */
class EventCategoryManagersTest extends RepositoryTestBase {
    private static EventCategoryService categories;
    private static Station station;
    private static Station elsewhere;
    private static StationMember leader;
    private static StationMember helper;
    private static StationMember stranger;

    @BeforeAll
    static void setup() {
        categories = new EventCategoryService(eventCategoryRepo, restrictionService);
        station = stationRepo.create("Category Manager Station");
        elsewhere = stationRepo.create("Category Manager Elsewhere");
        leader = member(station, "category-leader@test.com");
        helper = member(station, "category-helper@test.com");
        stranger = member(elsewhere, "category-stranger@test.com");
    }

    @AfterAll
    static void cleanup() {
        stationRepo.delete(station.id());
        stationRepo.delete(elsewhere.id());
    }

    private static StationMember member(Station at, String mail) {
        Account account = accountRepo.create(mail, "Kai", "Kategorie");
        return stationMemberRepo.create(at.id(), account.id());
    }

    private static RestrictionAudience only(StationMember... members) {
        return new RestrictionAudience(
                List.of(),
                List.of(),
                List.of(),
                List.of(members).stream().map(StationMember::id).toList(),
                RestrictionMode.AND);
    }

    @Test
    void aCategoryWithoutManagersIsManagedByNobody() {
        var category = eventCategoryRepo.create(station.id(), "Ohne Verwalter", 0, null);

        assertTrue(categories.managersOf(category.id()).namesNobody());
        assertFalse(categories.managedBy(station.id(), leader.id()).contains(category.id()));
        assertFalse(categories.managersAt(station.id()).containsKey(category.id()));
    }

    @Test
    void theNamedManagersManageTheCategoryAndNobodyElse() {
        var youth = eventCategoryRepo.create(station.id(), "Jugend", 1, null);
        var drills = eventCategoryRepo.create(station.id(), "Übungen", 2, null);

        categories.setManagers(youth, only(leader));
        categories.setManagers(drills, only(leader, helper));

        assertEquals(List.of(leader.id()), categories.managersOf(youth.id()).memberIds());
        assertTrue(categories.managedBy(station.id(), leader.id()).containsAll(Set.of(youth.id(), drills.id())));
        assertEquals(Set.of(drills.id()), categories.managedBy(station.id(), helper.id()));
        assertEquals(
                List.of(leader.id(), helper.id()),
                categories.managersAt(station.id()).get(drills.id()).memberIds());

        categories.setManagers(youth, RestrictionAudience.empty());
        assertFalse(categories.managedBy(station.id(), leader.id()).contains(youth.id()));
    }

    @Test
    void managersOfAnotherStationAreRefused() {
        var category = eventCategoryRepo.create(station.id(), "Fremd verwaltet", 3, null);

        var refused = assertThrows(RefusalResponse.class, () -> categories.setManagers(category, only(stranger)));

        assertEquals(EventRefusal.EVENT_CATEGORY_MANAGERS_ELSEWHERE, refused.refusal());
        assertTrue(categories.managersOf(category.id()).namesNobody());
    }

    @Test
    void deletingTheCategoryTakesItsManagersAlong() {
        var category = eventCategoryRepo.create(station.id(), "Vergänglich", 4, null);
        categories.setManagers(category, only(helper));

        eventCategoryRepo.delete(category.id());

        assertFalse(categories.managedBy(station.id(), helper.id()).contains(category.id()));
        assertFalse(categories.managersAt(station.id()).containsKey(category.id()));
    }

    @Test
    void aGroupAndAMemberTypeCombineByTheMode() {
        var trainers = memberGroupRepo.create(station.id(), "Ausbilder Kategorie");
        var both = member(station, "category-both@test.com");
        var groupOnly = member(station, "category-group-only@test.com");
        var typeOnly = member(station, "category-type-only@test.com");
        memberGroupRepo.addMember(trainers.id(), both.id());
        memberGroupRepo.addMember(trainers.id(), groupOnly.id());
        stationMemberRepo.setUserType(both.id(), StationUserType.TEAM);
        stationMemberRepo.setUserType(typeOnly.id(), StationUserType.TEAM);
        var strict = eventCategoryRepo.create(station.id(), "Streng", 5, null);
        var loose = eventCategoryRepo.create(station.id(), "Locker", 6, null);

        categories.setManagers(strict, trainersAndTeam(trainers.id(), RestrictionMode.AND));
        categories.setManagers(loose, trainersAndTeam(trainers.id(), RestrictionMode.OR));

        assertTrue(categories.managedBy(station.id(), both.id()).containsAll(Set.of(strict.id(), loose.id())));
        assertEquals(Set.of(loose.id()), managedAmong(groupOnly, strict.id(), loose.id()));
        assertEquals(Set.of(loose.id()), managedAmong(typeOnly, strict.id(), loose.id()));
        var stored = categories.managersAt(station.id());
        assertEquals(RestrictionMode.AND, stored.get(strict.id()).mode());
        assertEquals(RestrictionMode.OR, stored.get(loose.id()).mode());
        assertEquals(List.of(trainers.id()), stored.get(loose.id()).groupIds());
        assertEquals(List.of(StationUserType.TEAM), stored.get(loose.id()).userTypes());
    }

    @Test
    void aCategoryOfAnotherStationStaysOutOfThisStation() {
        var theirs = eventCategoryRepo.create(elsewhere.id(), "Drüben", 0, null);
        categories.setManagers(theirs, only(stranger));

        assertFalse(categories.managersAt(station.id()).containsKey(theirs.id()));
        assertTrue(categories.managedBy(station.id(), stranger.id()).isEmpty());
        assertEquals(Set.of(theirs.id()), categories.managedBy(elsewhere.id(), stranger.id()));
    }

    private static Set<Integer> managedAmong(StationMember member, Integer... categoryIds) {
        var managed = categories.managedBy(station.id(), member.id());
        managed.retainAll(Set.of(categoryIds));
        return managed;
    }

    private static RestrictionAudience trainersAndTeam(int groupId, RestrictionMode mode) {
        return new RestrictionAudience(List.of(StationUserType.TEAM), List.of(groupId), List.of(), List.of(), mode);
    }
}
