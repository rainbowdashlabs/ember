/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.members.repository;

import dev.chojo.ember.api.auth.StationUserType;
import dev.chojo.ember.feature.account.entity.Account;
import dev.chojo.ember.feature.members.entity.FieldCare;
import dev.chojo.ember.feature.members.entity.FieldCareAccess;
import dev.chojo.ember.feature.members.entity.ProfileField;
import dev.chojo.ember.feature.members.entity.ProfileFieldConfig;
import dev.chojo.ember.feature.members.entity.ProfileFieldScope;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.question.FieldType;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FieldCareRepositoryTest extends RepositoryTestBase {
    private static Station station;
    private static Station other;
    private static Account account;
    private static StationMember member;

    @BeforeAll
    static void setup() {
        station = stationRepo.create("Field Care Station");
        other = stationRepo.create("Field Care Elsewhere");
        account = accountRepo.create("field-care@test.com", "Field", "Care");
        member = stationMemberRepo.create(station.id(), account.id());
    }

    @AfterAll
    static void cleanup() {
        stationRepo.delete(station.id());
        stationRepo.delete(other.id());
        accountRepo.delete(account.id());
    }

    /** A replace writes exactly what it is given and drops what was there before. */
    @Test
    void replacingSetsExactlyTheGivenGroups() {
        var field = field(station.id(), "Juleica");
        var youth = memberGroupRepo.create(station.id(), "Jugendleitung");
        var board = memberGroupRepo.create(station.id(), "Vorstand");

        fieldCareRepo.replaceForField(field.id(), Map.of(youth.id(), FieldCareAccess.READ));
        fieldCareRepo.replaceForField(
                field.id(), ordered(youth.id(), FieldCareAccess.EDIT, board.id(), FieldCareAccess.READ));

        assertEquals(
                Map.of(youth.id(), FieldCareAccess.EDIT, board.id(), FieldCareAccess.READ),
                fieldCareRepo.findByField(field.id()).stream()
                        .collect(Collectors.toMap(FieldCare::groupId, FieldCare::access)));
        assertEquals(
                List.of(new FieldCare(field.id(), youth.id(), FieldCareAccess.EDIT)),
                fieldCareRepo.findByGroup(youth.id()));
        assertEquals(
                2,
                fieldCareRepo.findByStation(station.id()).stream()
                        .filter(care -> care.fieldId() == field.id())
                        .count());

        fieldCareRepo.replaceForField(field.id(), Map.of());
        assertTrue(fieldCareRepo.findByField(field.id()).isEmpty(), "an empty replace clears the field");

        profileFieldRepo.delete(field.id());
        memberGroupRepo.delete(youth.id());
        memberGroupRepo.delete(board.id());
    }

    /** A group of another station never looks after a field, whatever the caller sends. */
    @Test
    void aGroupOfAnotherStationIsLeftOut() {
        var field = field(station.id(), "Atemschutz");
        var foreign = memberGroupRepo.create(other.id(), "Fremde Gruppe");

        fieldCareRepo.replaceForField(field.id(), Map.of(foreign.id(), FieldCareAccess.EDIT));

        assertTrue(fieldCareRepo.findByField(field.id()).isEmpty());

        var foreignField = field(other.id(), "Fremdes Feld");
        fieldCareRepo.replaceForField(foreignField.id(), Map.of(foreign.id(), FieldCareAccess.READ));
        assertEquals(
                List.of(new FieldCare(foreignField.id(), foreign.id(), FieldCareAccess.READ)),
                fieldCareRepo.findByStation(other.id()));
        assertTrue(fieldCareRepo.findByStation(station.id()).stream()
                .noneMatch(care -> care.fieldId() == foreignField.id()));

        profileFieldRepo.delete(field.id());
        profileFieldRepo.delete(foreignField.id());
        memberGroupRepo.delete(foreign.id());
    }

    /** A member reaches what the groups they are in look after, and nothing of the other groups. */
    @Test
    void aMemberReachesWhatTheirGroupsLookAfter() {
        var field = field(station.id(), "Führerschein");
        var unrelated = field(station.id(), "Schuhgröße");
        var drivers = memberGroupRepo.create(station.id(), "Fahrer");
        var stores = memberGroupRepo.create(station.id(), "Kleiderkammer");
        memberGroupRepo.addMember(drivers.id(), member.id());
        fieldCareRepo.replaceForField(field.id(), Map.of(drivers.id(), FieldCareAccess.EDIT));
        fieldCareRepo.replaceForField(unrelated.id(), Map.of(stores.id(), FieldCareAccess.READ));

        assertEquals(
                List.of(new FieldCare(field.id(), drivers.id(), FieldCareAccess.EDIT)),
                fieldCareRepo.findOfMember(member.id()));
        assertEquals(List.of(member.id()), fieldCareRepo.findMembersWriting(field.id()));
        assertTrue(fieldCareRepo.findMembersWriting(unrelated.id()).isEmpty(), "a reading group writes nothing");

        memberGroupRepo.delete(drivers.id());
        assertTrue(fieldCareRepo.findOfMember(member.id()).isEmpty(), "the rows go with the group");
        profileFieldRepo.delete(field.id());
        assertTrue(fieldCareRepo.findByStation(station.id()).stream().noneMatch(care -> care.fieldId() == field.id()));
        profileFieldRepo.delete(unrelated.id());
        memberGroupRepo.delete(stores.id());
    }

    /** A field is asked of the members of its role and of its groups, and of nobody else. */
    @Test
    void aFieldIsAskedOfItsRoleAndItsGroups() {
        var byRole = field(station.id(), "Größe");
        profileFieldRepo.assignToRole(byRole.id(), ProfileFieldScope.MEMBER, 0, null, null, null);
        var byGroup = field(station.id(), "Klasse");
        var drivers = memberGroupRepo.create(station.id(), "Fahrdienst");
        profileFieldRepo.assignToGroup(byGroup.id(), drivers.id(), 0, null, null, null);
        var nobody = field(station.id(), "Niemand");
        stationMemberRepo.setUserType(member.id(), StationUserType.MEMBER);

        assertEquals(
                Map.of(byRole.id(), Set.of(member.id())),
                fieldCareRepo.membersAskedOf(List.of(byRole.id(), byGroup.id(), nobody.id())));
        memberGroupRepo.addMember(drivers.id(), member.id());
        assertEquals(
                Set.of(member.id()),
                fieldCareRepo.membersAskedOf(List.of(byGroup.id())).get(byGroup.id()));
        assertEquals(Map.of(), fieldCareRepo.membersAskedOf(List.of()));

        profileFieldRepo.delete(byRole.id());
        profileFieldRepo.delete(byGroup.id());
        profileFieldRepo.delete(nobody.id());
        memberGroupRepo.delete(drivers.id());
    }

    private static ProfileField field(int stationId, String name) {
        return profileFieldRepo.create(
                stationId, name, FieldType.TEXT, ProfileFieldConfig.parse("{}"), false, false, null);
    }

    private static Map<Integer, FieldCareAccess> ordered(
            int first, FieldCareAccess firstAccess, int second, FieldCareAccess secondAccess) {
        var map = new LinkedHashMap<Integer, FieldCareAccess>();
        map.put(first, firstAccess);
        map.put(second, secondAccess);
        return map;
    }
}
