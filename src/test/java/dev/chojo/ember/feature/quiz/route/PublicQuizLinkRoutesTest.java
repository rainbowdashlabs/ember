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
import dev.chojo.ember.feature.quiz.entity.AttemptStatus;
import dev.chojo.ember.feature.quiz.entity.QuestionConfig;
import dev.chojo.ember.feature.quiz.entity.QuizQuestion;
import dev.chojo.ember.feature.quiz.entity.QuizQuestionPicture;
import dev.chojo.ember.feature.quiz.entity.QuizQuestionSource;
import dev.chojo.ember.feature.quiz.entity.QuizQuestionType;
import dev.chojo.ember.feature.quiz.entity.QuizTest;
import dev.chojo.ember.feature.quiz.entity.QuizTestAttempt;
import dev.chojo.ember.feature.quiz.entity.QuizTestAttemptQuestion;
import dev.chojo.ember.feature.quiz.entity.TestStatus;
import dev.chojo.ember.feature.quiz.service.QuizAttemptService;
import dev.chojo.ember.feature.quiz.service.QuizLinkRateLimiter;
import dev.chojo.ember.feature.quiz.service.QuizPracticalService;
import dev.chojo.ember.feature.quiz.service.QuizQuestionImageService;
import dev.chojo.ember.feature.quiz.service.QuizQuestionPictureService;
import dev.chojo.ember.feature.quiz.service.QuizQuestionSanitizer;
import dev.chojo.ember.feature.quiz.service.QuizQuestionService;
import dev.chojo.ember.feature.quiz.service.QuizTestLinkService;
import dev.chojo.ember.feature.restriction.RestrictionMode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static dev.chojo.ember.api.RouteHarness.PREFIX;
import static dev.chojo.ember.api.RouteHarness.body;
import static dev.chojo.ember.api.RouteHarness.json;
import static dev.chojo.ember.api.RouteHarness.refusalOf;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * A test link is used without a session: the link shows the names, a picked name hands back a device token, and
 * the device answers only questions of its own attempt.
 */
class PublicQuizLinkRoutesTest {
    private static final String LINK = "link-token";
    private static final String DEVICE = "device-token";

    private final QuizTestLinkService links = mock(QuizTestLinkService.class);
    private final QuizAttemptService attempts = mock(QuizAttemptService.class);
    private final SubmitterHashService hashes = mock(SubmitterHashService.class);
    private final QuizPracticalService practical = mock(QuizPracticalService.class);
    private final QuizQuestionPictureService pictures = mock(QuizQuestionPictureService.class);
    private final RouteHarness harness = RouteHarness.serving(new PublicQuizLinkRoutes(
            links,
            attempts,
            mock(QuizQuestionService.class),
            new QuizQuestionSanitizer(),
            practical,
            mock(QuizQuestionImageService.class),
            pictures,
            new QuizLinkRateLimiter(Clock.systemUTC(), false),
            hashes,
            new Network()));

    private final QuizTest test = new QuizTest(
            4,
            3,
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
    private final QuizTestAttempt attempt = new QuizTestAttempt(
            9, 4, 7, AttemptStatus.IN_PROGRESS, Instant.EPOCH, null, null, null, 0, 1, false, 0, true);

    @BeforeEach
    void link() {
        when(links.openTest(LINK)).thenReturn(test);
        when(links.names(test)).thenReturn(List.of(new QuizTestLinkService.LinkName(7, "Lena M.", false)));
        when(links.attemptOf(DEVICE)).thenReturn(new QuizTestLinkService.LinkAttempt(test, attempt));
        when(hashes.hash(any(), anyInt())).thenReturn(new byte[32]);
        when(attempts.findAttemptQuestions(9)).thenReturn(List.of(new QuizTestAttemptQuestion(1, 9, 21, null, 0)));
    }

    @Test
    void theLinkShowsTheNamesAndAPickHandsBackTheDeviceToken() {
        when(links.claim(LINK, 7, false)).thenReturn(new QuizTestLinkService.Claim(DEVICE, attempt));

        harness.run((server, client) -> {
            var shown = json(client.get(PREFIX + "/public/quiz-link/" + LINK));
            assertEquals("Lena M.", shown.get("names").get(0).get("name").asString());
            var picked = json(client.post(PREFIX + "/public/quiz-link/" + LINK + "/claim", body("{\"memberId\":7}")));
            assertEquals(DEVICE, picked.get("attemptToken").asString());
            assertEquals(
                    QuizRefusal.QUIZ_LINK_NAME_NOT_HERE,
                    refusalOf(client.post(PREFIX + "/public/quiz-link/" + LINK + "/claim", body("{}"))));
        });
    }

    @Test
    void picksFromOneNetworkAreLimitedAtSomePoint() {
        when(links.claim(anyString(), anyInt(), anyBoolean()))
                .thenReturn(new QuizTestLinkService.Claim(DEVICE, attempt));

        harness.run((server, client) -> {
            for (int i = 0; i < QuizLinkRateLimiter.PICK_CAPACITY; i++) {
                assertEquals(
                        200,
                        client.post(PREFIX + "/public/quiz-link/" + LINK + "/claim", body("{\"memberId\":7}"))
                                .code());
            }
            assertEquals(
                    GeneralRefusal.REQUESTS_TOO_OFTEN,
                    refusalOf(client.post(PREFIX + "/public/quiz-link/" + LINK + "/claim", body("{\"memberId\":7}"))));
        });
    }

    @Test
    void aDeviceAnswersOnlyTheQuestionsOfItsAttempt() {
        harness.run((server, client) -> {
            assertEquals(
                    200,
                    client.post(
                                    PREFIX + "/public/quiz-attempt/" + DEVICE + "/answer",
                                    body("{\"questionId\":21,\"answer\":\"{}\"}"))
                            .code());
            assertEquals(
                    QuizRefusal.QUIZ_QUESTION_NOT_HERE,
                    refusalOf(client.post(
                            PREFIX + "/public/quiz-attempt/" + DEVICE + "/answer",
                            body("{\"questionId\":22,\"answer\":\"{}\"}"))));
            assertEquals(
                    QuizRefusal.QUIZ_QUESTION_PICTURE_NOT_HERE,
                    refusalOf(client.get(PREFIX + "/public/quiz-attempt/" + DEVICE + "/questions/22/image")));
        });

        verify(attempts).saveAnswer(9, 21, "{}");
        verify(attempts, never()).saveAnswer(9, 22, "{}");
    }

    @Test
    void theBackgroundCountGoesToTheDevicesAttempt() {
        when(links.countBackground(9)).thenReturn(true);

        harness.run((server, client) -> assertEquals(
                200,
                client.post(PREFIX + "/public/quiz-attempt/" + DEVICE + "/background", body("{}"))
                        .code()));

        verify(links).countBackground(9);
    }

    private static final String HANDED_IN = "handed-in-token";

    @Test
    void theDeviceGetsItsQuestionsWithoutTheirSolutions() {
        var question = new QuizQuestion(
                21,
                1,
                null,
                QuizQuestionType.TRUE_FALSE,
                "Wasser löscht Fettbrand?",
                "",
                null,
                1,
                true,
                new QuestionConfig.TrueFalse(false),
                0,
                Instant.EPOCH,
                Instant.EPOCH,
                QuizQuestionSource.HUMAN,
                null);
        when(attempts.view(attempt))
                .thenReturn(new QuizAttemptService.AttemptView(
                        List.of(new QuizTestAttemptQuestion(1, 9, 21, null, 0)), List.of(question), List.of()));

        harness.run((server, client) -> {
            var shown = json(client.get(PREFIX + "/public/quiz-attempt/" + DEVICE));
            assertEquals(
                    "Wasser löscht Fettbrand?",
                    shown.get("questionDetails").get(0).get("title").asString());
            assertFalse(shown.toString().contains("correctAnswer"));
        });
    }

    @Test
    void handingInGoesThroughThePracticalPartAndAHandedInAttemptTakesNoAnswers() {
        var handedIn = new QuizTestAttempt(
                10, 4, 8, AttemptStatus.SUBMITTED, Instant.EPOCH, Instant.EPOCH, null, null, 0, 1, false, 0, true);
        when(links.attemptOf(HANDED_IN)).thenReturn(new QuizTestLinkService.LinkAttempt(test, handedIn));
        when(practical.submit(attempt)).thenReturn(true).thenReturn(false);
        when(attempts.findAttemptById(9)).thenReturn(Optional.of(attempt));

        harness.run((server, client) -> {
            assertEquals(
                    200,
                    client.post(PREFIX + "/public/quiz-attempt/" + DEVICE + "/submit", body("{}"))
                            .code());
            assertEquals(
                    QuizRefusal.QUIZ_NOT_HANDED_IN,
                    refusalOf(client.post(PREFIX + "/public/quiz-attempt/" + DEVICE + "/submit", body("{}"))));
            assertEquals(
                    QuizRefusal.QUIZ_ALREADY_HANDED_IN,
                    refusalOf(client.post(
                            PREFIX + "/public/quiz-attempt/" + HANDED_IN + "/answer",
                            body("{\"questionId\":21,\"answer\":\"{}\"}"))));
        });

        verify(practical, times(2)).submit(attempt);
    }

    @Test
    void aPictureOfAQuestionOutsideTheAttemptIsNotServed() {
        var key = UUID.randomUUID();
        when(pictures.findInStation(key, 3))
                .thenReturn(Optional.of(new QuizQuestionPicture(1, 22, key, Instant.EPOCH)));

        harness.run((server, client) -> assertEquals(
                QuizRefusal.QUIZ_PICTURE_NOT_HERE,
                refusalOf(client.get(PREFIX + "/public/quiz-attempt/" + DEVICE + "/pictures/" + key))));

        verify(pictures, never()).read(anyInt(), any(), anyInt());
    }
}
