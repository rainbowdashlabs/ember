/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.service;

import dev.chojo.ember.api.refusal.QuizRefusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.feature.quiz.entity.AiVendor;
import dev.chojo.ember.feature.quiz.entity.CatalogMetadata;
import dev.chojo.ember.feature.quiz.entity.DifficultyRange;
import dev.chojo.ember.feature.quiz.entity.QuestionConfig;
import dev.chojo.ember.feature.quiz.entity.QuizCatalog;
import dev.chojo.ember.feature.quiz.entity.QuizQuestion;
import dev.chojo.ember.feature.quiz.entity.QuizQuestionSource;
import dev.chojo.ember.feature.quiz.entity.QuizQuestionType;
import dev.chojo.ember.feature.quiz.service.QuizRegenerationService.RegenerateBatchRequest;
import dev.chojo.ember.feature.quiz.service.QuizRegenerationService.RegenerateQuestionRequest;
import dev.chojo.ember.feature.quiz.service.QuizRegenerationService.RegeneratedQuestion;
import dev.chojo.ember.lifecycle.TaskScheduler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * A question is written again as its own type from its text and answers, with the catalog as context and the
 * correction asked for, and handed back without saving; other stations' and picture questions are refused before the
 * provider is asked.
 */
class QuizRegenerationServiceTest {
    private static final int STATION = 4;
    private static final int ACCOUNT = 9;
    private static final int CATALOG = 30;

    private final AiService ai = mock(AiService.class);
    private final QuizCatalogService catalogs = mock(QuizCatalogService.class);
    private final QuizQuestionService questions = mock(QuizQuestionService.class);
    private final TaskScheduler scheduler = mock(TaskScheduler.class);
    private final QuizRegenerationService service = new QuizRegenerationService(
            ai, catalogs, questions, new QuizExplanationService(ai, catalogs, questions, scheduler), scheduler);
    private final AiCatalogContext context = new AiCatalogContext("Grundwissen", "", DifficultyRange.level(5), "de");

    @BeforeEach
    void runBackgroundWorkAtOnce() {
        doAnswer(call -> {
                    call.<Runnable>getArgument(1).run();
                    return true;
                })
                .when(scheduler)
                .background(anyString(), any());
    }

    @BeforeEach
    void stationOwnsTheCatalog() {
        var catalog = mock(QuizCatalog.class);
        when(catalog.stationId()).thenReturn(STATION);
        when(catalog.metadata()).thenReturn(CatalogMetadata.none());
        when(catalogs.findCatalog(CATALOG)).thenReturn(Optional.of(catalog));
        when(catalogs.aiContextOf(catalog)).thenReturn(context);
    }

    private static QuizQuestion question(int id, int catalogId, QuizQuestionType type) {
        return question(id, catalogId, type, null);
    }

    private static QuizQuestion question(int id, int catalogId, QuizQuestionType type, Integer difficulty) {
        return new QuizQuestion(
                id,
                catalogId,
                null,
                type,
                "Wofür steht PSA?",
                "",
                null,
                2,
                true,
                new QuestionConfig.FreeAnswer(List.of("Persönliche Schutzausrüstung"), 1, 2),
                0,
                Instant.EPOCH,
                Instant.EPOCH,
                QuizQuestionSource.HUMAN,
                difficulty);
    }

    @Test
    void aProposalKeepsTheTypeAndCarriesTheCorrectionAndTheCatalog() {
        when(questions.findQuestion(7)).thenReturn(Optional.of(question(7, CATALOG, QuizQuestionType.FREE_ANSWER)));
        when(ai.regenerateQuestion(
                        eq(STATION),
                        eq(ACCOUNT),
                        eq(AiVendor.CLAUDE),
                        any(),
                        contains("Wofür steht PSA?"),
                        eq(QuizQuestionType.FREE_ANSWER),
                        any(),
                        eq("Gemeint ist die Ausrüstung"),
                        eq(context),
                        isNull()))
                .thenReturn(new AiService.GeneratedQuestion("Was heißt PSA?", "{}"));

        var proposal = service.propose(
                STATION,
                ACCOUNT,
                new RegenerateQuestionRequest(7, AiVendor.CLAUDE, null, "Gemeint ist die Ausrüstung"));

        assertEquals(
                new RegeneratedQuestion(7, QuizQuestionType.FREE_ANSWER, "Was heißt PSA?", "{}", null, null), proposal);
        verify(questions, never())
                .updateQuestion(
                        anyInt(), any(), any(), any(), any(), any(Double.class), any(Boolean.class), any(), anyInt());
    }

    @Test
    void aChosenShapeIsCheckedAndWrittenWithInsteadOfTheQuestionsOwn() {
        when(questions.findQuestion(7)).thenReturn(Optional.of(question(7, CATALOG, QuizQuestionType.FREE_ANSWER)));
        when(ai.regenerateQuestion(anyInt(), anyInt(), any(), any(), anyString(), any(), any(), any(), any(), any()))
                .thenReturn(new AiService.GeneratedQuestion("Was heißt PSA?", "{}"));
        var three = new GenerationShape(
                null, null, new GenerationShape.ShapeRange(3, 3), null, null, null, null, null, null, null, null, null);
        var turnedRound = new GenerationShape(
                null, null, new GenerationShape.ShapeRange(3, 1), null, null, null, null, null, null, null, null, null);

        service.propose(STATION, ACCOUNT, new RegenerateQuestionRequest(7, null, null, null, three));

        verify(ai)
                .regenerateQuestion(
                        anyInt(),
                        anyInt(),
                        any(),
                        any(),
                        anyString(),
                        any(),
                        argThat(shape -> new GenerationShape.ShapeRange(3, 3).equals(shape.samples())),
                        any(),
                        any(),
                        any());
        assertThrows(
                RefusalResponse.class,
                () -> service.propose(
                        STATION, ACCOUNT, new RegenerateQuestionRequest(7, null, null, null, turnedRound)));
    }

    @Test
    void aBatchWritesTheQuestionsOfATypeWithItsChosenPartsAndRefusesUnfitOnesBeforeStarting() {
        when(questions.findQuestion(7)).thenReturn(Optional.of(question(7, CATALOG, QuizQuestionType.FREE_ANSWER)));
        when(ai.regenerateQuestion(anyInt(), anyInt(), any(), any(), anyString(), any(), any(), any(), any(), any()))
                .thenReturn(new AiService.GeneratedQuestion("Was heißt PSA?", "{}"));
        var three = new GenerationShape(
                null, null, new GenerationShape.ShapeRange(3, 3), null, null, null, null, null, null, null, null, null);
        var turnedRound = new GenerationShape(
                null, null, new GenerationShape.ShapeRange(3, 1), null, null, null, null, null, null, null, null, null);

        service.poll(
                STATION,
                service.startBatch(
                        STATION,
                        ACCOUNT,
                        new RegenerateBatchRequest(
                                List.of(7), null, null, null, null, Map.of(QuizQuestionType.FREE_ANSWER, three))));

        verify(ai)
                .regenerateQuestion(
                        anyInt(),
                        anyInt(),
                        any(),
                        any(),
                        anyString(),
                        any(),
                        argThat(shape -> new GenerationShape.ShapeRange(3, 3).equals(shape.samples())),
                        any(),
                        any(),
                        any());
        assertThrows(
                RefusalResponse.class,
                () -> service.startBatch(
                        STATION,
                        ACCOUNT,
                        new RegenerateBatchRequest(
                                List.of(7),
                                null,
                                null,
                                null,
                                null,
                                Map.of(QuizQuestionType.FREE_ANSWER, turnedRound))));
    }

    /** A chosen level is asked for and carried by the proposal; without one the question's own level is kept. */
    @Test
    void aTargetLevelIsAskedForAndAQuestionKeepsItsOwnWithoutOne() {
        when(questions.findQuestion(7)).thenReturn(Optional.of(question(7, CATALOG, QuizQuestionType.FREE_ANSWER)));
        when(questions.findQuestion(8)).thenReturn(Optional.of(question(8, CATALOG, QuizQuestionType.FREE_ANSWER, 4)));
        when(ai.levelRequest(anyInt(), any(), any())).thenAnswer(call -> "level " + call.getArgument(0));
        when(ai.regenerateQuestion(anyInt(), anyInt(), any(), any(), anyString(), any(), any(), any(), any(), any()))
                .thenReturn(new AiService.GeneratedQuestion("Was heißt PSA?", "{}"));

        var chosen = service.propose(STATION, ACCOUNT, new RegenerateQuestionRequest(7, null, null, null, null, 6));
        var own = service.propose(STATION, ACCOUNT, new RegenerateQuestionRequest(8, null, null, null));
        var none = service.propose(STATION, ACCOUNT, new RegenerateQuestionRequest(7, null, null, null));

        assertEquals(6, chosen.difficulty());
        assertEquals(4, own.difficulty());
        assertNull(none.difficulty());
        verify(ai)
                .regenerateQuestion(
                        anyInt(), anyInt(), any(), any(), anyString(), any(), any(), any(), any(), eq("level 6"));
        verify(ai)
                .regenerateQuestion(
                        anyInt(), anyInt(), any(), any(), anyString(), any(), any(), any(), any(), eq("level 4"));
        assertThrows(
                RefusalResponse.class,
                () -> service.propose(STATION, ACCOUNT, new RegenerateQuestionRequest(7, null, null, null, null, 11)));

        var batch = service.poll(
                STATION,
                service.startBatch(
                        STATION, ACCOUNT, new RegenerateBatchRequest(List.of(7, 8), null, null, null, null, null, 2)));
        assertEquals(
                List.of(2, 2),
                batch.results().stream()
                        .map(result -> result.proposal().difficulty())
                        .toList());
        verify(ai, times(2))
                .regenerateQuestion(
                        anyInt(), anyInt(), any(), any(), anyString(), any(), any(), any(), any(), eq("level 2"));
        assertThrows(
                RefusalResponse.class,
                () -> service.startBatch(
                        STATION, ACCOUNT, new RegenerateBatchRequest(List.of(7), null, null, null, null, null, 11)));
    }

    @Test
    void aQuestionWithAnExplanationGetsOneForItsNewWording() {
        var explained = question(7, CATALOG, QuizQuestionType.FREE_ANSWER).withExplanation("Alte Erklärung");
        when(questions.findQuestion(7)).thenReturn(Optional.of(explained));
        when(ai.regenerateQuestion(anyInt(), anyInt(), any(), any(), anyString(), any(), any(), any(), any(), any()))
                .thenReturn(new AiService.GeneratedQuestion("Was heißt PSA?", "{}"));
        when(ai.draftExplanation(anyInt(), anyInt(), any(), any(), contains("Was heißt PSA?"), eq(context)))
                .thenReturn("Neue Erklärung");

        var proposal = service.propose(STATION, ACCOUNT, new RegenerateQuestionRequest(7, null, null, null));

        assertEquals("Neue Erklärung", proposal.explanation());
    }

    @Test
    void anotherStationsQuestionAndAPictureQuestionAreRefusedBeforeTheProviderIsAsked() {
        var foreignCatalog = mock(QuizCatalog.class);
        when(foreignCatalog.stationId()).thenReturn(99);
        when(catalogs.findCatalog(31)).thenReturn(Optional.of(foreignCatalog));
        when(questions.findQuestion(8)).thenReturn(Optional.of(question(8, 31, QuizQuestionType.FREE_ANSWER)));
        when(questions.findQuestion(9)).thenReturn(Optional.of(question(9, CATALOG, QuizQuestionType.IMAGE_MATCH)));

        var foreign = assertThrows(
                RefusalResponse.class,
                () -> service.propose(STATION, ACCOUNT, new RegenerateQuestionRequest(8, null, null, null)));
        var picture = assertThrows(
                RefusalResponse.class,
                () -> service.propose(STATION, ACCOUNT, new RegenerateQuestionRequest(9, null, null, null)));

        var missing = assertThrows(
                RefusalResponse.class,
                () -> service.propose(STATION, ACCOUNT, new RegenerateQuestionRequest(404, null, null, null)));

        assertEquals(QuizRefusal.AI_GENERATION_CATALOG_NOT_HERE.raise().getMessage(), foreign.getMessage());
        assertEquals(foreign.getMessage(), missing.getMessage());
        assertEquals(QuizRefusal.AI_GENERATION_TYPE_NOT_WRITTEN.raise().getMessage(), picture.getMessage());
        verifyNoInteractions(ai);
    }

    @Test
    void aBatchProposesWhatItCanAndNamesWhatFailedForTheStationThatAsked() {
        when(questions.findQuestion(7)).thenReturn(Optional.of(question(7, CATALOG, QuizQuestionType.FREE_ANSWER)));
        when(questions.findQuestion(9)).thenReturn(Optional.of(question(9, CATALOG, QuizQuestionType.IMAGE_MATCH)));
        when(ai.regenerateQuestion(
                        eq(STATION),
                        eq(ACCOUNT),
                        eq(AiVendor.CLAUDE),
                        any(),
                        any(),
                        eq(QuizQuestionType.FREE_ANSWER),
                        argThat(shape -> new GenerationShape.ShapeRange(1, 1).equals(shape.samples())),
                        eq("kürzer\nDie Abkürzung fehlt"),
                        eq(context),
                        isNull()))
                .thenReturn(new AiService.GeneratedQuestion("Was heißt PSA?", "{}"));

        String job = service.startBatch(
                STATION,
                ACCOUNT,
                new RegenerateBatchRequest(
                        List.of(7, 9, 404), AiVendor.CLAUDE, null, "kürzer", Map.of(7, "Die Abkürzung fehlt")));

        assertThrows(RefusalResponse.class, () -> service.poll(STATION + 1, job));
        var polled = service.poll(STATION, job);
        assertTrue(polled.done());
        assertEquals(3, polled.results().size());
        assertEquals(
                new RegeneratedQuestion(7, QuizQuestionType.FREE_ANSWER, "Was heißt PSA?", "{}", null, null),
                polled.results().getFirst().proposal());
        assertNull(polled.results().get(1).proposal());
        assertNotNull(polled.results().get(1).failure());
        assertNotNull(polled.results().get(2).failure());
        assertThrows(RefusalResponse.class, () -> service.poll(STATION, job));
    }

    @Test
    void aBatchWithoutQuestionsIsRefused() {
        assertThrows(
                RefusalResponse.class,
                () -> service.startBatch(
                        STATION, ACCOUNT, new RegenerateBatchRequest(List.of(), null, null, null, null)));
        verifyNoInteractions(scheduler);
    }
}
