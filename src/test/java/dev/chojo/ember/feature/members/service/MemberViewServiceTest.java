/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.members.service;

import dev.chojo.ember.api.TestSessions;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.auth.StationUserType;
import dev.chojo.ember.feature.account.repository.AccountRepository;
import dev.chojo.ember.feature.members.entity.MailReaches;
import dev.chojo.ember.feature.members.entity.ProfileField;
import dev.chojo.ember.feature.members.entity.RichMember;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.members.entity.TagVisibility;
import dev.chojo.ember.feature.members.repository.StationMemberRepository;
import dev.chojo.ember.feature.question.FieldType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class MemberViewServiceTest {
    private static final int STATION_ID = 3;

    private AccountRepository accounts;
    private StationMemberRepository members;
    private ProfileFieldService profileFields;
    private FieldAccess fieldAccess;
    private MemberViewService service;

    private static StationMember member(Integer accountId) {
        return new StationMember(
                7, STATION_ID, null, accountId, false, null, "Mara", StationUserType.MEMBER, LocalDate.of(2020, 1, 1));
    }

    private static RichMember richMember() {
        return new RichMember(
                7,
                STATION_ID,
                null,
                1,
                "Mara Nager",
                "Mara",
                "Nager",
                null,
                "mara@test.com",
                false,
                null,
                MailReaches.GUARDIANS,
                false,
                StationUserType.MEMBER,
                null,
                List.of("MEMBER_EDIT"),
                List.of(new RichMember.GroupEntry(2, "Jugend")),
                List.of(
                        new RichMember.TagEntry(3, "Öffentlich", TagVisibility.BADGE),
                        new RichMember.TagEntry(4, "Vertraulich", TagVisibility.PRIVATE)),
                Map.of("5", "readable", "6", "hidden"),
                true,
                null);
    }

    @BeforeEach
    void setup() {
        accounts = mock(AccountRepository.class);
        members = mock(StationMemberRepository.class);
        profileFields = mock(ProfileFieldService.class);
        var names = mock(MemberNameResolver.class);
        when(names.identified(anyInt())).thenReturn("Mara Nager");
        when(accounts.findById(1)).thenReturn(Optional.of(TestSessions.account()));
        fieldAccess = mock(FieldAccess.class);
        service = new MemberViewService(
                accounts, members, mock(MemberIdentityFactory.class), names, profileFields, fieldAccess);
    }

    private static ProfileField field(int id) {
        return new ProfileField(
                id, STATION_ID, "#" + id, FieldType.TEXT, null, false, false, null, false, null, null, 0);
    }

    private static FieldReader reader(StationPermission... permissions) {
        return new FieldReader(STATION_ID, 1, Set.of(permissions), true);
    }

    @Test
    void aNamedMemberCarriesItsAccountAndCountsAsComplete() {
        var named = service.named(member(1));

        assertEquals("Mara Nager", named.name());
        assertEquals("mara@test.com", named.email());
        assertTrue(named.profileComplete());
    }

    @Test
    void completenessIsAskedOfTheProfileQuestions() {
        when(profileFields.isProfileComplete(7)).thenReturn(false);

        var named = service.withCompleteness(List.of(member(null)));

        assertFalse(named.getFirst().profileComplete());
        assertEquals("Mara", named.getFirst().name());
    }

    @Test
    void theRegisterOnlyCarriesTheAnswersTheReaderMayRead() {
        when(members.findRichMembers(STATION_ID, true)).thenReturn(List.of(richMember()));
        var reader = reader(StationPermission.MEMBER_LIST, StationPermission.MEMBER_READ);
        when(fieldAccess.readable(reader))
                .thenReturn(new FieldAccess.ReadableFields(List.of(field(5)), Set.of(5), Map.of()));

        var rows = service.richMembers(reader, true);

        assertEquals(Map.of("5", "readable"), rows.getFirst().profileValues());
    }

    /**
     * A reader who may only list members is sent who is there, with their groups and public tags, and
     * none of the register: no email, permissions, private tags or former members, and only the answers
     * of the fields their groups look after.
     */
    @Test
    void aListOnlyReaderIsSentNoneOfTheRegister() {
        when(members.findRichMembers(STATION_ID, false)).thenReturn(List.of(richMember()));

        var reader = reader(StationPermission.MEMBER_LIST);
        when(fieldAccess.readable(reader))
                .thenReturn(new FieldAccess.ReadableFields(List.of(field(6)), Set.of(), Map.of(6, Set.of(7))));

        var row = service.richMembers(reader, true).getFirst();

        assertEquals("Mara Nager", row.name());
        assertNull(row.email());
        assertNull(row.mailReaches());
        assertNull(row.joinDate());
        assertTrue(row.profileComplete(), "no mark hinting at answers they do not reach");
        assertEquals(List.of(), row.roles());
        assertEquals(List.of(new RichMember.GroupEntry(2, "Jugend")), row.groups());
        assertEquals(List.of(new RichMember.TagEntry(3, "Öffentlich", TagVisibility.BADGE)), row.tags());
        assertEquals(Map.of("6", "hidden"), row.profileValues());
    }
}
