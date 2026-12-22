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
import dev.chojo.ember.feature.quiz.service.QuizResultService;
import org.junit.jupiter.api.Test;

import java.util.List;

import static dev.chojo.ember.api.RouteHarness.PREFIX;
import static dev.chojo.ember.api.RouteHarness.refusalOf;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** A login is enough to ask for results; whose results they are decides the rest. */
class QuizResultRoutesTest {
    private static final int STATION = 3;

    private final QuizResultService results = mock(QuizResultService.class);
    private final RouteHarness harness = RouteHarness.serving(new QuizResultRoutes(results));

    @Test
    void aGuardianWithOnlyALoginListsTheOwnResultsOrThoseOfAWard() {
        when(results.results(any(), eq(TestSessions.MEMBER_ID))).thenReturn(List.of());
        when(results.results(any(), eq(40))).thenReturn(List.of());

        harness.run((server, client) -> {
            var guardian = harness.as(TestSessions.member(STATION, StationPermission.LOGIN));
            assertEquals(200, client.get(PREFIX + "/quiz/results", guardian).code());
            assertEquals(
                    200,
                    client.get(PREFIX + "/quiz/results?memberId=40", guardian).code());
        });

        verify(results).results(any(), eq(TestSessions.MEMBER_ID));
        verify(results).results(any(), eq(40));
    }

    @Test
    void aRefusedResultReachesTheReader() {
        when(results.result(anyInt(), any(), eq(9))).thenThrow(QuizRefusal.QUIZ_RESULT_NOT_GRADED.raise());

        harness.run((server, client) -> assertEquals(
                QuizRefusal.QUIZ_RESULT_NOT_GRADED,
                refusalOf(client.get(
                        PREFIX + "/quiz/results/9",
                        harness.as(TestSessions.member(STATION, StationPermission.LOGIN))))));
    }

    @Test
    void nobodyWithoutALoginAtTheStationAsks() {
        harness.run((server, client) ->
                assertEquals(401, client.get(PREFIX + "/quiz/results", null).code()));
    }
}
