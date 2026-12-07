/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.route;

import dev.chojo.ember.api.RouteHarness;
import dev.chojo.ember.api.TestSessions;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.conf.file.elements.Api;
import dev.chojo.ember.feature.quiz.entity.AttemptStatus;
import dev.chojo.ember.feature.quiz.entity.QuizTest;
import dev.chojo.ember.feature.quiz.entity.QuizTestAttempt;
import dev.chojo.ember.feature.quiz.entity.TestStatus;
import dev.chojo.ember.feature.quiz.service.QuizRouteGuards;
import dev.chojo.ember.feature.quiz.service.QuizTestLinkService;
import dev.chojo.ember.feature.restriction.RestrictionMode;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Optional;

import static dev.chojo.ember.api.RouteHarness.PREFIX;
import static dev.chojo.ember.api.RouteHarness.body;
import static dev.chojo.ember.api.RouteHarness.json;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** The people running a test handle its link; members without that right do not reach it. */
class QuizTestLinkRoutesTest {
    private static final int STATION = 3;

    private final QuizTestLinkService links = mock(QuizTestLinkService.class);
    private final Api api = mock(Api.class);
    private final QuizRouteGuards guards = mock(QuizRouteGuards.class);
    private final RouteHarness harness = RouteHarness.serving(new QuizTestLinkRoutes(links, guards, api));
    private final QuizTest test = new QuizTest(
            4,
            STATION,
            "Wissenstest",
            "",
            TestStatus.ACTIVE,
            null,
            false,
            false,
            null,
            null,
            1,
            Instant.EPOCH,
            Instant.EPOCH,
            RestrictionMode.OR,
            false);

    @Test
    void aRenewedLinkIsHandedOutAsAddressAndQrCode() {
        when(guards.requireOwnedTest(any(), anyInt())).thenReturn(test);
        when(api.baseUrl()).thenReturn("https://ember.test");
        when(links.renewLink(anyInt())).thenReturn("abc");
        when(links.linkOf(anyInt())).thenReturn(Optional.of("abc"));

        harness.run((server, client) -> {
            var runner = harness.as(TestSessions.member(STATION, StationPermission.TEST_CONFIGURE));
            assertEquals(
                    "https://ember.test/q/abc",
                    json(client.post(PREFIX + "/quiz/tests/4/link", body("{}"), runner))
                            .get("url")
                            .asString());
            var qr = client.get(PREFIX + "/quiz/tests/4/link/qr", runner);
            assertEquals(200, qr.code());
            assertTrue(RouteHarness.header(qr, "Content-Type").startsWith("image/png"));
            assertEquals(
                    204,
                    client.delete(PREFIX + "/quiz/tests/4/link/attempts/7", null, runner)
                            .code());
        });

        verify(links).release(4, 7);
    }

    @Test
    void aMemberWithoutTheRightCannotHandleTheLink() {
        harness.run((server, client) -> {
            var member = harness.as(TestSessions.member(STATION));
            assertEquals(
                    403,
                    client.post(PREFIX + "/quiz/tests/4/link", body("{}"), member)
                            .code());
        });

        verify(links, never()).renewLink(anyInt());
    }

    @Test
    void aLoggedInMemberCountsTheBackgroundOfTheirOwnAttempt() {
        var own = new QuizTestAttempt(
                9, 4, 7, AttemptStatus.IN_PROGRESS, Instant.EPOCH, null, null, null, 0, 1, false, 0, false);
        when(guards.requireMemberAttempt(any(), any())).thenReturn(own);

        harness.run((server, client) -> assertEquals(
                200,
                client.post(
                                PREFIX + "/quiz/attempts/9/background",
                                body("{}"),
                                harness.as(TestSessions.member(STATION, StationPermission.USER)))
                        .code()));

        verify(links).countBackground(9);
    }
}
