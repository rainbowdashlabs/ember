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
import dev.chojo.ember.conf.file.elements.Api;
import dev.chojo.ember.feature.quiz.entity.CatalogMetadata;
import dev.chojo.ember.feature.quiz.entity.QuizCatalog;
import dev.chojo.ember.feature.quiz.service.LiveQuizService;
import dev.chojo.ember.feature.quiz.service.LiveQuizSession;
import dev.chojo.ember.feature.quiz.service.LiveQuizSessions;
import dev.chojo.ember.feature.quiz.service.LiveQuizSignals;
import dev.chojo.ember.feature.quiz.service.LiveQuizViews;
import dev.chojo.ember.feature.quiz.service.QuizQuestionSanitizer;
import dev.chojo.ember.feature.quiz.service.QuizRouteGuards;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static dev.chojo.ember.api.RouteHarness.PREFIX;
import static dev.chojo.ember.api.RouteHarness.body;
import static dev.chojo.ember.api.RouteHarness.json;
import static dev.chojo.ember.api.RouteHarness.refusalOf;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** A host starts a live quiz, shows its code and QR code and ends it; members without the right do not. */
class LiveQuizRoutesTest {
    private static final int STATION = 3;

    private final LiveQuizService live = mock(LiveQuizService.class);
    private final QuizRouteGuards guards = mock(QuizRouteGuards.class);
    private final Api api = mock(Api.class);
    private final LiveQuizViews views = new LiveQuizViews(new QuizQuestionSanitizer());
    private final RouteHarness harness = RouteHarness.serving(
            new LiveQuizRoutes(live, views, new LiveQuizSignals(new LiveQuizSessions(), views), guards, api));
    private final QuizCatalog catalog = new QuizCatalog(
            4, STATION, "Knoten", "", false, false, CatalogMetadata.none(), null, Instant.EPOCH, Instant.EPOCH);
    private final LiveQuizSession session =
            new LiveQuizSessions().open(new LiveQuizSession.Setup(STATION, 4, "Knoten", List.of(7, 8), 30, false));

    @BeforeEach
    void host() {
        when(api.baseUrl()).thenReturn("https://ember.test");
        when(guards.requireOwnedCatalog(any(), anyInt())).thenReturn(catalog);
        when(live.hosted(STATION, session.id())).thenReturn(session);
    }

    @Test
    void aHostStartsAQuizWithThirtySecondsUnlessToldOtherwise() {
        when(live.start(eq(catalog), isNull(), isNull(), anyInt(), anyBoolean()))
                .thenReturn(session);

        harness.run((server, client) -> {
            var response = client.post(
                    PREFIX + "/quiz/live",
                    body("{\"catalogId\":4}"),
                    harness.as(TestSessions.member(STATION, StationPermission.QUIZ_LIVE_HOST)));
            assertEquals(201, response.code());
            var view = json(response);
            assertEquals(session.code(), view.get("code").asString());
            assertEquals(
                    "https://ember.test/live/" + session.code(),
                    view.get("joinUrl").asString());
            assertEquals(2, view.get("questionCount").asInt());
        });

        verify(live).start(catalog, null, null, 30, false);
    }

    @Test
    void aHostSeesWhoJoinedTheQrCodeAndEndsTheQuiz() {
        session.join(5, "Lena M.", "hash");

        harness.run((server, client) -> {
            var host = harness.as(TestSessions.member(STATION, StationPermission.QUIZ_LIVE_HOST));
            var view = json(client.get(PREFIX + "/quiz/live/" + session.id(), host));
            assertEquals(
                    "Lena M.",
                    view.get("state").get("participants").get(0).get("name").asString());
            assertEquals(
                    5,
                    view.get("state").get("participants").get(0).get("memberId").asInt());
            assertEquals("https://ember.test/live", view.get("joinAddress").asString());
            var qr = client.get(PREFIX + "/quiz/live/" + session.id() + "/qr", host);
            assertTrue(RouteHarness.header(qr, "Content-Type").startsWith("image/png"));
            assertEquals(
                    204,
                    client.delete(PREFIX + "/quiz/live/" + session.id(), null, host)
                            .code());
        });

        verify(live).end(STATION, session.id());
    }

    @Test
    void aForeignCatalogOrCategoryAndAnOddStartAreRefused() {
        when(guards.requireOwnedCatalog(any(), eq(99))).thenThrow(QuizRefusal.QUIZ_CATALOG_NOT_CHANGED.raise());
        when(guards.requireOwnedCategory(any(), eq(98))).thenThrow(QuizRefusal.QUIZ_CATEGORY_NOT_CHANGED.raise());
        when(live.start(eq(catalog), isNull(), isNull(), eq(4), anyBoolean()))
                .thenThrow(QuizRefusal.QUIZ_LIVE_SECONDS_OUT_OF_RANGE.raise());
        when(live.start(eq(catalog), isNull(), eq(List.of(1)), anyInt(), anyBoolean()))
                .thenThrow(QuizRefusal.QUIZ_LIVE_NO_QUESTIONS.raise());

        harness.run((server, client) -> {
            var host = harness.as(TestSessions.member(STATION, StationPermission.QUIZ_LIVE_HOST));
            assertEquals(
                    QuizRefusal.QUIZ_CATALOG_NOT_CHANGED,
                    refusalOf(client.post(PREFIX + "/quiz/live", body("{\"catalogId\":99}"), host)));
            assertEquals(
                    QuizRefusal.QUIZ_CATEGORY_NOT_CHANGED,
                    refusalOf(client.post(PREFIX + "/quiz/live", body("{\"catalogId\":4,\"categoryId\":98}"), host)));
            assertEquals(
                    QuizRefusal.QUIZ_LIVE_SECONDS_OUT_OF_RANGE,
                    refusalOf(client.post(
                            PREFIX + "/quiz/live", body("{\"catalogId\":4,\"secondsPerQuestion\":4}"), host)));
            assertEquals(
                    QuizRefusal.QUIZ_LIVE_NO_QUESTIONS,
                    refusalOf(client.post(PREFIX + "/quiz/live", body("{\"catalogId\":4,\"questionIds\":[1]}"), host)));
        });
    }

    @Test
    void aHostGoesOnAndRevealsAndIsAnsweredWithWhatTheProjectorShows() {
        harness.run((server, client) -> {
            var host = harness.as(TestSessions.member(STATION, StationPermission.QUIZ_LIVE_HOST));
            var next = json(client.post(PREFIX + "/quiz/live/" + session.id() + "/next", body("{}"), host));
            assertEquals("LOBBY", next.get("phase").asString());
            assertEquals(2, next.get("count").asInt());
            assertEquals(
                    200,
                    client.post(PREFIX + "/quiz/live/" + session.id() + "/reveal", body("{}"), host)
                            .code());
            assertEquals(
                    "LOBBY",
                    json(client.get(PREFIX + "/quiz/live/" + session.id(), host))
                            .get("state")
                            .get("phase")
                            .asString());
        });

        verify(live).goOn(STATION, session.id());
        verify(live).reveal(STATION, session.id());
    }

    @Test
    void whoConfiguresTestsHostsTooWhileAPlainMemberDoesNot() {
        assertTrue(StationPermission.TEST_CONFIGURE.includes(StationPermission.QUIZ_LIVE_HOST));

        harness.run((server, client) -> assertEquals(
                403,
                client.post(PREFIX + "/quiz/live", body("{\"catalogId\":4}"), harness.as(TestSessions.member(STATION)))
                        .code()));

        verify(live, never()).start(any(), any(), any(), anyInt(), anyBoolean());
    }
}
