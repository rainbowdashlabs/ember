/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.service;

import dev.chojo.ember.feature.quiz.entity.AttemptStatus;
import dev.chojo.ember.feature.quiz.entity.CatalogMetadata;
import dev.chojo.ember.feature.quiz.entity.DifficultyRange;
import dev.chojo.ember.feature.quiz.entity.QuestionConfig;
import dev.chojo.ember.feature.quiz.entity.QuizCatalog;
import dev.chojo.ember.feature.quiz.entity.QuizQuestion;
import dev.chojo.ember.feature.quiz.entity.QuizQuestionSource;
import dev.chojo.ember.feature.quiz.entity.QuizQuestionType;
import dev.chojo.ember.feature.quiz.entity.QuizTestAnswer;
import dev.chojo.ember.feature.quiz.entity.QuizTestAttempt;
import dev.chojo.ember.feature.quiz.repository.QuizTestRepository;
import dev.chojo.ember.feature.quiz.service.QuizAiGradingService.GradeProposal;
import dev.chojo.ember.feature.quiz.service.QuizAiGradingService.GradeRequest;
import dev.chojo.ember.lifecycle.TaskScheduler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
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
import static org.mockito.Mockito.when;

/** Each open free answer gets a proposal kept beside it; a blank one gets none, a failed one names why. */
class QuizAiGradingServiceTest {
    private static final int STATION = 4;
    private static final int ACCOUNT = 9;
    private static final int CATALOG = 30;

    private final AiService ai = mock(AiService.class);
    private final QuizCatalogService catalogs = mock(QuizCatalogService.class);
    private final QuizQuestionService questions = mock(QuizQuestionService.class);
    private final QuizTestRepository tests = mock(QuizTestRepository.class);
    private final TaskScheduler scheduler = mock(TaskScheduler.class);
    private final QuizAiGradingService service = new QuizAiGradingService(ai, catalogs, questions, tests, scheduler);
    private final AiCatalogContext context = new AiCatalogContext("Grundwissen", "", DifficultyRange.level(4), "de");

    @BeforeEach
    void setUp() {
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
        when(questions.findQuestion(7))
                .thenReturn(Optional.of(new QuizQuestion(
                        7,
                        CATALOG,
                        null,
                        QuizQuestionType.FREE_ANSWER,
                        "Wofür steht PSA?",
                        "",
                        null,
                        2,
                        false,
                        new QuestionConfig.FreeAnswer(List.of("Persönliche Schutzausrüstung"), 1, 1),
                        0,
                        Instant.EPOCH,
                        Instant.EPOCH,
                        QuizQuestionSource.HUMAN,
                        null)));
    }

    private static QuizTestAnswer answer(int id, String json) {
        return new QuizTestAnswer(id, 3, 7, null, json, null, false, 0, null, null, false, null, null);
    }

    private static QuizTestAttempt attempt() {
        return new QuizTestAttempt(
                3, 1, 5, AttemptStatus.SUBMITTED, Instant.EPOCH, Instant.EPOCH, null, null, 0, 2, false, 0, false);
    }

    @Test
    void aProposalIsKeptBesideTheAnswerAndABlankAnswerGetsNone() {
        when(tests.findAnswersForAiGrading(List.of(3)))
                .thenReturn(List.of(answer(11, "{\"text\":\"Schutzkleidung\"}"), answer(12, "{\"text\":\" \"}")));
        when(ai.gradeAnswer(
                        eq(STATION),
                        eq(ACCOUNT),
                        any(),
                        any(),
                        contains("PSA"),
                        eq(2.0),
                        eq(1.0),
                        eq("Schutzkleidung"),
                        eq(context)))
                .thenReturn(new AiService.AiGrade(2, "Richtig, aber nicht in der Musterlösung.", true));

        when(tests.proposeGrade(eq(11), anyString(), eq(2.0), anyString(), eq(true)))
                .thenReturn(true);

        String job = service.startForAttempt(STATION, ACCOUNT, attempt(), new GradeRequest(null, null));

        var polled = service.poll(STATION, job);
        assertTrue(polled.done());
        assertEquals(
                List.of(new GradeProposal(11, 3, 2.0, "Richtig, aber nicht in der Musterlösung.", true, null)),
                polled.results());
        verify(tests)
                .proposeGrade(11, "{\"text\":\"Schutzkleidung\"}", 2, "Richtig, aber nicht in der Musterlösung.", true);
        verify(tests, never()).proposeGrade(eq(12), anyString(), any(Double.class), any(), any(Boolean.class));
    }

    @Test
    void typedGapsAreJudgedGapByGapAndTheirPointsFollowTheVerdicts() {
        when(questions.findQuestion(8))
                .thenReturn(Optional.of(new QuizQuestion(
                        8,
                        CATALOG,
                        null,
                        QuizQuestionType.FILL_IN_THE_BLANK,
                        "Ergänze den Lückentext.",
                        "",
                        null,
                        2,
                        true,
                        new QuestionConfig.FillInTheBlank(
                                "Die Feuerwehr löscht [Brände] und rettet [Menschen].",
                                List.of("Brände", "Menschen"),
                                List.of(),
                                0),
                        0,
                        Instant.EPOCH,
                        Instant.EPOCH,
                        QuizQuestionSource.HUMAN,
                        null)));
        String given = "{\"gaps\":{\"0\":\"Feuer\",\"1\":\"Leben\"}}";
        when(tests.findAnswersForAiGrading(List.of(3)))
                .thenReturn(List.of(
                        new QuizTestAnswer(13, 3, 8, null, given, 0.0, true, 0, null, null, false, null, null)));
        when(ai.gradeParts(
                        eq(STATION),
                        eq(ACCOUNT),
                        any(),
                        any(),
                        anyString(),
                        eq(List.of("Feuer", "Leben")),
                        eq(context)))
                .thenReturn(new AiService.AiPartsGrade(List.of(true, false), "Feuer passt, Leben nicht."));
        when(tests.proposeGrade(13, given, 1.0, "Feuer passt, Leben nicht.", false, List.of(true, false)))
                .thenReturn(true);

        var polled = service.poll(
                STATION, service.startForAttempt(STATION, ACCOUNT, attempt(), new GradeRequest(null, null)));

        assertEquals(
                List.of(new GradeProposal(13, 3, 1.0, "Feuer passt, Leben nicht.", false, null)), polled.results());
    }

    @Test
    void aTestGradesOnlyHandedInAttemptsAndAFailureIsNamed() {
        var running = new QuizTestAttempt(
                4, 1, 6, AttemptStatus.IN_PROGRESS, Instant.EPOCH, null, null, null, 0, 2, false, 0, false);
        when(tests.findAttempts(1)).thenReturn(List.of(attempt(), running));
        when(tests.findAnswersForAiGrading(List.of(3))).thenReturn(List.of(answer(11, "{\"text\":\"Schutz\"}")));
        when(ai.gradeAnswer(
                        any(Integer.class),
                        any(Integer.class),
                        any(),
                        any(),
                        anyString(),
                        any(Double.class),
                        any(Double.class),
                        anyString(),
                        any()))
                .thenThrow(new IllegalStateException("offline"));

        String job = service.startForTest(STATION, ACCOUNT, 1, new GradeRequest(null, null));

        var result = service.poll(STATION, job).results().getFirst();
        assertNotNull(result.failure());
        verify(tests).findAnswersForAiGrading(List.of(3));
    }

    @Test
    void aProposalForAnAnswerChangedMeanwhileIsNotReported() {
        when(tests.findAnswersForAiGrading(List.of(3))).thenReturn(List.of(answer(11, "{\"text\":\"Schutz\"}")));
        when(ai.gradeAnswer(
                        any(Integer.class),
                        any(Integer.class),
                        any(),
                        any(),
                        anyString(),
                        any(Double.class),
                        any(Double.class),
                        anyString(),
                        any()))
                .thenReturn(new AiService.AiGrade(1, "Teilweise.", false));
        when(tests.proposeGrade(eq(11), anyString(), any(Double.class), anyString(), any(Boolean.class)))
                .thenReturn(false);

        String job = service.startForAttempt(STATION, ACCOUNT, attempt(), new GradeRequest(null, null));

        assertTrue(service.poll(STATION, job).results().isEmpty());
    }

    @Test
    void anEnumerationIsSplitIntoItsWrittenLinesAndEarnsTheShareOfItsExpectedItems() {
        var enumeration = new QuizQuestion(
                9,
                CATALOG,
                null,
                QuizQuestionType.ENUMERATION,
                "Nenne zwei Löschmittel.",
                "",
                null,
                2,
                true,
                new QuestionConfig.Enumeration(List.of("Wasser", "Schaum", "Pulver"), 2, false, 0),
                0,
                Instant.EPOCH,
                Instant.EPOCH,
                QuizQuestionSource.HUMAN,
                null);

        when(questions.findQuestion(9)).thenReturn(Optional.of(enumeration));
        String given = "{\"items\":[\"Wasser\",\" \",\"Sand\"]}";
        when(tests.findAnswersForAiGrading(List.of(3)))
                .thenReturn(List.of(
                        new QuizTestAnswer(14, 3, 9, null, given, 1.0, true, 0, null, null, false, null, null)));
        when(ai.gradeParts(anyInt(), anyInt(), any(), any(), anyString(), eq(List.of("Wasser", "Sand")), any()))
                .thenReturn(new AiService.AiPartsGrade(List.of(true, true), "Sand löscht auch."));
        when(tests.proposeGrade(14, given, 2.0, "Sand löscht auch.", false, List.of(true, true)))
                .thenReturn(true);

        var polled = service.poll(
                STATION, service.startForAttempt(STATION, ACCOUNT, attempt(), new GradeRequest(null, null)));

        assertEquals(List.of(new GradeProposal(14, 3, 2.0, "Sand löscht auch.", false, null)), polled.results());
        assertEquals(
                List.of("Wasser", "Sand"),
                QuizAiGradingService.partsOf(enumeration.config(), "{\"items\":[\"Wasser\",\" \",\"Sand\"]}"));
        assertEquals(
                1.0, QuizAiGradingService.pointsOfParts(enumeration, List.of(true, false), List.of("Wasser", "Sand")));
        assertEquals(
                2.0,
                QuizAiGradingService.pointsOfParts(
                        enumeration, List.of(true, true, true), List.of("Wasser", "Sand", "Erde")));
    }
}
