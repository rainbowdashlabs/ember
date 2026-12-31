/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.members.service;

import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.auth.StationUserType;
import dev.chojo.ember.feature.account.entity.Account;
import dev.chojo.ember.feature.members.entity.FieldCareAccess;
import dev.chojo.ember.feature.members.entity.MemberTable;
import dev.chojo.ember.feature.members.entity.MemberTableCellType;
import dev.chojo.ember.feature.members.entity.MemberTableColumn;
import dev.chojo.ember.feature.members.entity.MemberTableColumnKind;
import dev.chojo.ember.feature.members.entity.MemberTablePeople;
import dev.chojo.ember.feature.members.entity.MemberTableQuestion;
import dev.chojo.ember.feature.members.entity.ProfileFieldConfig;
import dev.chojo.ember.feature.members.entity.ProfileFieldScope;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.question.FieldType;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.node.BooleanNode;
import tools.jackson.databind.node.StringNode;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * What a table of people shows, and to whom.
 *
 * <p>The whole point of drawing the table in one place is that the answer to the second question is
 * worked out once. A question the station asks only of its team is on the sheet for somebody who
 * keeps the register and absent for somebody who merely may read it, and absent means gone rather
 * than blank: a column of blanks shows that something was withheld about these people in particular.
 */
class MemberTableServiceTest extends RepositoryTestBase {
    private static MemberTableService service;
    private static Station station;
    private static StationMember member;
    private static int openFieldId;
    private static int teamFieldId;

    @BeforeAll
    static void setup() {
        service = new MemberTableService(profileFieldRepo, stationMemberRepo, fieldAccess);
        station = stationRepo.create("TabellenWache");
        Account account = accountRepo.create("tabelle@test.com", "Toni", "Tabelle");
        member = stationMemberRepo.create(station.id(), account.id());

        var open = profileFieldRepo.create(
                station.id(), "Schuhgröße", FieldType.TEXT, ProfileFieldConfig.parse("{}"), false, false, null);
        profileFieldRepo.assignToRole(open.id(), ProfileFieldScope.MEMBER, 0, null, null, null);
        profileFieldRepo.setValue(member.id(), open.id(), StringNode.valueOf("43"));
        openFieldId = open.id();

        var team = profileFieldRepo.create(
                station.id(), "Ausweisnummer", FieldType.TEXT, ProfileFieldConfig.parse("{}"), false, false, null);
        profileFieldRepo.assignToRole(team.id(), ProfileFieldScope.TEAM, 0, null, null, null);
        profileFieldRepo.setValue(member.id(), team.id(), StringNode.valueOf("A-4711"));
        teamFieldId = team.id();
    }

    private static MemberTablePeople thisMember() {
        return MemberTablePeople.of(List.of(member.id()));
    }

    private static List<MemberTableColumn> bothQuestions() {
        return List.of(
                MemberTableColumn.builtin("name"),
                MemberTableColumn.profileField(openFieldId),
                MemberTableColumn.profileField(teamFieldId));
    }

    /** Somebody who keeps the register sees what the station asked of its team. */
    private static FieldReader reader(StationPermission... permissions) {
        return new FieldReader(station.id(), member.id(), Set.of(permissions), false);
    }

    @Test
    void whoeverKeepsTheRegisterFindsTheQuestionsMeantForThem() {
        var table = service.build(
                station,
                thisMember(),
                bothQuestions(),
                reader(StationPermission.USER, StationPermission.MEMBER_MANAGER),
                java.util.Map.of());

        var labels = table.columns().stream().map(c -> c.label()).toList();
        assertTrue(labels.contains("Ausweisnummer"), "a question asked of the team reaches whoever keeps the register");
        assertEquals(1, table.rows().size());
        assertTrue(table.rows().getFirst().values().contains("A-4711"), "and so does the answer to it");
    }

    /**
     * A plain member does not, and the column is gone rather than empty.
     *
     * <p>This is the half that matters. A table that answered with the column and no values would
     * show the room that there is an identity card number and that it was kept from them, which about
     * a named person is itself worth keeping quiet.
     */
    @Test
    void aPlainMemberFindsNoTraceOfIt() {
        var table = service.build(
                station, thisMember(), bothQuestions(), reader(StationPermission.USER), java.util.Map.of());

        var labels = table.columns().stream().map(c -> c.label()).toList();
        assertTrue(labels.contains("Schuhgröße"), "what is asked of everybody is still there");
        assertFalse(labels.contains("Ausweisnummer"), "and what is not is not a column at all");
        assertEquals(labels.size(), table.rows().getFirst().values().size(), "every row is as wide as the header");
        assertFalse(
                table.rows().getFirst().values().contains("A-4711"),
                "the answer does not travel under another column either");
    }

    /** Asking for a question by id is not a way around the scopes. */
    @Test
    void namingTheQuestionOutrightChangesNothing() {
        var table = service.build(
                station,
                thisMember(),
                List.of(MemberTableColumn.profileField(teamFieldId)),
                reader(StationPermission.USER),
                java.util.Map.of());

        assertTrue(table.columns().isEmpty(), "a question they may not read is no column, however it is asked for");
        assertTrue(table.rows().getFirst().values().isEmpty(), "and the row has nothing in it");
    }

    /** The columns a picker offers are the columns the table will draw, or a station learns to distrust it. */
    @Test
    void whatIsOfferedIsWhatIsDrawn() {
        var offeredToTeam = service.offerableColumns(reader(StationPermission.USER, StationPermission.MEMBER_MANAGER));
        var offeredToMember = service.offerableColumns(reader(StationPermission.USER));

        assertTrue(
                offeredToTeam.stream().anyMatch(c -> "Ausweisnummer".equals(c.label())),
                "the question is offered to whoever may read it");
        assertFalse(
                offeredToMember.stream().anyMatch(c -> "Ausweisnummer".equals(c.label())),
                "and never offered to somebody the table would drop it for");
    }

    /**
     * A field the reader's group looks after is a column for them, with the answers of the members it
     * is asked of and blanks for everybody else; without the right to list members it is no column.
     */
    @Test
    void aLookedAfterFieldIsAColumnForTheMembersItIsAskedOf() {
        var asked = stationMemberRepo.create(
                station.id(),
                accountRepo
                        .create("table-care-asked@test.com", "Asked", "Member")
                        .id());
        var other = stationMemberRepo.create(
                station.id(),
                accountRepo
                        .create("table-care-other@test.com", "Other", "Member")
                        .id());
        var keeper = stationMemberRepo.create(
                station.id(),
                accountRepo
                        .create("table-care-keeper@test.com", "Keeper", "Member")
                        .id());
        var drivers = memberGroupRepo.create(station.id(), "Tabellen-Fahrer");
        memberGroupRepo.addMember(drivers.id(), asked.id());
        var keepers = memberGroupRepo.create(station.id(), "Tabellen-Pflege");
        memberGroupRepo.addMember(keepers.id(), keeper.id());
        var licence = profileFieldRepo.create(
                station.id(),
                "Tabellen-Führerschein",
                FieldType.TEXT,
                ProfileFieldConfig.parse("{}"),
                false,
                false,
                null);
        profileFieldRepo.assignToGroup(licence.id(), drivers.id(), 0, null, null, null);
        profileFieldRepo.setValue(asked.id(), licence.id(), StringNode.valueOf("C"));
        profileFieldRepo.setValue(other.id(), licence.id(), StringNode.valueOf("B"));
        fieldCareRepo.replaceForField(licence.id(), Map.of(keepers.id(), FieldCareAccess.READ));

        var lister = new FieldReader(station.id(), keeper.id(), Set.of(StationPermission.MEMBER_LIST), true);
        var table = service.build(
                station,
                MemberTablePeople.of(List.of(asked.id(), other.id())),
                List.of(MemberTableColumn.profileField(licence.id())),
                lister,
                Map.of());

        assertEquals(List.of("C"), table.rows().get(0).values());
        assertEquals(List.of(""), table.rows().get(1).values(), "the field is not asked of them");
        var withoutList = new FieldReader(station.id(), keeper.id(), Set.of(StationPermission.USER), false);
        assertTrue(service.build(
                        station,
                        MemberTablePeople.of(List.of(asked.id())),
                        List.of(MemberTableColumn.profileField(licence.id())),
                        withoutList,
                        Map.of())
                .columns()
                .isEmpty());

        profileFieldRepo.delete(licence.id());
        memberGroupRepo.delete(drivers.id());
        memberGroupRepo.delete(keepers.id());
    }

    /**
     * On the member screens a reader who may only list members is offered and drawn the name and the kind of
     * member, never the register's other columns, and nobody who has left.
     */
    @Test
    void aListerHasNameAndTypeOfTodaysMembersOnly() {
        var left = stationMemberRepo.create(
                station.id(),
                accountRepo
                        .create("table-lister-left@test.com", "Left", "Member")
                        .id());
        stationMemberRepo.setFormer(left.id(), true);
        var lister = new FieldReader(station.id(), member.id(), Set.of(StationPermission.MEMBER_LIST), true);

        var offered = service.offerableColumns(lister).stream()
                .filter(column -> column.kind() == MemberTableColumnKind.BUILTIN)
                .map(MemberTable.MemberTableHeader::key)
                .toList();
        assertEquals(List.of("name", "firstName", "lastName", "memberType"), offered);

        var table = service.build(
                station,
                MemberTablePeople.of(List.of(member.id(), left.id())),
                List.of(MemberTableColumn.builtin("name"), MemberTableColumn.builtin("email")),
                lister,
                Map.of());
        assertEquals(1, table.columns().size(), "the email is not theirs");
        assertEquals(
                List.of(member.id()),
                table.rows().stream().map(MemberTable.MemberTableRow::memberId).toList());

        var reader = new FieldReader(
                station.id(), member.id(), Set.of(StationPermission.MEMBER_LIST, StationPermission.MEMBER_READ), true);
        assertEquals(
                2,
                service.build(
                                station,
                                MemberTablePeople.of(List.of(member.id(), left.id())),
                                List.of(MemberTableColumn.builtin("name"), MemberTableColumn.builtin("email")),
                                reader,
                                Map.of())
                        .rows()
                        .size(),
                "a reader of the register keeps everybody and every column");
    }

    /** Every column shows what it holds, so a screen never has to guess a date from how its cells read. */
    @Test
    void everyColumnSaysWhatItHolds() {
        var table = service.build(
                station,
                thisMember(),
                List.of(
                        MemberTableColumn.builtin("name"),
                        MemberTableColumn.builtin("joinDate"),
                        MemberTableColumn.builtin("memberType")),
                reader(StationPermission.USER),
                Map.of());

        var types = table.columns().stream()
                .map(MemberTable.MemberTableHeader::type)
                .toList();
        assertEquals(List.of(MemberTableCellType.TEXT, MemberTableCellType.DATE, MemberTableCellType.ENUM), types);
    }

    private static List<String> valuesOf(String... builtinKeys) {
        var columns = java.util.Arrays.stream(builtinKeys)
                .map(MemberTableColumn::builtin)
                .toList();
        var table = service.build(station, thisMember(), columns, reader(StationPermission.USER), Map.of());
        return table.rows().getFirst().values();
    }

    /**
     * What a membership shows about somebody without anybody having asked a question.
     *
     * <p>These are not guarded by the field scopes, because they are not the station's questions: a
     * reader who may see the person at all may see their name and what kind of member they are.
     */
    @Test
    void theBuiltinsSayWhatTheMembershipHolds() {
        var values = valuesOf("name", "memberType", "groups", "tags", "email", "joinDate");

        assertEquals(6, values.size());
        assertTrue(values.getFirst().contains("Toni"), "the name is the name");
        assertEquals(StationUserType.MEMBER.name(), values.get(1), "the kind travels as itself, not as a word");
        assertEquals("", values.get(2), "somebody in no group has nothing there");
        assertEquals("", values.get(3), "and nothing where they carry no tags");
        assertTrue(values.get(4).contains("@"), "the address is the address");
    }

    /** The two halves of a name are columns of their own, as they are stored. */
    @Test
    void theHalvesOfANameAreColumnsOfTheirOwn() {
        assertEquals(List.of("Toni", "Tabelle"), valuesOf("firstName", "lastName"));
    }

    /**
     * On the member screens a field asked only of guardians is a column for whoever reads the register, and
     * keeps its header where nobody on the table answered it.
     */
    @Test
    void aFieldNobodyAnsweredKeepsItsHeaderForAReaderOfTheRegister() {
        var phone = profileFieldRepo.create(
                station.id(), "Mobilnummer", FieldType.TEXT, ProfileFieldConfig.parse("{}"), false, false, null);
        profileFieldRepo.assignToRole(phone.id(), ProfileFieldScope.GUARDIAN, 0, null, null, null);
        var reader = new FieldReader(station.id(), member.id(), Set.of(StationPermission.MEMBER_READ), true);

        var table = service.build(
                station, thisMember(), List.of(MemberTableColumn.profileField(phone.id())), reader, Map.of());

        assertEquals("Mobilnummer", table.columns().getFirst().label());
        assertEquals(List.of(""), table.rows().getFirst().values());
        profileFieldRepo.delete(phone.id());
    }

    /** A key nothing answers to is no column, rather than a column of nothing. */
    @Test
    void anUnknownBuiltinIsNoColumn() {
        var table = service.build(
                station,
                thisMember(),
                List.of(MemberTableColumn.builtin("erfundeneSpalte")),
                reader(StationPermission.USER),
                Map.of());

        assertTrue(table.columns().isEmpty());
    }

    /** A column naming nothing at all is dropped before anything tries to read it. */
    @Test
    void aColumnNamingNothingIsDropped() {
        var table = service.build(
                station,
                thisMember(),
                List.of(new MemberTableColumn(MemberTableColumnKind.PROFILE_FIELD, null, null)),
                reader(StationPermission.USER, StationPermission.MEMBER_MANAGER),
                Map.of());

        assertTrue(table.columns().isEmpty(), "a question with no question behind it is not one");
    }

    /**
     * An appointment's own question is a column only where the appointment named it.
     *
     * <p>The table is drawn for the register too, and there is no appointment there to have asked
     * anything, so such a column simply has no label and falls away.
     */
    @Test
    void anAppointmentsQuestionNeedsAnAppointment() {
        var withoutAppointment = service.build(
                station,
                thisMember(),
                List.of(MemberTableColumn.registrationField(4711)),
                reader(StationPermission.USER),
                Map.of());
        assertTrue(withoutAppointment.columns().isEmpty());

        var withAppointment = service.build(
                station,
                new MemberTablePeople(List.of(member.id()), Map.of(member.id(), Map.of(4711, "43")), Map.of()),
                List.of(MemberTableColumn.registrationField(4711)),
                reader(StationPermission.USER),
                Map.of(4711, new MemberTableQuestion("Schuhgröße", FieldType.NUMBER)));
        assertEquals("Schuhgröße", withAppointment.columns().getFirst().label());
        assertEquals(
                MemberTableCellType.NUMBER, withAppointment.columns().getFirst().type());
        assertEquals("43", withAppointment.rows().getFirst().values().getFirst());
    }

    /** Somebody the station does not have is not a row, whoever asked for them. */
    @Test
    void anUnknownPersonIsNoRow() {
        var table = service.build(
                station,
                MemberTablePeople.of(List.of(member.id(), 987654)),
                List.of(MemberTableColumn.builtin("name")),
                reader(StationPermission.USER),
                Map.of());

        assertEquals(1, table.rows().size());
    }

    /** A date is shown the way a date is written here, and an answer nobody gave stays empty. */
    @Test
    void aDateReadsAsADate() {
        var dateField = profileFieldRepo.create(
                station.id(), "Eintritt", FieldType.DATE, ProfileFieldConfig.parse("{}"), false, false, null);
        profileFieldRepo.assignToRole(dateField.id(), ProfileFieldScope.MEMBER, 0, null, null, null);
        profileFieldRepo.setValue(member.id(), dateField.id(), StringNode.valueOf("2026-03-09"));

        var table = service.build(
                station,
                thisMember(),
                List.of(MemberTableColumn.profileField(dateField.id())),
                reader(StationPermission.USER),
                Map.of());

        assertEquals("09.03.2026", table.rows().getFirst().values().getFirst());
    }

    /** A yes or no reads as a word, and an answer nobody gave stays empty rather than showing no. */
    @Test
    void aYesOrNoReadsAsAWord() {
        var flag = profileFieldRepo.create(
                station.id(), "Führerschein", FieldType.BOOLEAN, ProfileFieldConfig.parse("{}"), false, false, null);
        profileFieldRepo.assignToRole(flag.id(), ProfileFieldScope.MEMBER, 0, null, null, null);
        profileFieldRepo.setValue(member.id(), flag.id(), StringNode.valueOf("true"));

        var unanswered = profileFieldRepo.create(
                station.id(), "Anhänger", FieldType.BOOLEAN, ProfileFieldConfig.parse("{}"), false, false, null);
        profileFieldRepo.assignToRole(unanswered.id(), ProfileFieldScope.MEMBER, 0, null, null, null);

        var table = service.build(
                station,
                thisMember(),
                List.of(MemberTableColumn.profileField(flag.id()), MemberTableColumn.profileField(unanswered.id())),
                reader(StationPermission.USER),
                Map.of());

        var values = table.rows().getFirst().values();
        assertEquals("Ja", values.getFirst());
        assertEquals("", values.get(1), "a question nobody answered says nothing, rather than no");
    }

    /** A yes kept in any of its stored shapes is a yes, and a no is a no rather than whatever is not yes. */
    @Test
    void everyStoredShapeOfYesReadsAsYes() {
        var flag = profileFieldRepo.create(
                station.id(), "Atemschutz", FieldType.BOOLEAN, ProfileFieldConfig.parse("{}"), false, false, null);
        profileFieldRepo.assignToRole(flag.id(), ProfileFieldScope.MEMBER, 0, null, null, null);
        var column = List.of(MemberTableColumn.profileField(flag.id()));

        var printed = new java.util.ArrayList<String>();
        for (var stored :
                List.of(BooleanNode.TRUE, StringNode.valueOf("1"), StringNode.valueOf("true"), BooleanNode.FALSE)) {
            profileFieldRepo.setValue(member.id(), flag.id(), stored);
            printed.add(service.build(station, thisMember(), column, reader(StationPermission.USER), Map.of())
                    .rows()
                    .getFirst()
                    .values()
                    .getFirst());
        }

        assertEquals(List.of("Ja", "Ja", "Ja", "Nein"), printed);
    }

    /** A station that reads English gets its yes in English, on screen and in every export of the table. */
    @Test
    void aYesFollowsTheStationsLanguage() {
        var english = stationRepo.create("EnglishTableStation");
        stationRepo.updateLocale(english.id(), "en");
        var someone = stationMemberRepo.create(
                english.id(),
                accountRepo.create("english-table@test.com", "Eve", "English").id());
        var flag = profileFieldRepo.create(
                english.id(), "Driving licence", FieldType.BOOLEAN, ProfileFieldConfig.parse("{}"), false, false, null);
        profileFieldRepo.assignToRole(flag.id(), ProfileFieldScope.MEMBER, 0, null, null, null);
        profileFieldRepo.setValue(someone.id(), flag.id(), BooleanNode.TRUE);

        var table = service.build(
                stationRepo.findById(english.id()).orElseThrow(),
                MemberTablePeople.of(List.of(someone.id())),
                List.of(MemberTableColumn.profileField(flag.id())),
                elsewhere(english.id(), StationPermission.USER),
                Map.of());

        assertEquals("Yes", table.rows().getFirst().values().getFirst());
        stationRepo.delete(english.id());
    }

    /** A registration answer naming members prints their names, and one naming nobody known prints the number. */
    @Test
    void aRegistrationAnswerNamingMembersReadsByName() {
        var table = service.build(
                station,
                new MemberTablePeople(
                        List.of(member.id()),
                        Map.of(member.id(), Map.of(4712, "[" + member.id() + ",987654]")),
                        Map.of()),
                List.of(MemberTableColumn.registrationField(4712)),
                reader(StationPermission.USER),
                Map.of(4712, new MemberTableQuestion("Fahrer", FieldType.MEMBER_LIST)));

        var cell = table.rows().getFirst().values().getFirst();
        assertTrue(cell.contains("Toni") && cell.endsWith(", 987654"), cell);
    }

    /**
     * An answer that is not the shape its question expects is printed as it stands.
     *
     * <p>A question that was a line of text before somebody made it a date still holds whatever was
     * typed then, and a table that threw its hands up at one cell would take the whole sheet with it.
     */
    @Test
    void ananswerOfTheWrongShapeIsPrintedAsItIs() {
        var date = profileFieldRepo.create(
                station.id(), "Seit wann", FieldType.DATE, ProfileFieldConfig.parse("{}"), false, false, null);
        profileFieldRepo.assignToRole(date.id(), ProfileFieldScope.MEMBER, 0, null, null, null);
        profileFieldRepo.setValue(member.id(), date.id(), StringNode.valueOf("schon lange"));

        var table = service.build(
                station,
                thisMember(),
                List.of(MemberTableColumn.profileField(date.id())),
                reader(StationPermission.USER),
                Map.of());

        assertEquals("schon lange", table.rows().getFirst().values().getFirst());
    }

    /** An age whose question counts from nothing has nothing to count, and shows that quietly. */
    @Test
    void anAgeCountingFromNothingIsEmpty() {
        var age = profileFieldRepo.create(
                station.id(), "Alter ohne Quelle", FieldType.AGE, ProfileFieldConfig.parse("{}"), false, false, null);
        profileFieldRepo.assignToRole(age.id(), ProfileFieldScope.MEMBER, 0, null, null, null);

        var table = service.build(
                station,
                thisMember(),
                List.of(MemberTableColumn.profileField(age.id())),
                reader(StationPermission.USER),
                Map.of());

        assertEquals("", table.rows().getFirst().values().getFirst());
    }

    /**
     * How old somebody is, worked out rather than read.
     *
     * <p>Nothing stores an age: the question holds the day somebody was born and the age is counted
     * wherever it is shown, so choosing the age column reads the date behind it and prints neither it
     * nor a number that was true once.
     */
    @Test
    void anAgeIsCountedFromTheDayBehindIt() {
        var born = profileFieldRepo.create(
                station.id(), "Geburtstag", FieldType.BIRTH_DATE, ProfileFieldConfig.parse("{}"), false, false, null);
        profileFieldRepo.assignToRole(born.id(), ProfileFieldScope.MEMBER, 0, null, null, null);
        profileFieldRepo.setValue(member.id(), born.id(), StringNode.valueOf("2000-01-01"));

        var age = profileFieldRepo.create(
                station.id(),
                "Alter",
                FieldType.AGE,
                ProfileFieldConfig.parse("{\"sourceFieldId\":" + born.id() + "}"),
                false,
                false,
                null);
        profileFieldRepo.assignToRole(age.id(), ProfileFieldScope.MEMBER, 0, null, null, null);

        var table = service.build(
                station,
                thisMember(),
                List.of(MemberTableColumn.profileField(age.id())),
                reader(StationPermission.USER),
                Map.of());

        int expected = LocalDate.now().getYear() - 2000;
        assertEquals(String.valueOf(expected), table.rows().getFirst().values().getFirst());
    }

    /** An expiry date is printed as the day it is, and read back as a date, never as the stored text. */
    @Test
    void anExpiryDateIsDrawnAsADay() {
        var firstAid = profileFieldRepo.create(
                station.id(),
                "Erste Hilfe gültig bis",
                FieldType.EXPIRY_DATE,
                ProfileFieldConfig.parse("{}"),
                false,
                false,
                null);
        profileFieldRepo.assignToRole(firstAid.id(), ProfileFieldScope.MEMBER, 0, null, null, null);
        profileFieldRepo.setValue(member.id(), firstAid.id(), StringNode.valueOf("2027-03-31"));

        var table = service.build(
                station,
                thisMember(),
                List.of(MemberTableColumn.profileField(firstAid.id())),
                reader(StationPermission.USER),
                Map.of());

        assertEquals(MemberTableCellType.DATE, table.columns().getFirst().type());
        assertEquals("31.03.2027", table.rows().getFirst().values().getFirst());
    }
}
