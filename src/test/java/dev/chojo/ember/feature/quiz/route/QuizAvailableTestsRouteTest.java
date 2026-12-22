/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.route;

import dev.chojo.ember.api.RouteHarness;
import dev.chojo.ember.api.TestSessions;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.feature.quiz.service.QuizAttemptService;
import dev.chojo.ember.feature.quiz.service.QuizPdfService;
import dev.chojo.ember.feature.quiz.service.QuizPracticalService;
import dev.chojo.ember.feature.quiz.service.QuizQuestionService;
import dev.chojo.ember.feature.quiz.service.QuizRouteGuards;
import dev.chojo.ember.feature.quiz.service.QuizRouteGuards.ActingMember;
import dev.chojo.ember.feature.quiz.service.QuizStatisticsService;
import dev.chojo.ember.feature.quiz.service.QuizTestAccessService;
import dev.chojo.ember.feature.quiz.service.QuizTestService;
import dev.chojo.ember.feature.restriction.RestrictionType;
import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.List;

import static dev.chojo.ember.api.RouteHarness.PREFIX;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** The tests a guardian lists for a ward are those meant for the ward, judged by the ward's permissions. */
class QuizAvailableTestsRouteTest {
    private static final int STATION = 3;
    private static final int WARD = 50;

    private final QuizTestService tests = mock(QuizTestService.class);
    private final QuizRouteGuards guards = mock(QuizRouteGuards.class);
    private final RouteHarness harness = RouteHarness.serving(new QuizTestRoutes(
            tests,
            mock(QuizTestAccessService.class),
            mock(QuizQuestionService.class),
            mock(QuizAttemptService.class),
            mock(QuizPdfService.class),
            guards,
            mock(QuizPracticalService.class),
            mock(QuizStatisticsService.class)));

    @Test
    void aGuardianWhoManagesTestsListsOnlyTheWardsTests() {
        var managerPermission = RestrictionType.QUIZ_TEST.managerPermission();
        when(guards.requireActingMember(any(), any()))
                .thenReturn(new ActingMember(WARD, EnumSet.of(StationPermission.USER)));
        when(tests.findTestsForMember(STATION, WARD, false)).thenReturn(List.of());

        harness.run((server, client) -> assertEquals(
                200,
                client.get(
                                PREFIX + "/quiz/tests/available?memberId=" + WARD,
                                harness.as(TestSessions.member(STATION, StationPermission.USER, managerPermission)))
                        .code()));

        verify(tests).findTestsForMember(STATION, WARD, false);
        verify(tests, never()).findTestsForMember(anyInt(), anyInt(), eq(true));
        verify(tests, never()).findTestsForMember(anyInt(), eq(TestSessions.MEMBER_ID), anyBoolean());
    }
}
