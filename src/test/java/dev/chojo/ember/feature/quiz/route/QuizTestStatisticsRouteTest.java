/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.route;

import dev.chojo.ember.api.RouteHarness;
import dev.chojo.ember.api.TestSessions;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.GeneralRefusal;
import dev.chojo.ember.feature.quiz.entity.QuizTest;
import dev.chojo.ember.feature.quiz.service.QuizAttemptService;
import dev.chojo.ember.feature.quiz.service.QuizPdfService;
import dev.chojo.ember.feature.quiz.service.QuizPracticalService;
import dev.chojo.ember.feature.quiz.service.QuizQuestionService;
import dev.chojo.ember.feature.quiz.service.QuizRouteGuards;
import dev.chojo.ember.feature.quiz.service.QuizStatisticsService;
import dev.chojo.ember.feature.quiz.service.QuizStatisticsService.CategoryStatistics;
import dev.chojo.ember.feature.quiz.service.QuizStatisticsService.OutcomeTally;
import dev.chojo.ember.feature.quiz.service.QuizStatisticsService.TestStatistics;
import dev.chojo.ember.feature.quiz.service.QuizTestAccessService;
import dev.chojo.ember.feature.quiz.service.QuizTestService;
import org.junit.jupiter.api.Test;

import java.util.List;

import static dev.chojo.ember.api.RouteHarness.PREFIX;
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

/** The evaluation of a test holds what its participants answered, so only result readers of its own station see it. */
class QuizTestStatisticsRouteTest {
    private static final int STATION = 3;

    private final QuizRouteGuards guards = mock(QuizRouteGuards.class);
    private final QuizStatisticsService statistics = mock(QuizStatisticsService.class);
    private final RouteHarness harness = RouteHarness.serving(new QuizTestRoutes(
            mock(QuizTestService.class),
            mock(QuizTestAccessService.class),
            mock(QuizQuestionService.class),
            mock(QuizAttemptService.class),
            mock(QuizPdfService.class),
            guards,
            mock(QuizPracticalService.class),
            statistics));

    @Test
    void onlyResultReadersOfTheOwnTestSeeItsEvaluation() {
        var test = mock(QuizTest.class);
        when(test.stationId()).thenReturn(STATION);
        when(guards.requireOwnedTest(any(), eq(5))).thenReturn(test);
        when(guards.requireOwnedTest(any(), eq(9))).thenThrow(GeneralRefusal.NOT_HERE_OR_NOT_YOURS.raise());
        when(statistics.testStatistics(5, STATION))
                .thenReturn(new TestStatistics(
                        4,
                        3,
                        0.7,
                        0,
                        List.of(new CategoryStatistics(10, "Brandlehre", 2, 6, 0.4, new OutcomeTally(1, 2, 3))),
                        List.of()));

        harness.run((server, client) -> {
            var reader = harness.as(TestSessions.member(STATION, StationPermission.TEST_RESULT_READ));
            var read = json(client.get(PREFIX + "/quiz/tests/5/statistics", reader));
            assertEquals(4, read.path("handedIn").asInt());
            assertEquals(
                    "Brandlehre", read.path("categories").get(0).path("name").asString());
            assertEquals(
                    GeneralRefusal.NOT_HERE_OR_NOT_YOURS,
                    refusalOf(client.get(PREFIX + "/quiz/tests/9/statistics", reader)));
            var member = harness.as(TestSessions.member(STATION));
            assertEquals(
                    403, client.get(PREFIX + "/quiz/tests/5/statistics", member).code());
        });
        verify(statistics, never()).testStatistics(eq(9), anyInt());
    }
}
