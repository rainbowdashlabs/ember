/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.members.service;

import dev.chojo.ember.api.RateLimits;
import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.TestSessions;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.MemberRefusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.feature.members.entity.FindableBecause;
import dev.chojo.ember.feature.members.entity.InviteCandidate;
import dev.chojo.ember.feature.members.repository.InviteCandidateRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * An invitation by name names an account freely, so before anybody is asked the account is checked to be
 * one the manager may find, not at the station or waited on already, not having said no lately, and not
 * invited by name from the station earlier the same day.
 */
class InviteCandidateServiceTest {
    private static final int STATION = 3;
    private static final UUID FOUND = UUID.fromString("00000000-0000-0000-0000-000000000077");

    private InviteCandidateRepository repository;
    private InviteCandidateService service;
    private StationSession manager;

    @BeforeEach
    void setup() {
        repository = mock(InviteCandidateRepository.class);
        var clock = Clock.fixed(Instant.parse("2026-11-26T12:00:00Z"), ZoneOffset.UTC);
        service = new InviteCandidateService(repository, new InviteCandidateRateLimiter(clock));
        manager = StationSession.of(TestSessions.member(STATION, StationPermission.MEMBER_EDIT));
    }

    private void found(boolean here, boolean asked, boolean declined) {
        when(repository.findReachable(TestSessions.ACCOUNT_ID, STATION, FOUND))
                .thenReturn(Optional.of(new InviteCandidate(
                        77, FOUND, "Anna", "Schmidt", FindableBecause.OPTED_IN, null, here, asked, declined)));
    }

    private static void assertRefused(MemberRefusal refusal, Executable call) {
        var refused = assertThrows(RefusalResponse.class, call);
        assertEquals(refusal, refused.refusal());
    }

    @Test
    void somebodyTheManagerCannotFindIsRefusedAsIfNobodyWereThere() {
        when(repository.findReachable(TestSessions.ACCOUNT_ID, STATION, FOUND)).thenReturn(Optional.empty());

        assertRefused(MemberRefusal.INVITE_ACCOUNT_NOT_FINDABLE, () -> service.invitable(manager, FOUND));
    }

    @Test
    void somebodyHereAskedOrHavingDeclinedLatelyIsNotAskedAgain() {
        found(true, false, false);
        assertRefused(MemberRefusal.INVITE_ACCOUNT_ALREADY_HERE, () -> service.invitable(manager, FOUND));

        found(false, true, false);
        assertRefused(MemberRefusal.INVITE_ACCOUNT_ALREADY_ASKED, () -> service.invitable(manager, FOUND));

        found(false, false, true);
        assertRefused(MemberRefusal.INVITE_ACCOUNT_DECLINED_LATELY, () -> service.invitable(manager, FOUND));
    }

    /** Deleting the member that waits and inviting again would otherwise mail the person on every click. */
    @Test
    void theSamePersonIsInvitedByNameOnceADayAtMost() {
        found(false, false, false);

        assertEquals(77, service.invitable(manager, FOUND).accountId());
        assertRefused(MemberRefusal.INVITE_ACCOUNT_INVITED_LATELY, () -> service.invitable(manager, FOUND));
    }

    private static InviteCandidate candidate(int id, String first, String last, boolean here, boolean asked) {
        return new InviteCandidate(
                id, new UUID(0, id), first, last, FindableBecause.SHARED_STATION, "Heimat", here, asked, false);
    }

    /**
     * A list finds a person only by their whole name, never by a part of it, and leaves out who is here or asked
     * already.
     */
    @Test
    void aListFindsPeopleByTheirWholeNameOnly() {
        when(repository.findHoldingAnyWord(eq(TestSessions.ACCOUNT_ID), eq(STATION), any(), anyInt()))
                .thenReturn(List.of(
                        candidate(1, "Anna", "Schmidt", false, false),
                        candidate(2, "Hans", "Schmidt", true, false),
                        candidate(3, "Lena", "Schmidt", false, true)));

        var found = service.byWholeName(
                        manager, List.of("Schmidt, Anna", "Schmidt", "A. Schmidt", "Hans Schmidt", "Lena Schmidt"))
                .found();

        assertEquals(Map.of(0, List.of(candidate(1, "Anna", "Schmidt", false, false))), found);
    }

    /** A name without a word of three letters is not looked up, and the list costs one search of the budget. */
    @Test
    void aListIsOneSearchAndShortNamesAreNotLookedUp() {
        var shortNames = service.byWholeName(manager, List.of("Li Wu"));
        assertTrue(shortNames.found().isEmpty());
        assertTrue(shortNames.retryAfter().isEmpty());
        verify(repository, never()).findHoldingAnyWord(anyInt(), anyInt(), any(), anyInt());

        for (int i = 0; i < InviteCandidateRateLimiter.CAPACITY; i++) {
            assertTrue(service.byWholeName(manager, List.of("Anna Schmidt", "Hans Meier"))
                    .retryAfter()
                    .isEmpty());
        }
        assertTrue(
                service.byWholeName(manager, List.of("Anna Schmidt"))
                        .retryAfter()
                        .isPresent(),
                "the budget is spent");
    }

    /** More accounts than one lookup takes mark the lookup incomplete, so the import can show it. */
    @Test
    void aLookupBeyondItsCapIsMarkedIncomplete() {
        var many = new ArrayList<InviteCandidate>();
        for (int i = 0; i <= InviteCandidateService.MAX_LIST_CANDIDATES; i++) {
            many.add(candidate(1000 + i, "Anna", "Schmidt" + i, false, false));
        }
        when(repository.findHoldingAnyWord(eq(TestSessions.ACCOUNT_ID), eq(STATION), any(), anyInt()))
                .thenReturn(many);

        assertTrue(service.byWholeName(manager, List.of("Anna Schmidt")).incomplete());
    }

    /** Whether a person may be invited now is asked without counting as an invitation. */
    @Test
    void askingWhetherSomebodyMayBeInvitedCountsNothing() {
        found(false, false, false);
        var anna =
                new InviteCandidate(77, FOUND, "Anna", "Schmidt", FindableBecause.OPTED_IN, null, false, false, false);

        assertTrue(service.mayInviteNow(manager, anna));
        assertTrue(service.mayInviteNow(manager, anna));
        service.invitable(manager, FOUND);
        assertFalse(service.mayInviteNow(manager, anna));
        assertFalse(service.mayInviteNow(
                manager,
                new InviteCandidate(
                        78, new UUID(0, 78), "Ole", "Berg", FindableBecause.OPTED_IN, null, false, false, true)));
    }

    /** Checking an invitation counts nothing, so a caller can check several before it invites any of them. */
    @Test
    void checkingAnInvitationCountsNothing() {
        found(false, false, false);

        var anna = service.checkedInvitable(manager, FOUND);
        service.checkedInvitable(manager, FOUND);
        assertTrue(service.mayInviteNow(manager, anna));

        service.countInvitation(manager, anna);
        var refused =
                assertThrows(RateLimits.TooManyRequestsException.class, () -> service.checkedInvitable(manager, FOUND));
        assertEquals(MemberRefusal.INVITE_ACCOUNT_INVITED_LATELY, refused.refusal());
    }
}
