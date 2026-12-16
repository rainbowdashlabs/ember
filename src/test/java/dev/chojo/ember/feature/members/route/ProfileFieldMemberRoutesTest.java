/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.members.route;

import dev.chojo.ember.api.RouteHarness;
import dev.chojo.ember.api.TestSessions;
import dev.chojo.ember.api.UserSession;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.auth.StationUserType;
import dev.chojo.ember.api.refusal.GeneralRefusal;
import dev.chojo.ember.api.refusal.MemberRefusal;
import dev.chojo.ember.feature.members.entity.FieldCare;
import dev.chojo.ember.feature.members.entity.FieldCareAccess;
import dev.chojo.ember.feature.members.entity.FieldOrigin;
import dev.chojo.ember.feature.members.entity.ProfileFieldConfig;
import dev.chojo.ember.feature.members.entity.ProfileWriter;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.members.repository.FieldCareRepository;
import dev.chojo.ember.feature.members.repository.ProfileFieldRepository;
import dev.chojo.ember.feature.members.repository.StationMemberRepository;
import dev.chojo.ember.feature.members.service.FieldAccess;
import dev.chojo.ember.feature.members.service.GuardianPolicy;
import dev.chojo.ember.feature.members.service.ProfileFieldService;
import dev.chojo.ember.feature.members.service.ProfileFieldService.MergedField;
import dev.chojo.ember.feature.members.service.ProfileFieldService.MergedValue;
import dev.chojo.ember.feature.members.service.StationMemberService;
import dev.chojo.ember.feature.question.FieldType;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static dev.chojo.ember.api.RouteHarness.PREFIX;
import static dev.chojo.ember.api.RouteHarness.body;
import static dev.chojo.ember.api.RouteHarness.json;
import static dev.chojo.ember.api.RouteHarness.refusalOf;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The answers of one member are only read for a member of the caller's station, and only read and
 * written by the member themselves, their guardian or somebody the station lets read or edit members.
 */
class ProfileFieldMemberRoutesTest {
    private static final int STATION = 3;
    private static final int OTHER_MEMBER = 7;
    private static final int FOREIGN_MEMBER = 8;
    private static final int WARD = 9;
    private static final int JULEICA = 21;
    private static final int FIRST_AID = 22;
    private static final int ADDRESS = 23;
    private static final int UNASKED = 10;

    private final StationMemberService members = mock(StationMemberService.class);
    private final StationMemberRepository memberRepository = mock(StationMemberRepository.class);
    private final ProfileFieldService fields = mock(ProfileFieldService.class);
    private final FieldCareRepository care = mock(FieldCareRepository.class);
    private final RouteHarness harness = RouteHarness.serving(new ProfileFieldRoutes(
            fields,
            members,
            new FieldAccess(mock(ProfileFieldRepository.class), care, fields, new GuardianPolicy(memberRepository))));

    ProfileFieldMemberRoutesTest() {
        when(members.findById(OTHER_MEMBER)).thenReturn(Optional.of(member(OTHER_MEMBER, STATION)));
        when(members.findById(FOREIGN_MEMBER)).thenReturn(Optional.of(member(FOREIGN_MEMBER, 99)));
        when(members.findById(WARD)).thenReturn(Optional.of(member(WARD, STATION)));
        when(members.findById(UNASKED)).thenReturn(Optional.of(member(UNASKED, STATION)));
        when(members.findById(TestSessions.MEMBER_ID)).thenReturn(Optional.of(member(TestSessions.MEMBER_ID, STATION)));
        when(memberRepository.findManaged(TestSessions.MEMBER_ID)).thenReturn(List.of(member(WARD, STATION)));
        when(care.findOfMember(TestSessions.MEMBER_ID))
                .thenReturn(List.of(
                        new FieldCare(JULEICA, 4, FieldCareAccess.EDIT),
                        new FieldCare(FIRST_AID, 4, FieldCareAccess.READ)));
        when(fields.findApplicableFields(OTHER_MEMBER))
                .thenReturn(List.of(field(JULEICA, ADDRESS), field(FIRST_AID, null), field(ADDRESS, null)));
        when(fields.findValues(OTHER_MEMBER))
                .thenReturn(List.of(
                        new MergedValue(JULEICA, "\"2027-01-01\"", FieldOrigin.STATION),
                        new MergedValue(FIRST_AID, "\"2026-05-05\"", FieldOrigin.STATION),
                        new MergedValue(ADDRESS, "\"Hauptstraße 1\"", FieldOrigin.STATION)));
    }

    private static MergedField field(int id, Integer shownIf) {
        return new MergedField(
                id,
                "#" + id,
                FieldType.DATE,
                ProfileFieldConfig.parse("{}"),
                false,
                0,
                null,
                false,
                null,
                FieldOrigin.STATION,
                false,
                shownIf,
                null,
                false);
    }

    private static StationMember member(int id, int stationId) {
        return new StationMember(id, stationId, null, 1, false, null, "Mara", StationUserType.MEMBER, null);
    }

    private int read(UserSession session, int memberId) {
        var answered = harness.request(
                client -> client.get(PREFIX + "/station-members/" + memberId + "/profile", harness.as(session)));
        return answered.code();
    }

    private int write(UserSession session, int memberId) {
        var answered = harness.request(client -> client.put(
                PREFIX + "/station-members/" + memberId + "/profile", body("{\"values\": []}"), harness.as(session)));
        return answered.code();
    }

    @Test
    void anyoneSignedInReadsThePronounPresets() {
        var session = TestSessions.member(STATION, StationPermission.USER);

        var answered = harness.request(client -> client.get(PREFIX + "/pronoun-presets", harness.as(session)));

        assertEquals(200, answered.code());
    }

    @Test
    void aMembersAnswersAndQuestionsAreReadAtTheirStationOnly() {
        var session = TestSessions.member(STATION, StationPermission.USER, StationPermission.MEMBER_READ);

        harness.run((server, client) -> {
            assertEquals(
                    200,
                    client.get(PREFIX + "/station-members/7/profile", harness.as(session))
                            .code());
            assertEquals(
                    200,
                    client.get(PREFIX + "/station-members/7/fields", harness.as(session))
                            .code());
            assertEquals(
                    GeneralRefusal.NOT_HERE_OR_NOT_YOURS,
                    refusalOf(client.get(PREFIX + "/station-members/8/profile", harness.as(session))));
        });

        verify(fields).findValues(OTHER_MEMBER);
    }

    @Test
    void aPlainMemberMayNotReadAnotherMembersAnswers() {
        var session = TestSessions.member(STATION, StationPermission.USER);

        var answered = harness.request(
                client -> client.get(PREFIX + "/station-members/" + OTHER_MEMBER + "/profile", harness.as(session)));

        assertEquals(MemberRefusal.PROFILE_NOT_YOURS_TO_READ, refusalOf(answered));
        verify(fields, never()).findValues(anyInt());
    }

    @Test
    void aPlainMemberMayNotWriteAnotherMembersAnswers() {
        var session = TestSessions.member(STATION, StationPermission.USER);

        var answered = harness.request(client -> client.put(
                PREFIX + "/station-members/" + OTHER_MEMBER + "/profile",
                body("{\"values\": []}"),
                harness.as(session)));

        assertEquals(MemberRefusal.PROFILE_NOT_YOURS_TO_WRITE, refusalOf(answered));
        verify(fields, never()).setValues(anyInt(), anyList(), anyInt());
    }

    @Test
    void aMemberWhoMayOnlyReadMembersMayNotWriteAnotherMembersAnswers() {
        var session = TestSessions.member(STATION, StationPermission.USER, StationPermission.MEMBER_READ);

        assertEquals(403, write(session, OTHER_MEMBER));
    }

    @Test
    void aMemberReadsAndWritesTheirOwnAnswers() {
        var session = TestSessions.member(STATION, StationPermission.USER);

        assertEquals(200, read(session, TestSessions.MEMBER_ID));
        assertEquals(200, write(session, TestSessions.MEMBER_ID));
    }

    @Test
    void aGuardianReadsAndWritesTheirWardsAnswers() {
        var session = TestSessions.member(STATION, StationPermission.USER);

        assertEquals(200, read(session, WARD));
        assertEquals(200, write(session, WARD));
    }

    @Test
    void aMemberEditorReadsAndWritesAnotherMembersAnswers() {
        var session = TestSessions.member(
                STATION, StationPermission.USER, StationPermission.MEMBER_READ, StationPermission.MEMBER_EDIT);

        assertEquals(200, read(session, OTHER_MEMBER));
        assertEquals(200, write(session, OTHER_MEMBER));
    }

    /**
     * A lister whose group looks after fields asked of a member reads those answers and nothing else of
     * the profile, sees the fields they may only read as locked, and writes as a caretaker.
     */
    @Test
    void aCaretakerReadsAndWritesOnlyTheFieldsTheirGroupsLookAfter() {
        var caretaker = harness.as(TestSessions.member(STATION, StationPermission.USER, StationPermission.MEMBER_LIST));
        when(fields.setValues(eq(OTHER_MEMBER), anyList(), eq(TestSessions.MEMBER_ID), any(ProfileWriter.class)))
                .thenReturn(List.of());

        harness.run((server, client) -> {
            var answers = json(client.get(PREFIX + "/station-members/7/profile", caretaker));
            assertEquals(Set.of(JULEICA, FIRST_AID), idsOf(answers, "fieldId"), "the address is not theirs to read");
            var form = json(client.get(PREFIX + "/station-members/7/fields", caretaker));
            assertEquals(Set.of(JULEICA, FIRST_AID), idsOf(form, "id"));
            assertFalse(fieldOf(form, JULEICA).path("readonly").asBoolean(), "they write the Juleica date");
            assertTrue(fieldOf(form, JULEICA).path("shownIfFieldId").isNull(), "the address it hangs on is hidden");
            assertTrue(fieldOf(form, FIRST_AID).path("readonly").asBoolean(), "and only read the first aid course");
            assertEquals(
                    200,
                    client.put(PREFIX + "/station-members/7/profile", body("{\"values\": []}"), caretaker)
                            .code());
        });

        verify(fields)
                .setValues(
                        eq(OTHER_MEMBER),
                        anyList(),
                        eq(TestSessions.MEMBER_ID),
                        eq(ProfileWriter.caretaker(
                                Set.of(JULEICA), Set.of(StationPermission.USER, StationPermission.MEMBER_LIST))));
    }

    /** Looking after a field asked of somebody else opens nothing of this member. */
    @Test
    void aCaretakerReachesNobodyTheirFieldsAreNotAskedOf() {
        var caretaker = TestSessions.member(STATION, StationPermission.USER, StationPermission.MEMBER_LIST);

        assertEquals(403, read(caretaker, UNASKED));
        assertEquals(
                0,
                json(harness.request(client ->
                                client.get(PREFIX + "/station-members/" + UNASKED + "/fields", harness.as(caretaker))))
                        .size(),
                "nor the questions put to them");
        assertEquals(403, write(caretaker, UNASKED));
    }

    /**
     * A reader of the register who looks after a field with writing sees the whole form, locked except for
     * that field, which is exactly what the server takes from them.
     */
    @Test
    void aRegisterReaderWhoLooksAfterAFieldSeesOnlyThatOneOpen() {
        var reader = harness.as(TestSessions.member(
                STATION, StationPermission.USER, StationPermission.MEMBER_LIST, StationPermission.MEMBER_READ));

        harness.run((server, client) -> {
            var form = json(client.get(PREFIX + "/station-members/7/fields", reader));
            assertEquals(Set.of(JULEICA, FIRST_AID, ADDRESS), idsOf(form, "id"));
            assertFalse(fieldOf(form, JULEICA).path("readonly").asBoolean());
            assertTrue(fieldOf(form, ADDRESS).path("readonly").asBoolean());
            assertEquals(ADDRESS, fieldOf(form, JULEICA).path("shownIfFieldId").asInt(), "they see the address");
            assertEquals(
                    200,
                    client.put(PREFIX + "/station-members/7/profile", body("{\"values\": []}"), reader)
                            .code());
        });
    }

    private static Set<Integer> idsOf(JsonNode list, String key) {
        var ids = new HashSet<Integer>();
        list.forEach(entry -> ids.add(entry.path(key).asInt()));
        return ids;
    }

    private static JsonNode fieldOf(JsonNode form, int id) {
        for (var entry : form) {
            if (entry.path("id").asInt() == id) return entry;
        }
        throw new AssertionError("no field " + id);
    }
}
