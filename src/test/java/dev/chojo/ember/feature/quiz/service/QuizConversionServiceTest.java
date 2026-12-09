/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.service;

import dev.chojo.ember.api.refusal.QuizRefusal;
import dev.chojo.ember.api.refusal.Refusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.feature.quiz.entity.AiVendor;
import dev.chojo.ember.feature.quiz.entity.CatalogMetadata;
import dev.chojo.ember.feature.quiz.entity.DifficultyRange;
import dev.chojo.ember.feature.quiz.entity.QuestionConfig;
import dev.chojo.ember.feature.quiz.entity.QuizCatalog;
import dev.chojo.ember.feature.quiz.entity.QuizQuestion;
import dev.chojo.ember.feature.quiz.entity.QuizQuestionSource;
import dev.chojo.ember.feature.quiz.entity.QuizQuestionType;
import dev.chojo.ember.feature.quiz.service.QuizConversionService.BatchConvertRequest;
import dev.chojo.ember.feature.quiz.service.QuizConversionService.ConvertQuestionRequest;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * A question is rewritten as another type from its text and answers: one is proposed without saving, a batch is
 * saved question by question as unchecked AI questions with the questions in use listed, and picture types and other
 * stations' questions are refused before the provider is asked.
 */
class QuizConversionServiceTest {
    private static final int STATION = 4;
    private static final int ACCOUNT = 9;
    private static final int CATALOG = 30;
    private static final String MC_CONFIG = """
            {"options":[{"text":"Persönliche Schutzausrüstung","correct":true},{"text":"Pflicht-Schutzanzug","correct":false}],"pointsPerCorrect":1}""";

    private final AiService ai = mock(AiService.class);
    private final QuizCatalogService catalogs = mock(QuizCatalogService.class);
    private final QuizQuestionService questions = mock(QuizQuestionService.class);
    private final QuizConversionService service = new QuizConversionService(ai, catalogs, questions);

    @BeforeEach
    void stationOwnsTheCatalog() {
        var catalog = mock(QuizCatalog.class);
        when(catalog.stationId()).thenReturn(STATION);
        when(catalog.metadata()).thenReturn(CatalogMetadata.none());
        when(catalogs.findCatalog(CATALOG)).thenReturn(Optional.of(catalog));
    }

    private static QuizQuestion free(int id, String title, @Nullable String imageUrl) {
        return new QuizQuestion(
                id,
                CATALOG,
                null,
                QuizQuestionType.FREE_ANSWER,
                title,
                "",
                imageUrl,
                2,
                true,
                new QuestionConfig.FreeAnswer(List.of("Persönliche Schutzausrüstung"), 1, 2),
                0,
                Instant.EPOCH,
                Instant.EPOCH,
                QuizQuestionSource.HUMAN,
                null);
    }

    @Test
    void aProposalIsTheProvidersQuestionAndSavesNothing() {
        var question = free(7, "Wofür steht PSA?", null);
        when(questions.findQuestion(7)).thenReturn(Optional.of(question));
        when(ai.convertQuestion(
                        eq(STATION),
                        eq(ACCOUNT),
                        eq(AiVendor.CLAUDE),
                        any(),
                        contains("Wofür steht PSA?"),
                        eq(QuizQuestionType.MULTIPLE_CHOICE),
                        any()))
                .thenReturn(new AiService.GeneratedQuestion("Wofür steht PSA?", MC_CONFIG));

        var proposal = service.propose(
                STATION,
                ACCOUNT,
                new ConvertQuestionRequest(7, QuizQuestionType.MULTIPLE_CHOICE, AiVendor.CLAUDE, null));

        assertEquals(QuizQuestionType.MULTIPLE_CHOICE, proposal.quizQuestionType());
        assertEquals(MC_CONFIG, proposal.config());
        verify(questions, never()).changeType(anyInt(), any(), anyString(), anyString());
        verify(questions, never()).markRewrittenByAi(anyInt());
    }

    @Test
    void aQuestionInUseIsNotProposed() {
        when(questions.findQuestion(7)).thenReturn(Optional.of(free(7, "Wofür steht PSA?", null)));
        when(questions.isInUse(7)).thenReturn(true);

        assertEquals(
                QuizRefusal.QUIZ_QUESTION_IN_USE,
                refusalOf(() -> service.propose(
                        STATION,
                        ACCOUNT,
                        new ConvertQuestionRequest(7, QuizQuestionType.MULTIPLE_CHOICE, null, null))));
        verifyNoInteractions(ai);
    }

    @Test
    void aPictureTypeIsNoTarget() {
        assertEquals(
                QuizRefusal.AI_GENERATION_TYPE_NOT_WRITTEN,
                refusalOf(() -> service.propose(
                        STATION, ACCOUNT, new ConvertQuestionRequest(7, QuizQuestionType.IMAGE_MATCH, null, null))));
        assertEquals(
                QuizRefusal.AI_GENERATION_TYPE_NOT_WRITTEN,
                refusalOf(() -> service.convertAll(
                        STATION,
                        ACCOUNT,
                        CATALOG,
                        new BatchConvertRequest(List.of(7), QuizQuestionType.IMAGE_LABEL, null, null))));
        verifyNoInteractions(ai);
    }

    @Test
    void anotherStationsQuestionIsRefused() {
        var foreign = mock(QuizCatalog.class);
        when(foreign.stationId()).thenReturn(STATION + 1);
        when(catalogs.findCatalog(31)).thenReturn(Optional.of(foreign));
        var question = mock(QuizQuestion.class);
        when(question.catalogId()).thenReturn(31);
        when(questions.findQuestion(8)).thenReturn(Optional.of(question));

        assertEquals(
                QuizRefusal.AI_GENERATION_CATALOG_NOT_HERE,
                refusalOf(() -> service.propose(
                        STATION,
                        ACCOUNT,
                        new ConvertQuestionRequest(8, QuizQuestionType.MULTIPLE_CHOICE, null, null))));
        verifyNoInteractions(ai);
    }

    @Test
    void aBatchSavesTheChosenQuestionsAsUncheckedAiQuestionsAndListsTheFailures() {
        var withPicture = free(7, "Wofür steht PSA?", "uploaded");
        var failing = free(8, "Wofür steht UVV?", null);
        var notChosen = free(9, "Wofür steht RTW?", null);
        when(ai.convertQuestion(anyInt(), anyInt(), any(), any(), contains("PSA"), any(), any()))
                .thenReturn(new AiService.GeneratedQuestion("Wofür steht PSA?", MC_CONFIG));
        when(ai.convertQuestion(anyInt(), anyInt(), any(), any(), contains("UVV"), any(), any()))
                .thenThrow(new IllegalStateException("nothing fitting"));
        when(questions.changeType(7, QuizQuestionType.MULTIPLE_CHOICE, "Wofür steht PSA?", MC_CONFIG))
                .thenReturn(Optional.of(withPicture));
        var inUse = free(10, "Wofür steht DLK?", null);
        var alreadyChoice = new QuizQuestion(
                11,
                CATALOG,
                null,
                QuizQuestionType.MULTIPLE_CHOICE,
                "Schon Auswahl",
                "",
                null,
                1,
                true,
                new QuestionConfig.MultipleChoice(List.of(), 1),
                0,
                Instant.EPOCH,
                Instant.EPOCH,
                QuizQuestionSource.HUMAN,
                null);
        when(questions.findQuestions(CATALOG))
                .thenReturn(List.of(withPicture, failing, notChosen, inUse, alreadyChoice));
        when(questions.isInUse(10)).thenReturn(true);
        var context = new AiCatalogContext("Grundwissen", "", DifficultyRange.level(4), "en");
        when(catalogs.aiContextOf(any())).thenReturn(context);

        var result = service.convertAll(
                STATION,
                ACCOUNT,
                CATALOG,
                new BatchConvertRequest(List.of(7, 8, 10, 11), QuizQuestionType.MULTIPLE_CHOICE, null, null));

        assertEquals(1, result.generatedCount());
        assertEquals(2, result.errors().size());
        assertEquals("Wofür steht UVV?: nothing fitting", result.errors().getFirst());
        assertTrue(result.errors().get(1).startsWith("Wofür steht DLK?: "));
        verify(questions).markRewrittenByAi(7);
        verify(questions, never()).markRewrittenByAi(8);
        verify(questions, never()).markRewrittenByAi(9);
        verify(questions, never()).markRewrittenByAi(10);
        verify(questions, never()).markRewrittenByAi(11);
        verify(ai)
                .convertQuestion(
                        eq(STATION),
                        eq(ACCOUNT),
                        eq(AiVendor.OPENAI),
                        any(),
                        contains("PSA"),
                        eq(QuizQuestionType.MULTIPLE_CHOICE),
                        eq(context));
        verify(questions)
                .updateQuestion(eq(7), any(), any(), any(), eq(null), anyDouble(), eq(true), anyString(), anyInt());
    }

    private static Refusal refusalOf(Executable call) {
        return assertThrows(RefusalResponse.class, call).refusal();
    }
}
