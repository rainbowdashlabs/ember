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
import dev.chojo.ember.api.refusal.QuizRefusal;
import dev.chojo.ember.conf.file.elements.Api;
import dev.chojo.ember.feature.quiz.entity.QuestionConfig;
import dev.chojo.ember.feature.quiz.entity.QuizCatalog;
import dev.chojo.ember.feature.quiz.entity.QuizQuestion;
import dev.chojo.ember.feature.quiz.entity.QuizQuestionSource;
import dev.chojo.ember.feature.quiz.entity.QuizQuestionType;
import dev.chojo.ember.feature.quiz.entity.QuizSourceRef;
import dev.chojo.ember.feature.quiz.service.QuizConversionService;
import dev.chojo.ember.feature.quiz.service.QuizQuestionImageService;
import dev.chojo.ember.feature.quiz.service.QuizQuestionMoveService;
import dev.chojo.ember.feature.quiz.service.QuizQuestionPictureService;
import dev.chojo.ember.feature.quiz.service.QuizQuestionReportService;
import dev.chojo.ember.feature.quiz.service.QuizQuestionSanitizer;
import dev.chojo.ember.feature.quiz.service.QuizQuestionService;
import dev.chojo.ember.feature.quiz.service.QuizRouteGuards;
import dev.chojo.ember.feature.quiz.service.QuizSourceRefService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static dev.chojo.ember.api.RouteHarness.PREFIX;
import static dev.chojo.ember.api.RouteHarness.body;
import static dev.chojo.ember.api.RouteHarness.json;
import static dev.chojo.ember.api.RouteHarness.refusalOf;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Saving a question keeps its stored type unless the edit carries a question an AI rewrote as another type; then
 * the type changes first and the question no longer shows its main picture.
 */
class QuizQuestionRoutesTest {
    private static final int STATION = 3;
    private static final int QUESTION = 7;

    private final QuizQuestionService questions = mock(QuizQuestionService.class);
    private final QuizConversionService conversion = mock(QuizConversionService.class);
    private final QuizQuestionReportService reports = mock(QuizQuestionReportService.class);
    private final QuizRouteGuards guards = mock(QuizRouteGuards.class);
    private final QuizQuestionMoveService move = mock(QuizQuestionMoveService.class);
    private final QuizSourceRefService sources = mock(QuizSourceRefService.class);
    private final RouteHarness harness = RouteHarness.serving(new QuizQuestionRoutes(
            questions,
            mock(QuizQuestionSanitizer.class),
            mock(QuizQuestionImageService.class),
            mock(QuizQuestionPictureService.class),
            reports,
            guards,
            conversion,
            mock(Api.class),
            move,
            sources));

    private final QuizQuestion stored = new QuizQuestion(
            QUESTION,
            30,
            null,
            QuizQuestionType.FREE_ANSWER,
            "Wofür steht PSA?",
            "",
            "uploaded",
            1,
            true,
            new QuestionConfig.FreeAnswer(List.of("Persönliche Schutzausrüstung"), 1, 1),
            0,
            Instant.EPOCH,
            Instant.EPOCH,
            QuizQuestionSource.HUMAN,
            null);

    @BeforeEach
    void storedQuestion() {
        when(questions.findQuestion(QUESTION)).thenReturn(Optional.of(stored));
        when(questions.updateQuestion(
                        anyInt(), any(), any(), any(), any(), anyDouble(), anyBoolean(), anyString(), anyInt()))
                .thenReturn(true);
    }

    private void save(String json) {
        harness.run((server, client) -> {
            var editor = harness.as(TestSessions.member(STATION, StationPermission.TEST_CATALOG_EDIT));
            assertEquals(
                    200,
                    client.put(PREFIX + "/quiz/questions/" + QUESTION, body(json), editor)
                            .code());
        });
    }

    @Test
    void aReviewedConversionChangesTheTypeAndDropsThePicture() {
        save("""
                {"quizQuestionType":"TRUE_FALSE","title":"PSA schützt?","imageUrl":"uploaded",
                 "config":{"correctAnswer":true},"rewrittenByAi":true}""");

        verify(conversion).changeType(eq(stored), eq(QuizQuestionType.TRUE_FALSE), eq("PSA schützt?"), anyString());
        verify(questions)
                .updateQuestion(
                        eq(QUESTION),
                        any(),
                        eq("PSA schützt?"),
                        any(),
                        isNull(),
                        anyDouble(),
                        anyBoolean(),
                        anyString(),
                        anyInt());
        verify(questions).applyEditedSource(QUESTION, null, true);
    }

    @Test
    void aNewQuestionIsCreatedWithTheSourcesItRestsOn() {
        var catalog =
                new QuizCatalog(30, STATION, "Atemschutz", "", false, false, null, null, Instant.EPOCH, Instant.EPOCH);
        when(guards.requireOwnedCatalog(any(), eq(30))).thenReturn(catalog);
        when(sources.create(eq(STATION), any(), any())).thenReturn(stored);

        harness.run((server, client) -> {
            var editor = harness.as(TestSessions.member(STATION, StationPermission.TEST_CATALOG_EDIT));
            var answer = client.post(PREFIX + "/quiz/catalogs/30/questions", body("""
                    {"quizQuestionType":"FREE_ANSWER","title":"Wofür steht PSA?","config":{"lines":1},
                     "sources":[{"fileId":12,"title":"PSA","excerpt":"Persönliche Schutzausrüstung","version":3}]}"""), editor);
            assertEquals(201, answer.code());
        });

        var captor = ArgumentCaptor.forClass(List.class);
        verify(sources).create(eq(STATION), any(), captor.capture());
        var sent = (QuizSourceRef) captor.getValue().getFirst();
        assertEquals(12, sent.fileId());
        assertEquals(3, sent.version());
        assertEquals("Persönliche Schutzausrüstung", sent.excerpt());
    }

    @Test
    void theSourcesOfAQuestionAreReadByCatalogReaders() {
        when(guards.requireOwnedQuestion(any(), eq(QUESTION))).thenReturn(stored);
        when(sources.sourcesFor(any(), eq(QUESTION)))
                .thenReturn(new QuizSourceRefService.QuestionSources(
                        List.of(new QuizSourceRef(null, null, null, "Gelöscht", null, null, "Ein Satz")), 2));

        harness.run((server, client) -> {
            var reader = harness.as(TestSessions.member(STATION, StationPermission.TEST_CATALOG_VIEW));
            var listed = json(client.get(PREFIX + "/quiz/questions/" + QUESTION + "/sources", reader));
            assertEquals("Gelöscht", listed.get("sources").get(0).get("title").asString());
            assertEquals(2, listed.get("hidden").asInt());
            assertEquals(
                    403,
                    client.get(
                                    PREFIX + "/quiz/questions/" + QUESTION + "/sources",
                                    harness.as(TestSessions.member(STATION)))
                            .code());
        });
    }

    @Test
    void anExplanationIsSavedOnlyWhenSent() {
        save("""
                {"quizQuestionType":"FREE_ANSWER","title":"Wofür steht PSA?",
                 "config":{"answers":["Persönliche Schutzausrüstung"],"lines":1},"explanation":"Weil."}""");
        verify(questions).setExplanation(QUESTION, "Weil.");

        save("""
                {"quizQuestionType":"FREE_ANSWER","title":"Wofür steht PSA?",
                 "config":{"answers":["Persönliche Schutzausrüstung"],"lines":1}}""");
        verify(questions, times(1)).setExplanation(anyInt(), any());
    }

    @Test
    void anExplanationAloneIsSavedByAnEditor() {
        harness.run((server, client) -> {
            var editor = harness.as(TestSessions.member(STATION, StationPermission.TEST_CATALOG_EDIT));
            assertEquals(
                    200,
                    client.put(
                                    PREFIX + "/quiz/questions/" + QUESTION + "/explanation",
                                    body("{\"explanation\":\"Weil.\"}"),
                                    editor)
                            .code());
            var member = harness.as(TestSessions.member(STATION));
            assertEquals(
                    403,
                    client.put(
                                    PREFIX + "/quiz/questions/" + QUESTION + "/explanation",
                                    body("{\"explanation\":\"Nein.\"}"),
                                    member)
                            .code());
        });
        verify(questions).setExplanation(QUESTION, "Weil.");
        verify(questions, never()).setExplanation(QUESTION, "Nein.");
    }

    @Test
    void questionsMoveOnlyIntoAnOwnCatalogAndOnlyForEditors() {
        when(move.move(5, 6, List.of(7)))
                .thenReturn(new QuizQuestionMoveService.MoveResult(
                        0, List.of(new QuizQuestionMoveService.HeldQuestion(7, "Frage", List.of("Grundtest")))));
        when(guards.requireOwnedCatalog(any(), eq(9))).thenThrow(GeneralRefusal.NOT_HERE_OR_NOT_YOURS.raise());

        harness.run((server, client) -> {
            var editor = harness.as(TestSessions.member(STATION, StationPermission.TEST_CATALOG_EDIT));
            var moved = json(client.post(
                    PREFIX + "/quiz/catalogs/5/questions/move",
                    body("{\"questionIds\":[7],\"targetCatalogId\":6}"),
                    editor));
            assertEquals(
                    "Grundtest", moved.path("held").get(0).path("tests").get(0).asString());
            assertEquals(
                    GeneralRefusal.NOT_HERE_OR_NOT_YOURS,
                    refusalOf(client.post(
                            PREFIX + "/quiz/catalogs/5/questions/copy",
                            body("{\"questionIds\":[7],\"targetCatalogId\":9}"),
                            editor)));
            var viewer = harness.as(TestSessions.member(STATION, StationPermission.TEST_CATALOG_VIEW));
            assertEquals(
                    403,
                    client.post(
                                    PREFIX + "/quiz/catalogs/5/questions/move",
                                    body("{\"questionIds\":[7],\"targetCatalogId\":6}"),
                                    viewer)
                            .code());
        });
        verify(move, never()).copy(anyInt(), anyInt(), eq(9), any());
    }

    @Test
    void answersAnAiFilledInMarkTheQuestionUncheckedAndKeepItsType() {
        save("""
                {"quizQuestionType":"TRUE_FALSE","title":"Wofür steht PSA?",
                 "config":{"answers":["Persönliche Schutzausrüstung"],"lines":1},"editedByAi":true}""");

        verify(conversion, never()).changeType(any(), any(), any(), any());
        verify(questions).applyEditedSource(QUESTION, null, true);
    }

    @Test
    void anExplanationAnAiWroteMarksTheQuestionUnchecked() {
        harness.run((server, client) -> {
            var editor = harness.as(TestSessions.member(STATION, StationPermission.TEST_CATALOG_EDIT));
            client.put(
                    PREFIX + "/quiz/questions/" + QUESTION + "/explanation",
                    body("{\"explanation\":\"Weil.\"}"),
                    editor);
            verify(questions, never()).markRewrittenByAi(anyInt());
            client.put(
                    PREFIX + "/quiz/questions/" + QUESTION + "/explanation",
                    body("{\"explanation\":\"Weil.\",\"writtenByAi\":true}"),
                    editor);
        });
        verify(questions).markRewrittenByAi(QUESTION);
    }

    @Test
    void anotherTypeWithoutARewriteKeepsTheStoredType() {
        save("""
                {"quizQuestionType":"TRUE_FALSE","title":"Wofür steht PSA?","imageUrl":"uploaded",
                 "config":{"answers":["Persönliche Schutzausrüstung"],"lines":1}}""");

        verify(conversion, never()).changeType(any(), any(), any(), any());
        verify(questions)
                .updateQuestion(
                        eq(QUESTION),
                        any(),
                        any(),
                        any(),
                        eq("uploaded"),
                        anyDouble(),
                        anyBoolean(),
                        anyString(),
                        anyInt());
    }

    @Test
    void savingAnswersTheReportsItNames() {
        save("""
                {"quizQuestionType":"FREE_ANSWER","title":"Was heißt PSA?","imageUrl":"uploaded",
                 "config":{"answers":["Persönliche Schutzausrüstung"],"lines":1},"rewrittenByAi":true,
                 "resolvesReports":[11,12]}""");

        verify(reports).resolve(QUESTION, List.of(11, 12));
    }

    @Test
    void savingKeepsTheDifficultyItSends() {
        save("""
                {"quizQuestionType":"FREE_ANSWER","title":"Wofür steht PSA?","imageUrl":"uploaded",
                 "config":{"answers":["Persönliche Schutzausrüstung"],"lines":1},"difficulty":4}""");

        verify(questions).setDifficulty(QUESTION, 4);
    }

    @Test
    void savingWithoutADifficultyKeepsTheOneTheQuestionHasAndAClearTakesItAway() {
        save("""
                {"quizQuestionType":"FREE_ANSWER","title":"Wofür steht PSA?","imageUrl":"uploaded",
                 "config":{"answers":["Persönliche Schutzausrüstung"],"lines":1}}""");
        verify(questions, never()).setDifficulty(anyInt(), any());

        save("""
                {"quizQuestionType":"FREE_ANSWER","title":"Wofür steht PSA?","imageUrl":"uploaded",
                 "config":{"answers":["Persönliche Schutzausrüstung"],"lines":1},"clearDifficulty":true}""");
        verify(questions).setDifficulty(QUESTION, null);
    }

    @Test
    void aDifficultyOffTheScaleIsRefusedBeforeAnythingIsWritten() {
        harness.run((server, client) -> {
            var editor = harness.as(TestSessions.member(STATION, StationPermission.TEST_CATALOG_EDIT));
            assertEquals(
                    QuizRefusal.QUIZ_DIFFICULTY_OUT_OF_RANGE,
                    refusalOf(client.put(PREFIX + "/quiz/questions/" + QUESTION, body("""
                            {"quizQuestionType":"FREE_ANSWER","title":"Wofür steht PSA?",
                             "config":{"answers":["x"],"lines":1},"difficulty":11}"""), editor)));
        });
        verify(questions, never())
                .updateQuestion(anyInt(), any(), any(), any(), any(), anyDouble(), anyBoolean(), anyString(), anyInt());
    }
}
