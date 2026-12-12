/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.protocol.service;

import dev.chojo.ember.api.TestSessions;
import dev.chojo.ember.api.auth.StationUserType;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.api.refusal.TestProtocolRefusal;
import dev.chojo.ember.feature.account.repository.AccountRepository;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.members.repository.StationMemberRepository;
import dev.chojo.ember.feature.members.service.PrivateTags;
import dev.chojo.ember.feature.protocol.entity.TestProtocolRun;
import dev.chojo.ember.feature.protocol.entity.TestProtocolRunMember;
import dev.chojo.ember.feature.protocol.service.TestProtocolRunService.ProtocolRunRequest;
import dev.chojo.ember.feature.protocol.service.TestProtocolRunService.RunAudience;
import dev.chojo.ember.feature.restriction.RestrictionMember;
import dev.chojo.ember.feature.restriction.RestrictionMode;
import dev.chojo.ember.feature.restriction.repository.RestrictionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.zip.ZipInputStream;

import static dev.chojo.ember.feature.protocol.service.TestProtocolEvaluationServiceTest.DAY;
import static dev.chojo.ember.feature.protocol.service.TestProtocolEvaluationServiceTest.RUN;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class TestProtocolRunServiceTest {
    private TestProtocolService protocols;
    private TestProtocolPdfService pdfs;
    private StationMemberRepository members;
    private RestrictionRepository restrictions;
    private AccountRepository accounts;
    private TestProtocolRunService service;

    private static StationMember member(int id, int stationId, String name, Integer accountId) {
        return new StationMember(id, stationId, null, accountId, false, null, name, StationUserType.MEMBER, null);
    }

    @BeforeEach
    void setup() {
        protocols = mock(TestProtocolService.class);
        pdfs = mock(TestProtocolPdfService.class);
        members = mock(StationMemberRepository.class);
        restrictions = mock(RestrictionRepository.class);
        accounts = mock(AccountRepository.class);
        service = new TestProtocolRunService(protocols, pdfs, members, restrictions, accounts, mock(PrivateTags.class));
        when(protocols.createRun(anyInt(), anyInt(), any(), any(), anyInt())).thenReturn(RUN);
    }

    private void stationHolds() {
        when(restrictions.findStationMembers(3))
                .thenReturn(List.of(
                        new RestrictionMember(1, StationUserType.TRIAL, List.of(), List.of()),
                        new RestrictionMember(2, StationUserType.MEMBER, List.of(), List.of()),
                        new RestrictionMember(4, StationUserType.MEMBER, List.of(7), List.of()),
                        new RestrictionMember(6, StationUserType.TRIAL, List.of(7), List.of())));
    }

    @Test
    void withoutAModeAMemberMatchingAnyKindGroupOrTagIsTested() {
        stationHolds();

        var run = service.start(
                1,
                3,
                11,
                new ProtocolRunRequest("Herbst", DAY, List.of(1), List.of("MEMBER"), List.of(7), List.of(8), null));

        assertEquals(RUN, run);
        verify(protocols).createRun(1, 3, "Herbst", DAY, 11);
        verify(protocols).addRunMembers(5, List.of(1, 2, 4, 6));
    }

    @Test
    void withAndOnlyMembersMatchingEveryKindNamedAreTestedBesideThoseNamedOneByOne() {
        stationHolds();

        service.start(
                1,
                3,
                11,
                new ProtocolRunRequest(
                        "Herbst", DAY, List.of(1), List.of("MEMBER"), List.of(7), null, RestrictionMode.AND));

        verify(protocols).addRunMembers(5, List.of(1, 4));
    }

    @Test
    void membersAddedLaterAreChosenLikeAtTheStart() {
        stationHolds();

        service.addMembers(RUN, 3, new RunAudience(null, List.of("MEMBER"), List.of(7), null, RestrictionMode.AND));

        verify(protocols).addRunMembers(5, List.of(4));
    }

    @Test
    void aClosedRunTakesNoMembersAndLosesNone() {
        var closed = new TestProtocolRun(5, 1, 3, "Herbst", DAY, TestProtocolRun.RunStatus.CLOSED, 11, null);

        var added = assertThrows(
                RefusalResponse.class,
                () -> service.addMembers(closed, 3, new RunAudience(List.of(1), null, null, null, null)));
        var removed = assertThrows(RefusalResponse.class, () -> service.removeMember(closed, 1));

        assertEquals(TestProtocolRefusal.PROTOCOL_RUN_CLOSED_FOR_MEMBERS, added.refusal());
        assertEquals(TestProtocolRefusal.PROTOCOL_RUN_CLOSED_FOR_MEMBERS, removed.refusal());
        verify(protocols, never()).addRunMembers(anyInt(), any());
        verify(protocols, never()).removeRunMember(anyInt(), anyInt());
    }

    @Test
    void aMemberIsTakenOffAnOpenRun() {
        service.removeMember(RUN, 4);

        verify(protocols).removeRunMember(5, 4);
    }

    @Test
    void aRunNamingNobodyIsStartedTodayAndLeftEmpty() {
        service.start(1, 3, 11, new ProtocolRunRequest("Herbst", null, null, null, null, null, null));

        verify(protocols).createRun(eq(1), eq(3), eq("Herbst"), eq(LocalDate.now()), eq(11));
        verify(protocols, never()).addRunMembers(anyInt(), any());
    }

    @Test
    void aSheetIsNamedAfterTheMemberOrTheirOfficialNameOrTheirNumber() {
        when(members.findById(1)).thenReturn(Optional.of(member(1, 3, "Ma/ra", null)));
        when(members.findById(2)).thenReturn(Optional.of(member(2, 3, " ", TestSessions.ACCOUNT_ID)));
        when(accounts.findById(TestSessions.ACCOUNT_ID)).thenReturn(Optional.of(TestSessions.account()));
        when(members.findById(3)).thenReturn(Optional.of(member(3, 3, null, null)));
        when(members.findById(4)).thenReturn(Optional.of(member(4, 3, "", 99)));

        assertEquals("Mara", service.memberFileName(1));
        assertEquals("Mara Nager", service.memberFileName(2));
        assertEquals("Member_3", service.memberFileName(3));
        assertEquals("Member_4", service.memberFileName(4));
        assertEquals("Member_5", service.memberFileName(5));
    }

    @Test
    void theArchiveHoldsTheTableAndEverySheet() throws IOException {
        when(protocols.findRunMembers(5)).thenReturn(List.of(new TestProtocolRunMember(1, 5, 1, null, null, true, 0)));
        when(members.findById(1)).thenReturn(Optional.of(member(1, 3, "Mara", null)));
        when(pdfs.exportEvaluationTable(5, "Knoten", DAY)).thenReturn(new byte[] {1});
        when(pdfs.exportRunMember(5, 1, "Knoten", DAY)).thenReturn(new byte[] {2});

        var names = new ArrayList<String>();
        try (var zip = new ZipInputStream(new ByteArrayInputStream(service.archive(RUN, "Knoten")))) {
            for (var entry = zip.getNextEntry(); entry != null; entry = zip.getNextEntry()) names.add(entry.getName());
        }

        assertEquals(List.of("Auswertung.pdf", "Mara.pdf"), names);
    }

    @Test
    void anArchiveThatCannotBeMadeIsRefused() {
        when(pdfs.exportEvaluationTable(anyInt(), any(), any())).thenThrow(new IllegalStateException("typst"));

        var refused = assertThrows(RefusalResponse.class, () -> service.archive(RUN, "Knoten"));

        assertEquals(TestProtocolRefusal.PROTOCOL_RUN_NOT_EXPORTED, refused.refusal());
    }
}
