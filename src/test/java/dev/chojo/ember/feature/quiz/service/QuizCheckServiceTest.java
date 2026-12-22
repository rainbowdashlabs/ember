/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.TestSessions;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.feature.quiz.entity.AiVendor;
import dev.chojo.ember.feature.quiz.entity.CatalogMetadata;
import dev.chojo.ember.feature.quiz.entity.DifficultyRange;
import dev.chojo.ember.feature.quiz.entity.QuestionConfig;
import dev.chojo.ember.feature.quiz.entity.QuizCatalog;
import dev.chojo.ember.feature.quiz.entity.QuizQuestion;
import dev.chojo.ember.feature.quiz.entity.QuizQuestionSource;
import dev.chojo.ember.feature.quiz.entity.QuizQuestionType;
import dev.chojo.ember.feature.quiz.repository.QuizQuestionReportRepository;
import dev.chojo.ember.feature.quiz.service.QuizCheckService.QuestionCheckBatchRequest;
import dev.chojo.ember.feature.quiz.service.QuizCheckService.QuestionCheckRequest;
import dev.chojo.ember.feature.quiz.service.QuizCheckService.QuestionCheckResult;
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
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * A check files each flaw the AI finds as an AI note on the question, after dropping the AI notes a former check left
 * there; a batch carries on past questions it cannot check.
 */
class QuizCheckServiceTest {
    private static final int STATION = 4;
    private static final int ACCOUNT = TestSessions.ACCOUNT_ID;
    private static final StationSession SESSION = StationSession.of(TestSessions.member(STATION));
    private static final int CATALOG = 30;

    private final AiService ai = mock(AiService.class);
    private final QuizCatalogService catalogs = mock(QuizCatalogService.class);
    private final QuizQuestionService questions = mock(QuizQuestionService.class);
    private final QuizQuestionReportRepository reports = mock(QuizQuestionReportRepository.class);
    private final TaskScheduler scheduler = mock(TaskScheduler.class);
    private final QuizSourceRefService sources = mock(QuizSourceRefService.class);
    private final QuizCheckService service = new QuizCheckService(ai, catalogs, questions, reports, sources, scheduler);
    private final AiCatalogContext context = new AiCatalogContext("Grundwissen", "", DifficultyRange.level(4), "de");

    @BeforeEach
    void stationOwnsTheCatalog() {
        when(sources.passagesOf(any(), anyInt())).thenReturn("");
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
                new QuestionConfig.FreeAnswer(List.of("20 Meter"), 1, 1),
                0,
                Instant.EPOCH,
                Instant.EPOCH,
                QuizQuestionSource.HUMAN,
                null);
    }

    @Test
    void findingsReplaceTheFormerAiNotesOfTheQuestion() {
        when(questions.findQuestion(7)).thenReturn(Optional.of(question(7, QuizQuestionType.FREE_ANSWER)));
        when(ai.checkQuestion(
                        eq(STATION), eq(ACCOUNT), eq(AiVendor.CLAUDE), any(), contains("C-Schlauch"), eq(context)))
                .thenReturn(List.of(
                        new QuizFinding(QuizFinding.Kind.FACTUAL_ERROR, "15 Meter, nicht 20."),
                        new QuizFinding(QuizFinding.Kind.UNCLEAR, "Welcher Schlauch?")));

        var result = service.check(SESSION, new QuestionCheckRequest(7, AiVendor.CLAUDE, null));

        assertEquals(new QuestionCheckResult(7, 2, null), result);
        verify(reports)
                .replaceAiFindings(7, List.of("Sachlich falsch: 15 Meter, nicht 20.", "Unklar: Welcher Schlauch?"));
    }

    @Test
    void aRamblingAnswerIsCutToTenShortFindings() {
        when(questions.findQuestion(7)).thenReturn(Optional.of(question(7, QuizQuestionType.FREE_ANSWER)));
        var many = java.util.stream.IntStream.range(0, 40)
                .mapToObj(i -> new QuizFinding(QuizFinding.Kind.OTHER, "x".repeat(5000)))
                .toList();
        when(ai.checkQuestion(anyInt(), anyInt(), any(), any(), anyString(), any()))
                .thenReturn(many);

        assertEquals(
                10,
                service.check(SESSION, new QuestionCheckRequest(7, null, null)).findings());
        verify(reports)
                .replaceAiFindings(
                        eq(7),
                        argThat(notes -> notes.size() == 10
                                && notes.stream()
                                        .allMatch(note -> note.length() == QuizQuestionReportService.MAX_NOTE_LENGTH)));
    }

    @Test
    void theWikiPassagesAQuestionRestsOnAreCheckedWithIt() {
        when(questions.findQuestion(7)).thenReturn(Optional.of(question(7, QuizQuestionType.FREE_ANSWER)));
        when(sources.passagesOf(SESSION, 7)).thenReturn("- Schläuche: \"Ein C-Schlauch ist 15 Meter lang.\"");
        when(ai.promptTemplate("check_sources", "de")).thenReturn("Stellen:\n{sources}\n");
        when(ai.checkQuestion(anyInt(), anyInt(), any(), any(), anyString(), any()))
                .thenReturn(List.of());

        service.check(SESSION, new QuestionCheckRequest(7, AiVendor.CLAUDE, null));

        verify(ai)
                .checkQuestion(
                        eq(STATION),
                        eq(ACCOUNT),
                        eq(AiVendor.CLAUDE),
                        any(),
                        contains("Stellen:\n- Schläuche: \"Ein C-Schlauch ist 15 Meter lang.\""),
                        eq(context));
    }

    @Test
    void aFailingProviderLeavesTheFormerFindings() {
        when(questions.findQuestion(7)).thenReturn(Optional.of(question(7, QuizQuestionType.FREE_ANSWER)));
        when(ai.checkQuestion(anyInt(), anyInt(), any(), any(), anyString(), any()))
                .thenThrow(new IllegalStateException("offline"));

        assertThrows(
                IllegalStateException.class, () -> service.check(SESSION, new QuestionCheckRequest(7, null, null)));
        verify(reports, never()).replaceAiFindings(anyInt(), any());
    }

    @Test
    void aPictureQuestionIsRefusedBeforeTheProviderIsAsked() {
        when(questions.findQuestion(8)).thenReturn(Optional.of(question(8, QuizQuestionType.IMAGE_MATCH)));

        assertThrows(RefusalResponse.class, () -> service.check(SESSION, new QuestionCheckRequest(8, null, null)));
        verifyNoInteractions(ai);
        verify(reports, never()).replaceAiFindings(anyInt(), any());
    }

    @Test
    void aBatchChecksWhatItCanAndNamesWhatFailed() {
        when(questions.findQuestion(7)).thenReturn(Optional.of(question(7, QuizQuestionType.FREE_ANSWER)));
        when(ai.checkQuestion(anyInt(), anyInt(), any(), any(), anyString(), any()))
                .thenReturn(List.of());

        String job = service.startBatch(SESSION, new QuestionCheckBatchRequest(List.of(7, 404), null, null));

        var polled = service.poll(STATION, job);
        assertTrue(polled.done());
        assertEquals(new QuestionCheckResult(7, 0, null), polled.results().getFirst());
        assertNotNull(polled.results().get(1).failure());
        assertThrows(
                RefusalResponse.class,
                () -> service.startBatch(SESSION, new QuestionCheckBatchRequest(List.of(), null, null)));
    }
}
