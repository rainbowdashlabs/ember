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
import dev.chojo.ember.feature.quiz.entity.QuizTest;
import dev.chojo.ember.feature.quiz.service.QuizAttemptService;
import dev.chojo.ember.feature.quiz.service.QuizPdfService;
import dev.chojo.ember.feature.quiz.service.QuizPracticalService;
import dev.chojo.ember.feature.quiz.service.QuizQuestionService;
import dev.chojo.ember.feature.quiz.service.QuizRouteGuards;
import dev.chojo.ember.feature.quiz.service.QuizStatisticsService;
import dev.chojo.ember.feature.quiz.service.QuizTestAccessService;
import dev.chojo.ember.feature.quiz.service.QuizTestAccessService.MakeUpCandidate;
import dev.chojo.ember.feature.quiz.service.QuizTestAccessService.MakeUpResult;
import dev.chojo.ember.feature.quiz.service.QuizTestService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;
import java.util.function.IntConsumer;

import static dev.chojo.ember.api.RouteHarness.PREFIX;
import static dev.chojo.ember.api.RouteHarness.body;
import static dev.chojo.ember.api.RouteHarness.json;
import static dev.chojo.ember.api.RouteHarness.refusalOf;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Make-up writers are let in by those who configure tests; waiving their practical part takes a test manager. */
class QuizMakeUpRoutesTest {
    private static final int STATION = 3;

    private final QuizRouteGuards guards = mock(QuizRouteGuards.class);
    private final QuizTestAccessService access = mock(QuizTestAccessService.class);
    private final QuizPracticalService practical = mock(QuizPracticalService.class);
    private final QuizTest test = mock(QuizTest.class);
    private final RouteHarness harness = RouteHarness.serving(new QuizTestRoutes(
            mock(QuizTestService.class),
            access,
            mock(QuizQuestionService.class),
            mock(QuizAttemptService.class),
            mock(QuizPdfService.class),
            guards,
            practical,
            mock(QuizStatisticsService.class)));

    @BeforeEach
    void setUp() {
        when(guards.requireOwnedTest(any(), eq(5))).thenReturn(test);
        when(access.makeUpCandidates(test)).thenReturn(List.of(new MakeUpCandidate(40, "Lena Maier", false, null)));
        when(access.admitMakeUp(eq(test), any(), any())).thenReturn(new MakeUpResult(1, 0));
    }

    @Test
    void aConfigurerListsAndLetsInTheMakeUpWriters() {
        harness.run((server, client) -> {
            var configurer = harness.as(TestSessions.member(STATION, StationPermission.TEST_CONFIGURE));
            assertEquals(
                    40,
                    json(client.get(PREFIX + "/quiz/tests/5/access/make-up", configurer))
                            .get(0)
                            .path("memberId")
                            .asInt());
            assertEquals(
                    1,
                    json(client.post(PREFIX + "/quiz/tests/5/access/make-up", body("{}"), configurer))
                            .path("added")
                            .asInt());
            assertEquals(
                    403,
                    client.get(PREFIX + "/quiz/tests/5/access/make-up", harness.as(TestSessions.member(STATION)))
                            .code());
        });

        verify(access).admitMakeUp(eq(test), isNull(), any());
        verify(practical, never()).setExemption(any(), anyInt(), anyBoolean());
    }

    @Test
    void waivingThePracticalPartForAllOfThemTakesATestManager() {
        harness.run((server, client) -> {
            var configurer = harness.as(TestSessions.member(STATION, StationPermission.TEST_CONFIGURE));
            assertEquals(
                    QuizRefusal.QUIZ_EXEMPTION_NEEDS_TEST_MANAGER,
                    refusalOf(client.post(
                            PREFIX + "/quiz/tests/5/access/make-up", body("{\"withoutPractical\":true}"), configurer)));
            var manager = harness.as(
                    TestSessions.member(STATION, StationPermission.TEST_CONFIGURE, StationPermission.TEST_MANAGER));
            assertEquals(
                    200,
                    client.post(PREFIX + "/quiz/tests/5/access/make-up", body("{\"withoutPractical\":true}"), manager)
                            .code());
        });

        var alongside = ArgumentCaptor.forClass(IntConsumer.class);
        verify(access).admitMakeUp(eq(test), isNull(), alongside.capture());
        alongside.getValue().accept(40);
        verify(practical).setExemption(test, 40, true);
    }
}
