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
import dev.chojo.ember.feature.quiz.service.QuizTestService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static dev.chojo.ember.api.RouteHarness.PREFIX;
import static dev.chojo.ember.api.RouteHarness.body;
import static dev.chojo.ember.api.RouteHarness.refusalOf;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Waiving a test's practical part for somebody changes how their result is reached, so only test managers may. */
class QuizPracticalExemptionRoutesTest {
    private static final int STATION = 3;

    private final QuizRouteGuards guards = mock(QuizRouteGuards.class);
    private final QuizPracticalService practical = mock(QuizPracticalService.class);
    private final QuizTestAccessService access = mock(QuizTestAccessService.class);
    private final QuizTest test = mock(QuizTest.class);
    private final RouteHarness practicalRoutes = RouteHarness.serving(new QuizPracticalRoutes(practical, guards));
    private final RouteHarness testRoutes = RouteHarness.serving(new QuizTestRoutes(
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
    }

    @Test
    void aTestManagerWaivesThePracticalPartAndAsksItAgain() {
        practicalRoutes.run((server, client) -> {
            var manager = practicalRoutes.as(TestSessions.member(STATION, StationPermission.TEST_MANAGER));
            assertEquals(
                    204,
                    client.put(PREFIX + "/quiz/tests/5/practical-exemptions/40", body("{}"), manager)
                            .code());
            assertEquals(
                    204,
                    client.delete(PREFIX + "/quiz/tests/5/practical-exemptions/40", null, manager)
                            .code());
        });

        verify(practical).setExemption(test, 40, true);
        verify(practical).setExemption(test, 40, false);
    }

    @Test
    void graderAndConfigurerCannotWaiveThePracticalPart() {
        practicalRoutes.run((server, client) -> {
            for (var permission :
                    new StationPermission[] {StationPermission.TEST_REVIEW, StationPermission.TEST_CONFIGURE}) {
                var session = practicalRoutes.as(TestSessions.member(STATION, permission));
                assertEquals(
                        403,
                        client.put(PREFIX + "/quiz/tests/5/practical-exemptions/40", body("{}"), session)
                                .code());
            }
        });

        verify(practical, never()).setExemption(any(), anyInt(), anyBoolean());
    }

    @Test
    void aGrantWithoutThePracticalPartNeedsTheTestManager() {
        testRoutes.run((server, client) -> {
            var configurer = testRoutes.as(TestSessions.member(STATION, StationPermission.TEST_CONFIGURE));
            assertEquals(
                    QuizRefusal.QUIZ_EXEMPTION_NEEDS_TEST_MANAGER,
                    refusalOf(client.post(
                            PREFIX + "/quiz/tests/5/access",
                            body("{\"memberId\":40,\"withoutPractical\":true}"),
                            configurer)));
            assertEquals(
                    200,
                    client.post(PREFIX + "/quiz/tests/5/access", body("{\"memberId\":41}"), configurer)
                            .code());
            var manager = testRoutes.as(
                    TestSessions.member(STATION, StationPermission.TEST_CONFIGURE, StationPermission.TEST_MANAGER));
            assertEquals(
                    200,
                    client.post(
                                    PREFIX + "/quiz/tests/5/access",
                                    body("{\"memberId\":42,\"withoutPractical\":true}"),
                                    manager)
                            .code());
        });

        verify(access, never()).grantMemberAccess(eq(5), eq(40), any());
        verify(access).grantMemberAccess(eq(5), eq(41), any());
        verify(practical, never()).grantWithoutPractical(eq(test), eq(41), any());
        var grant = ArgumentCaptor.forClass(Runnable.class);
        verify(practical).grantWithoutPractical(eq(test), eq(42), grant.capture());
        grant.getValue().run();
        verify(access).grantMemberAccess(eq(5), eq(42), any());
    }
}
