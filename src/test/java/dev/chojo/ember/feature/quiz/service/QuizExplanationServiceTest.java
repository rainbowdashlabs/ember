/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.service;

import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.feature.quiz.entity.AiVendor;
import dev.chojo.ember.feature.quiz.entity.CatalogMetadata;
import dev.chojo.ember.feature.quiz.entity.DifficultyRange;
import dev.chojo.ember.feature.quiz.entity.QuestionConfig;
import dev.chojo.ember.feature.quiz.entity.QuizCatalog;
import dev.chojo.ember.feature.quiz.entity.QuizQuestion;
import dev.chojo.ember.feature.quiz.entity.QuizQuestionSource;
import dev.chojo.ember.feature.quiz.entity.QuizQuestionType;
import dev.chojo.ember.feature.quiz.service.QuizExplanationService.ExplainBatchRequest;
import dev.chojo.ember.feature.quiz.service.QuizExplanationService.ExplainQuestionRequest;
import dev.chojo.ember.feature.quiz.service.QuizExplanationService.ExplanationDraft;
import dev.chojo.ember.lifecycle.TaskScheduler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** An explanation is drafted for a person to read and never kept on its own. */
class QuizExplanationServiceTest {
    private static final int STATION = 4;
    private static final int ACCOUNT = 9;
    private static final int CATALOG = 30;

    private final AiService ai = mock(AiService.class);
    private final QuizCatalogService catalogs = mock(QuizCatalogService.class);
    private final QuizQuestionService questions = mock(QuizQuestionService.class);
    private final TaskScheduler scheduler = mock(TaskScheduler.class);
    private final QuizExplanationService service = new QuizExplanationService(ai, catalogs, questions, scheduler);
    private final AiCatalogContext context = new AiCatalogContext("Grundwissen", "", DifficultyRange.ANY, "de");

    @BeforeEach
    void stationOwnsTheCatalog() {
        var catalog = mock(QuizCatalog.class);
        when(catalog.stationId()).thenReturn(STATION);
        when(catalog.metadata()).thenReturn(CatalogMetadata.none());
        when(catalogs.findCatalog(CATALOG)).thenReturn(Optional.of(catalog));
        when(catalogs.aiContextOf(catalog)).thenReturn(context);
        doAnswer(call -> {
                    call.<Runnable>getArgument(1).run();
                    return true;
                })
                .when(scheduler)
                .background(anyString(), any());
    }

    private static QuizQuestion question(int id, QuizQuestionType type) {
        return new QuizQuestion(
                id,
                CATALOG,
                null,
                type,
                "Wie lang ist ein C-Schlauch?",
                "",
                null,
                1,
                true,
                new QuestionConfig.FreeAnswer(List.of("15 Meter"), 1, 1),
                0,
                Instant.EPOCH,
                Instant.EPOCH,
                QuizQuestionSource.HUMAN,
                null);
    }

    @Test
    void aDraftIsHandedBackAndNotKept() {
        when(questions.findQuestion(7)).thenReturn(Optional.of(question(7, QuizQuestionType.FREE_ANSWER)));
        when(ai.draftExplanation(
                        eq(STATION), eq(ACCOUNT), eq(AiVendor.CLAUDE), any(), contains("C-Schlauch"), eq(context)))
                .thenReturn("Ein C-Schlauch ist 15 Meter lang.");

        assertEquals(
                new ExplanationDraft(7, "Ein C-Schlauch ist 15 Meter lang.", null),
                service.draft(STATION, ACCOUNT, new ExplainQuestionRequest(7, AiVendor.CLAUDE, null)));
        verify(questions, never()).setExplanation(anyInt(), any());
    }

    @Test
    void aPictureQuestionIsRefusedBeforeTheProviderIsAsked() {
        when(questions.findQuestion(8)).thenReturn(Optional.of(question(8, QuizQuestionType.IMAGE_MATCH)));

        assertThrows(
                RefusalResponse.class,
                () -> service.draft(STATION, ACCOUNT, new ExplainQuestionRequest(8, null, null)));
        verifyNoInteractions(ai);
    }

    @Test
    void aBatchDraftsWhatItCanAndNamesWhatFailed() {
        when(questions.findQuestion(7)).thenReturn(Optional.of(question(7, QuizQuestionType.FREE_ANSWER)));
        when(ai.draftExplanation(anyInt(), anyInt(), any(), any(), anyString(), any()))
                .thenReturn("Weil.");

        String job = service.startBatch(STATION, ACCOUNT, new ExplainBatchRequest(List.of(7, 404), null, null));

        var polled = service.poll(STATION, job);
        assertTrue(polled.done());
        assertEquals(new ExplanationDraft(7, "Weil.", null), polled.results().getFirst());
        assertNotNull(polled.results().get(1).failure());
        assertThrows(RefusalResponse.class, () -> service.poll(STATION + 1, job));
        assertThrows(
                RefusalResponse.class,
                () -> service.startBatch(STATION, ACCOUNT, new ExplainBatchRequest(List.of(), null, null)));
    }
}
