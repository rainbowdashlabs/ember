/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.route;

import dev.chojo.ember.api.RouteHarness;
import dev.chojo.ember.api.TestSessions;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.QuizRefusal;
import dev.chojo.ember.feature.members.service.MemberIdentityFactory;
import dev.chojo.ember.feature.quiz.entity.AttemptStatus;
import dev.chojo.ember.feature.quiz.entity.QuizTest;
import dev.chojo.ember.feature.quiz.entity.QuizTestAttempt;
import dev.chojo.ember.feature.quiz.service.QuizAttemptService;
import dev.chojo.ember.feature.quiz.service.QuizAttemptService.AttemptView;
import dev.chojo.ember.feature.quiz.service.QuizPracticalService;
import dev.chojo.ember.feature.quiz.service.QuizQuestionService;
import dev.chojo.ember.feature.quiz.service.QuizRouteGuards;
import dev.chojo.ember.feature.quiz.service.QuizRouteGuards.ActingMember;
import dev.chojo.ember.feature.quiz.service.QuizTestAccessService;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;

import static dev.chojo.ember.api.RouteHarness.PREFIX;
import static dev.chojo.ember.api.RouteHarness.body;
import static dev.chojo.ember.api.RouteHarness.json;
import static dev.chojo.ember.api.RouteHarness.refusalOf;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Reviewers open a handed in attempt again or delete it; members without that right do not reach either. */
class QuizAttemptRoutesTest {
    private static final int STATION = 3;

    private final QuizAttemptService attempts = mock(QuizAttemptService.class);
    private final QuizRouteGuards guards = mock(QuizRouteGuards.class);
    private final QuizTestAccessService access = mock(QuizTestAccessService.class);
    private final RouteHarness harness = RouteHarness.serving(new QuizAttemptRoutes(
            attempts,
            access,
            mock(QuizQuestionService.class),
            guards,
            mock(MemberIdentityFactory.class),
            mock(QuizPracticalService.class)));
    private final QuizTestAttempt reopened = new QuizTestAttempt(
            9, 4, 7, AttemptStatus.IN_PROGRESS, Instant.EPOCH, null, null, null, 0, 1, false, 0, false);

    @Test
    void aTestManagerOpensAHandedInAttemptAgainAndAReviewerDeletesOne() {
        when(guards.requireOwnedAttempt(any(), anyInt())).thenReturn(reopened);
        when(attempts.reopenAttempt(9)).thenReturn(true);
        when(attempts.findAttemptById(9)).thenReturn(Optional.of(reopened));

        harness.run((server, client) -> {
            var manager = harness.as(TestSessions.member(STATION, StationPermission.TEST_MANAGER));
            assertEquals(
                    "IN_PROGRESS",
                    json(client.post(PREFIX + "/quiz/attempts/9/reopen", body("{}"), manager))
                            .get("status")
                            .asString());
            var reviewer = harness.as(TestSessions.member(STATION, StationPermission.TEST_REVIEW));
            assertEquals(
                    204,
                    client.delete(PREFIX + "/quiz/attempts/9", null, reviewer).code());
        });

        verify(attempts).deleteAttempt(9);
    }

    @Test
    void aReviewerWithoutTheTestManagerRightCannotReopen() {
        harness.run((server, client) -> assertEquals(
                403,
                client.post(
                                PREFIX + "/quiz/attempts/9/reopen",
                                body("{}"),
                                harness.as(TestSessions.member(STATION, StationPermission.TEST_REVIEW)))
                        .code()));
        verify(attempts, never()).reopenAttempt(anyInt());
    }

    @Test
    void anAttemptStillBeingWrittenIsNotOpenedAgain() {
        when(guards.requireOwnedAttempt(any(), anyInt())).thenReturn(reopened);
        when(attempts.reopenAttempt(9)).thenReturn(false);

        harness.run((server, client) -> assertEquals(
                QuizRefusal.QUIZ_ATTEMPT_STILL_OPEN,
                refusalOf(client.post(
                        PREFIX + "/quiz/attempts/9/reopen",
                        body("{}"),
                        harness.as(TestSessions.member(STATION, StationPermission.TEST_MANAGER))))));
    }

    @Test
    void aMemberWithoutTheRightCannotReopenOrDelete() {
        harness.run((server, client) -> {
            var member = harness.as(TestSessions.member(STATION));
            assertEquals(
                    403,
                    client.post(PREFIX + "/quiz/attempts/9/reopen", body("{}"), member)
                            .code());
            assertEquals(
                    403,
                    client.delete(PREFIX + "/quiz/attempts/9", null, member).code());
        });

        verify(attempts, never()).reopenAttempt(anyInt());
        verify(attempts, never()).deleteAttempt(anyInt());
    }

    @Test
    void aGuardianWithOnlyALoginStartsTheTestOfAWardAsTheWard() {
        var test = mock(QuizTest.class);
        var wardPermissions = EnumSet.of(StationPermission.USER);
        var started = new QuizTestAttempt(
                12, 4, 50, AttemptStatus.IN_PROGRESS, Instant.EPOCH, null, null, null, 0, 1, false, 0, false);
        when(guards.requireOwnedTest(any(), eq(4))).thenReturn(test);
        when(guards.requireActingMember(any(), any())).thenReturn(new ActingMember(50, wardPermissions));
        when(access.isTestAccessible(test, 50, wardPermissions)).thenReturn(true);
        when(attempts.findAttempt(4, 50)).thenReturn(Optional.empty());
        when(attempts.startAttempt(4, 50)).thenReturn(started);
        when(attempts.view(started)).thenReturn(new AttemptView(List.of(), List.of(), List.of()));

        harness.run((server, client) -> assertEquals(
                201,
                client.post(
                                PREFIX + "/quiz/tests/4/start?memberId=50",
                                body("{}"),
                                harness.as(
                                        TestSessions.member(STATION, StationPermission.LOGIN, StationPermission.USER)))
                        .code()));

        verify(attempts).startAttempt(4, 50);
    }

    @Test
    void aTestIsNotStartedForSomebodyOutsideTheReadersCare() {
        when(guards.requireOwnedTest(any(), eq(4))).thenReturn(mock(QuizTest.class));
        when(guards.requireActingMember(any(), any())).thenThrow(QuizRefusal.QUIZ_NOT_IN_YOUR_CARE.raise());

        harness.run((server, client) -> assertEquals(
                QuizRefusal.QUIZ_NOT_IN_YOUR_CARE,
                refusalOf(client.post(
                        PREFIX + "/quiz/tests/4/start?memberId=99",
                        body("{}"),
                        harness.as(TestSessions.member(STATION, StationPermission.USER))))));

        verify(attempts, never()).startAttempt(anyInt(), anyInt());
    }

    @Test
    void aWardWithoutAccessIsRefusedThoughTheGuardianHasIt() {
        var test = mock(QuizTest.class);
        var wardPermissions = EnumSet.of(StationPermission.USER);
        when(guards.requireOwnedTest(any(), eq(4))).thenReturn(test);
        when(guards.requireActingMember(any(), any())).thenReturn(new ActingMember(50, wardPermissions));
        when(access.isTestAccessible(test, 50, wardPermissions)).thenReturn(false);
        when(access.isTestAccessible(eq(test), eq(TestSessions.MEMBER_ID), any()))
                .thenReturn(true);

        harness.run((server, client) -> assertEquals(
                QuizRefusal.QUIZ_TEST_NOT_OPEN_TO_YOU,
                refusalOf(client.post(
                        PREFIX + "/quiz/tests/4/start?memberId=50",
                        body("{}"),
                        harness.as(TestSessions.member(STATION, StationPermission.USER))))));

        verify(attempts, never()).startAttempt(anyInt(), anyInt());
    }

    @Test
    void theAttemptOfAWardIsReadForTheWard() {
        when(guards.requireActingMember(any(), any()))
                .thenReturn(new ActingMember(50, EnumSet.of(StationPermission.USER)));
        when(attempts.findAttempt(4, 50)).thenReturn(Optional.empty());

        harness.run((server, client) -> assertEquals(
                200,
                client.get(
                                PREFIX + "/quiz/tests/4/my-attempt?memberId=50",
                                harness.as(TestSessions.member(STATION, StationPermission.USER)))
                        .code()));

        verify(attempts).findAttempt(4, 50);
    }
}
