/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.members.service;

import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.auth.StationUserType;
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

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Which fields a reader reaches of other members, by role and by the groups they are in, on the member
 * screens and elsewhere.
 */
class FieldAccessTest extends RepositoryTestBase {
    private static final List<Integer> ACCOUNTS = new ArrayList<>();

    private static Station station;
    private static StationMember caretaker;
    private static StationMember writer;
    private static StationMember member;
    private static StationMember ward;
    private static ProfileField juleica;
    private static ProfileField shoeSize;
    private static ProfileField salary;
    private static ProfileField licence;

    @BeforeAll
    static void setup() {
        station = stationRepo.create("Field Access Station");
        caretaker = member("caretaker");
        writer = member("writer");
        member = member("member");
        ward = member("ward");
        stationMemberRepo.addManager(member.id(), ward.id());

        juleica = askedOf("Juleica", ProfileFieldScope.MEMBER);
        shoeSize = askedOf("Schuhgröße", ProfileFieldScope.MEMBER);
        salary = askedOf("Aufwandsentschädigung", ProfileFieldScope.MANAGER);
        licence = profileFieldRepo.create(
                station.id(), "Führerschein", FieldType.TEXT, ProfileFieldConfig.parse("{}"), false, false, null);
        var drivers = memberGroupRepo.create(station.id(), "Fahrer");
        profileFieldRepo.assignToGroup(licence.id(), drivers.id(), 0, null, null, null);

        var youth = memberGroupRepo.create(station.id(), "Jugendleitung");
        memberGroupRepo.addMember(youth.id(), caretaker.id());
        var board = memberGroupRepo.create(station.id(), "Vorstand");
        memberGroupRepo.addMember(board.id(), writer.id());
        fieldCareRepo.replaceForField(
                juleica.id(), Map.of(youth.id(), FieldCareAccess.READ, board.id(), FieldCareAccess.EDIT));
        fieldCareRepo.replaceForField(salary.id(), Map.of(board.id(), FieldCareAccess.READ));
        fieldCareRepo.replaceForField(licence.id(), Map.of(youth.id(), FieldCareAccess.EDIT));
    }

    @AfterAll
    static void cleanup() {
        stationRepo.delete(station.id());
        ACCOUNTS.forEach(accountRepo::delete);
    }

    /** On the member screens a lister reads what their groups look after, and nothing their role opens. */
    @Test
    void aListerReadsOnlyWhatTheirGroupsLookAfter() {
        var reader = onMemberScreens(caretaker, StationPermission.USER, StationPermission.MEMBER_LIST);

        assertEquals(Set.of(juleica.id(), licence.id()), fieldAccess.readableFieldIds(reader));
        assertEquals(Set.of(licence.id()), fieldAccess.editableFieldIds(reader));
    }

    /** A reader of the register reads every field of everybody on the member screens, whoever it is asked of. */
    @Test
    void aReaderOfTheRegisterReadsEveryField() {
        var reader = onMemberScreens(
                member, StationPermission.USER, StationPermission.MEMBER_LIST, StationPermission.MEMBER_READ);

        assertTrue(fieldAccess.readable(reader).reads(salary.id(), member.id()));
        assertEquals(
                List.of("Aufwandsentschädigung", "Führerschein", "Juleica", "Schuhgröße"),
                fieldAccess.readableFields(reader).stream()
                        .map(ProfileField::name)
                        .toList(),
                "by name, each once");
    }

    /**
     * A caretaker exports what their groups look after and nothing more, even where they read the whole register;
     * the right to export members opens everything they read, and without either there is no export.
     */
    @Test
    void aCaretakerExportsOnlyWhatTheirGroupsLookAfter() {
        var reading = fieldAccess.exporterFor(
                stationSession(writer, StationPermission.MEMBER_LIST, StationPermission.MEMBER_READ));
        assertEquals(Set.of(juleica.id(), salary.id()), fieldAccess.readableFieldIds(reading.orElseThrow()));
        assertFalse(reading.orElseThrow().holds(StationPermission.MEMBER_READ));

        var exporting = fieldAccess.exporterFor(stationSession(
                writer, StationPermission.MEMBER_LIST, StationPermission.MEMBER_READ, StationPermission.MEMBER_EXPORT));
        assertTrue(
                fieldAccess.readableFieldIds(exporting.orElseThrow()).containsAll(Set.of(shoeSize.id(), licence.id())));

        assertTrue(fieldAccess
                .exporterFor(stationSession(member, StationPermission.MEMBER_LIST, StationPermission.MEMBER_READ))
                .isEmpty());
    }

    /** Elsewhere the role opens its fields as it always did, without the right to read the register. */
    @Test
    void elsewhereTheRoleOpensItsFieldsAsBefore() {
        var reader = new FieldReader(station.id(), caretaker.id(), Set.of(StationPermission.USER), false);

        assertEquals(Set.of(juleica.id(), shoeSize.id()), fieldAccess.readableFieldIds(reader));
    }

    /** Looking after a field opens nothing to somebody who may not list members at all. */
    @Test
    void careOpensNothingWithoutTheRightToListMembers() {
        var reader = onMemberScreens(caretaker, StationPermission.USER);

        assertTrue(fieldAccess.readableFieldIds(reader).isEmpty());
        assertTrue(fieldAccess.editableFieldIds(reader).isEmpty());
        assertFalse(fieldAccess.mayReadAnswersOf(stationSession(caretaker, StationPermission.USER), member.id()));
    }

    /** Whoever edits the register writes every field of the station. */
    @Test
    void anEditorOfTheRegisterWritesEveryField() {
        var reader = onMemberScreens(member, StationPermission.MEMBER_EDIT);

        assertTrue(fieldAccess
                .editableFieldIds(reader)
                .containsAll(Set.of(juleica.id(), shoeSize.id(), salary.id(), licence.id())));
    }

    /**
     * A lister reaches a member's answers only where a field their groups look after is asked of that
     * member, and writes them only where they look after such a field with writing.
     */
    @Test
    void aListerReachesTheMembersAFieldTheyLookAfterIsAskedOf() {
        var lister = stationSession(caretaker, StationPermission.MEMBER_LIST);
        var reader = FieldReader.onMemberScreens(lister);

        assertEquals(Set.of(juleica.id()), fieldAccess.caredFieldIdsAskedOf(reader, member.id(), false));
        assertTrue(
                fieldAccess.caredFieldIdsAskedOf(reader, member.id(), true).isEmpty(),
                "the licence is not asked of them");
        assertTrue(fieldAccess.mayReadAnswersOf(lister, member.id()));
        assertFalse(fieldAccess.mayWriteAnswersOf(lister, member.id()));

        var boardMember = stationSession(writer, StationPermission.MEMBER_LIST);
        assertTrue(fieldAccess.mayWriteAnswersOf(boardMember, member.id()));
    }

    /**
     * A field opened by a group alone reaches the answers of the members it is asked of, and nobody
     * else's; a field the role opens reaches everybody's, as before.
     */
    @Test
    void aLookedAfterFieldReachesOnlyTheMembersItIsAskedOf() {
        var lister = onMemberScreens(caretaker, StationPermission.MEMBER_LIST);
        var team = member("team");
        stationMemberRepo.setUserType(team.id(), StationUserType.TEAM);

        var readable = fieldAccess.readable(lister);

        assertTrue(readable.reads(juleica.id(), member.id()));
        assertFalse(readable.reads(juleica.id(), team.id()), "the field is not asked of the team");
        assertFalse(readable.reads(licence.id(), member.id()), "nor is the licence asked outside the drivers");
        assertEquals(Set.of(juleica.id()), readable.idsOf(member.id()));

        var elsewhere = fieldAccess.readable(
                new FieldReader(station.id(), caretaker.id(), Set.of(StationPermission.USER), false));
        assertTrue(elsewhere.reads(shoeSize.id(), team.id()), "what the role opens is read of everybody");
    }

    /** The member themselves and whoever acts for them keep their way in, whatever the groups look after. */
    @Test
    void theMemberAndTheirGuardianKeepTheirWayIn() {
        var guardian = stationSession(member, StationPermission.USER);

        assertTrue(fieldAccess.mayReadAnswersOf(guardian, member.id()));
        assertTrue(fieldAccess.mayReadAnswersOf(guardian, ward.id()));
        assertTrue(fieldAccess.mayWriteAnswersOf(guardian, ward.id()));
        assertFalse(fieldAccess.mayReadAnswersOf(guardian, caretaker.id()));
        assertTrue(fieldAccess.mayReadAnswersOf(stationSession(caretaker, StationPermission.MEMBER_READ), ward.id()));
        assertTrue(fieldAccess.mayWriteAnswersOf(stationSession(caretaker, StationPermission.MEMBER_EDIT), ward.id()));
    }

    private static FieldReader onMemberScreens(StationMember reader, StationPermission... permissions) {
        return new FieldReader(station.id(), reader.id(), Set.of(permissions), true);
    }

    private static StationMember member(String name) {
        var account = accountRepo.create("field-access-" + name + "@test.com", name, "Member");
        ACCOUNTS.add(account.id());
        var created = stationMemberRepo.create(station.id(), account.id());
        stationMemberRepo.setUserType(created.id(), StationUserType.MEMBER);
        return created;
    }

    private static ProfileField askedOf(String name, ProfileFieldScope role) {
        var field = profileFieldRepo.create(
                station.id(), name, FieldType.TEXT, ProfileFieldConfig.parse("{}"), false, false, null);
        profileFieldRepo.assignToRole(field.id(), role, 0, null, null, null);
        return field;
    }
}
