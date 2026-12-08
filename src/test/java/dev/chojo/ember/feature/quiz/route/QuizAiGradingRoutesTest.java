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
import dev.chojo.ember.feature.quiz.entity.AttemptStatus;
import dev.chojo.ember.feature.quiz.entity.QuizTestAttempt;
import dev.chojo.ember.feature.quiz.service.QuizAiGradingService;
import dev.chojo.ember.feature.quiz.service.QuizQuestionService;
import dev.chojo.ember.feature.quiz.service.QuizRouteGuards;
import org.junit.jupiter.api.Test;

import java.time.Instant;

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

/** Only reviewers of the station start a grading run, and only for its own attempts. */
class QuizAiGradingRoutesTest {
    private static final int STATION = 3;

    private final QuizAiGradingService grading = mock(QuizAiGradingService.class);
    private final QuizRouteGuards guards = mock(QuizRouteGuards.class);
    private final RouteHarness harness =
            RouteHarness.serving(new QuizAiGradingRoutes(grading, mock(QuizQuestionService.class), guards));

    @Test
    void reviewersStartAGradingRunForTheirOwnAttempts() {
        var attempt = new QuizTestAttempt(
                5, 1, 2, AttemptStatus.SUBMITTED, Instant.EPOCH, Instant.EPOCH, null, null, 0, 2, false, 0, false);
        when(guards.requireOwnedAttempt(any(), eq(5))).thenReturn(attempt);
        when(guards.requireOwnedAttempt(any(), eq(9))).thenThrow(GeneralRefusal.NOT_HERE_OR_NOT_YOURS.raise());
        when(grading.startForAttempt(eq(STATION), eq(TestSessions.ACCOUNT_ID), eq(attempt), any()))
                .thenReturn("grade-1");

        harness.run((server, client) -> {
            var reviewer = harness.as(TestSessions.member(STATION, StationPermission.TEST_REVIEW));
            assertEquals(
                    "grade-1",
                    json(client.post(PREFIX + "/quiz/attempts/5/ai-grade", body("{}"), reviewer))
                            .get("jobId")
                            .asString());
            assertEquals(
                    GeneralRefusal.NOT_HERE_OR_NOT_YOURS,
                    refusalOf(client.post(PREFIX + "/quiz/attempts/9/ai-grade", body("{}"), reviewer)));
            var member = harness.as(TestSessions.member(STATION));
            assertEquals(
                    403,
                    client.post(PREFIX + "/quiz/attempts/5/ai-grade", body("{}"), member)
                            .code());
            assertEquals(
                    403,
                    client.post(PREFIX + "/quiz/questions/7/sample-answers", body("{\"answer\":\"x\"}"), reviewer)
                            .code());
        });
        verify(grading, never()).startForAttempt(anyInt(), anyInt(), eq(null), any());
    }
}
