/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.route;

import dev.chojo.ember.api.RouteHarness;
import dev.chojo.ember.api.refusal.GeneralRefusal;
import dev.chojo.ember.api.refusal.QuizRefusal;
import dev.chojo.ember.feature.media.entity.MediaContent;
import dev.chojo.ember.feature.quiz.entity.QuestionConfig;
import dev.chojo.ember.feature.quiz.entity.QuizQuestionType;
import dev.chojo.ember.feature.quiz.service.PublicQuizService;
import dev.chojo.ember.feature.quiz.service.PublicQuizService.PublicQuizCatalog;
import dev.chojo.ember.feature.quiz.service.PublicQuizService.PublicQuizQuestion;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static dev.chojo.ember.api.RouteHarness.PREFIX;
import static dev.chojo.ember.api.RouteHarness.header;
import static dev.chojo.ember.api.RouteHarness.json;
import static dev.chojo.ember.api.RouteHarness.refusalOf;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class PublicQuizRoutesTest {
    private static final UUID STATION = UUID.fromString("00000000-0000-0000-0000-000000000003");
    private static final String BASE = PREFIX + "/public/quiz/" + STATION;

    @Test
    void theTeaserListsCatalogsAndPicksAQuestion() {
        var quiz = mock(PublicQuizService.class);
        when(quiz.catalogs(STATION)).thenReturn(List.of(new PublicQuizCatalog(1, "Knoten", "")));
        when(quiz.randomQuestion(STATION, List.of(1, 2)))
                .thenReturn(new PublicQuizQuestion(
                        9,
                        QuizQuestionType.TRUE_FALSE,
                        "Welcher?",
                        "",
                        null,
                        new QuestionConfig.TrueFalse(true),
                        "Sand brennt nicht."));
        var harness = RouteHarness.serving(new PublicQuizRoutes(quiz));

        harness.run((server, client) -> {
            assertEquals(
                    "Knoten",
                    json(client.get(BASE + "/catalogs")).get(0).path("name").asString());
            var picked = client.get(BASE + "/random?catalogs=1,%202,");
            assertEquals(9, json(picked).path("id").asInt());
            assertEquals("Sand brennt nicht.", json(picked).path("explanation").asString());
            assertEquals(QuizRefusal.PUBLIC_QUIZ_CATALOGS_NOT_NAMED, refusalOf(client.get(BASE + "/random")));
            assertEquals(
                    QuizRefusal.PUBLIC_QUIZ_CATALOG_NOT_A_NUMBER, refusalOf(client.get(BASE + "/random?catalogs=x")));
            assertEquals(
                    QuizRefusal.PUBLIC_QUIZ_STATION_LINK_NOT_GOOD,
                    refusalOf(client.get(PREFIX + "/public/quiz/nord/catalogs")));
        });
    }

    /**
     * The pictures of a public question are served with a public cache; a malformed question id ends in
     * the same refusal as a picture that is not there, and a malformed picture key is no address at all.
     */
    @Test
    void thePicturesOfAPublicQuestionAreServed() {
        var quiz = mock(PublicQuizService.class);
        var picture = UUID.fromString("00000000-0000-0000-0000-0000000000a1");
        var image = new MediaContent(new byte[] {1, 2}, "image/webp");
        when(quiz.resolvePictureStation(STATION)).thenReturn(3);
        when(quiz.questionImage(3, 9, 512)).thenReturn(image);
        when(quiz.questionPicture(3, picture, 0)).thenReturn(image);
        when(quiz.questionImage(3, 10, 0)).thenThrow(QuizRefusal.QUIZ_PICTURE_NOT_HERE.raise());
        var harness = RouteHarness.serving(new PublicQuizRoutes(quiz));

        harness.run((server, client) -> {
            var main = client.get(BASE + "/questions/9/image?size=512");
            assertEquals(200, main.code());
            assertTrue(header(main, "Content-Type").startsWith("image/webp"));
            assertEquals("public, max-age=3600", header(main, "Cache-Control"));
            assertEquals(200, client.get(BASE + "/pictures/" + picture).code());
            assertEquals(QuizRefusal.QUIZ_PICTURE_NOT_HERE, refusalOf(client.get(BASE + "/questions/10/image")));
            assertEquals(QuizRefusal.QUIZ_PICTURE_NOT_HERE, refusalOf(client.get(BASE + "/questions/x/image")));
            assertEquals(GeneralRefusal.ADDRESS_NOT_AN_IDENTIFIER, refusalOf(client.get(BASE + "/pictures/nope")));
        });
    }
}
