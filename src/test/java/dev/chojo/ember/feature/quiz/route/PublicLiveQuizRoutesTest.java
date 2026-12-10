/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.route;

import dev.chojo.ember.api.RouteHarness;
import dev.chojo.ember.api.refusal.GeneralRefusal;
import dev.chojo.ember.api.refusal.QuizRefusal;
import dev.chojo.ember.conf.file.elements.Network;
import dev.chojo.ember.feature.form.service.SubmitterHashService;
import dev.chojo.ember.feature.quiz.service.LiveQuizRateLimiter;
import dev.chojo.ember.feature.quiz.service.LiveQuizService;
import dev.chojo.ember.feature.quiz.service.LiveQuizSession;
import dev.chojo.ember.feature.quiz.service.LiveQuizSessions;
import dev.chojo.ember.feature.quiz.service.LiveQuizSignals;
import dev.chojo.ember.feature.quiz.service.LiveQuizViews;
import dev.chojo.ember.feature.quiz.service.QuizQuestionImageService;
import dev.chojo.ember.feature.quiz.service.QuizQuestionPictureService;
import dev.chojo.ember.feature.quiz.service.QuizQuestionSanitizer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import static dev.chojo.ember.api.RouteHarness.PREFIX;
import static dev.chojo.ember.api.RouteHarness.body;
import static dev.chojo.ember.api.RouteHarness.json;
import static dev.chojo.ember.api.RouteHarness.refusalOf;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Phones join a live quiz without a session: the code shows the names and a picked name hands back a token. */
class PublicLiveQuizRoutesTest {
    private static final String TOKEN = "participant-token";

    private final LiveQuizService live = mock(LiveQuizService.class);
    private final SubmitterHashService hashes = mock(SubmitterHashService.class);
    private final LiveQuizViews views = new LiveQuizViews(new QuizQuestionSanitizer());
    private final QuizQuestionImageService images = mock(QuizQuestionImageService.class);
    private final RouteHarness harness = RouteHarness.serving(new PublicLiveQuizRoutes(
            live,
            views,
            new LiveQuizSignals(new LiveQuizSessions(), views),
            images,
            mock(QuizQuestionPictureService.class),
            new LiveQuizRateLimiter(Clock.fixed(Instant.EPOCH, ZoneOffset.UTC), false),
            hashes,
            new Network()));
    private final LiveQuizSession session =
            new LiveQuizSessions().open(new LiveQuizSession.Setup(3, 4, "Knoten", List.of(7), 30, false));

    @BeforeEach
    void code() {
        when(live.joinable(session.code())).thenReturn(session);
        when(live.names(session)).thenReturn(List.of(new LiveQuizService.JoinName(7, "Lena M.", false)));
        when(hashes.hash(any(), anyInt())).thenReturn(new byte[32]);
    }

    @Test
    void theCodeShowsTheNamesAndAPickHandsBackTheToken() {
        when(live.join(session, 7)).thenReturn(TOKEN);
        when(live.participant(session, TOKEN)).thenReturn(new LiveQuizSession.LiveQuizParticipant(7, "Lena M."));
        var base = PREFIX + "/public/live/" + session.code();

        harness.run((server, client) -> {
            var shown = json(client.get(base));
            assertEquals("Knoten", shown.get("title").asString());
            assertEquals("Lena M.", shown.get("names").get(0).get("name").asString());
            assertEquals(
                    TOKEN,
                    json(client.post(base + "/join", body("{\"memberId\":7}")))
                            .get("participantToken")
                            .asString());
            assertEquals(QuizRefusal.QUIZ_LIVE_NAME_NOT_HERE, refusalOf(client.post(base + "/join", body("{}"))));
            assertEquals(
                    "Lena M.",
                    json(client.get(base + "/participant/" + TOKEN)).get("name").asString());
        });
    }

    @Test
    void opensFromOneNetworkAreLimitedAtSomePoint() {
        when(live.join(any(), anyInt())).thenReturn(TOKEN);

        harness.run((server, client) -> {
            for (int i = 0; i < LiveQuizRateLimiter.OPEN_CAPACITY; i++) {
                assertEquals(
                        200,
                        client.get(PREFIX + "/public/live/" + session.code()).code());
            }
            assertEquals(
                    GeneralRefusal.REQUESTS_TOO_OFTEN,
                    refusalOf(client.post(
                            PREFIX + "/public/live/" + session.code() + "/join", body("{\"memberId\":7}"))));
        });
    }

    @Test
    void tryingTokensCountsAgainstTheNetworkWhileAJoinedPhoneIsCountedOnItsOwn() {
        when(live.participant(session, TOKEN)).thenReturn(new LiveQuizSession.LiveQuizParticipant(7, "Lena M."));
        when(live.participant(session, "guess")).thenThrow(QuizRefusal.QUIZ_LIVE_PARTICIPANT_NOT_HERE.raise());
        var base = PREFIX + "/public/live/" + session.code() + "/participant/";

        harness.run((server, client) -> {
            assertEquals(QuizRefusal.QUIZ_LIVE_PARTICIPANT_NOT_HERE, refusalOf(client.get(base + "guess")));
            for (int i = 1; i < LiveQuizRateLimiter.OPEN_CAPACITY; i++) client.get(base + "guess");
            assertEquals(GeneralRefusal.REQUESTS_TOO_OFTEN, refusalOf(client.get(base + "guess")));
            for (int i = 0; i < LiveQuizRateLimiter.PARTICIPANT_CAPACITY; i++) {
                assertEquals(200, client.get(base + TOKEN).code());
            }
            assertEquals(GeneralRefusal.REQUESTS_TOO_OFTEN, refusalOf(client.get(base + TOKEN)));
        });
    }

    @Test
    void aJoinedPhoneAnswersAndSeesItsStateButNoPictureOfAnotherQuestion() {
        var participant = new LiveQuizSession.LiveQuizParticipant(7, "Lena M.");
        when(live.participant(session, TOKEN)).thenReturn(participant);
        var base = PREFIX + "/public/live/" + session.code() + "/participant/" + TOKEN;

        harness.run((server, client) -> {
            assertEquals(
                    "LOBBY", json(client.get(base)).get("state").get("phase").asString());
            assertEquals(
                    200,
                    client.post(base + "/answer", body("{\"questionId\":7,\"answer\":\"{}\"}"))
                            .code());
            assertEquals(QuizRefusal.QUIZ_LIVE_ANSWER_NOT_TAKEN, refusalOf(client.post(base + "/answer", body("{}"))));
            assertEquals(
                    QuizRefusal.QUIZ_QUESTION_PICTURE_NOT_HERE, refusalOf(client.get(base + "/questions/7/image")));
        });

        verify(live).answer(session, participant, 7, "{}");
    }

    @Test
    void anUnknownCodeLeadsNowhere() {
        when(live.joinable(anyString())).thenThrow(QuizRefusal.QUIZ_LIVE_NOT_HERE.raise());

        harness.run((server, client) ->
                assertEquals(QuizRefusal.QUIZ_LIVE_NOT_HERE, refusalOf(client.get(PREFIX + "/public/live/ZZZZZZ"))));
    }
}
