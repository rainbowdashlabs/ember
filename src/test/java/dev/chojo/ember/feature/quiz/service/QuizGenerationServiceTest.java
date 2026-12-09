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
import dev.chojo.ember.feature.quiz.entity.DifficultyRange;
import dev.chojo.ember.feature.quiz.entity.QuestionConfig;
import dev.chojo.ember.feature.quiz.entity.QuestionConfig.MultipleChoice.ChoiceOption;
import dev.chojo.ember.feature.quiz.entity.QuizCatalog;
import dev.chojo.ember.feature.quiz.entity.QuizCategory;
import dev.chojo.ember.feature.quiz.entity.QuizQuestion;
import dev.chojo.ember.feature.quiz.entity.QuizQuestionType;
import dev.chojo.ember.feature.quiz.service.AiService.ChatSession;
import dev.chojo.ember.feature.quiz.service.AiService.GeneratedQuestion;
import dev.chojo.ember.feature.quiz.service.QuizGenerationService.BatchGenerateRequest;
import dev.chojo.ember.feature.quiz.service.QuizGenerationService.GenerateEntry;
import dev.chojo.ember.feature.quiz.service.QuizGenerationService.GenerateQuestionsRequest;
import dev.chojo.ember.feature.quiz.service.QuizGenerationService.GeneratedQuestionWithMeta;
import dev.chojo.ember.lifecycle.TaskScheduler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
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
 * Questions are written into a job only the asking station can collect, wrong answers are added
 * only to multiple-choice questions short of options, and another station's catalog is refused
 * before anything reaches the provider.
 */
class QuizGenerationServiceTest {
    private static final int STATION = 4;
    private static final int ACCOUNT = 9;
    private static final int CATALOG = 30;

    private static final String BOWLINE = "{\"answers\":[\"Palstek\"],\"lines\":2}";

    private final AiService ai = mock(AiService.class);
    private final QuizCatalogService catalogs = mock(QuizCatalogService.class);
    private final QuizQuestionService questions = mock(QuizQuestionService.class);
    private final TaskScheduler scheduler = mock(TaskScheduler.class);
    private final QuizGenerationService service = new QuizGenerationService(ai, catalogs, questions, scheduler);

    @BeforeEach
    void runBackgroundWorkAtOnce() {
        doAnswer(call -> {
                    call.<Runnable>getArgument(1).run();
                    return true;
                })
                .when(scheduler)
                .background(anyString(), any());
    }

    @Test
    void writtenQuestionsAreCollectedByTheAskingStationOnly() {
        catalog(STATION);
        var existing = question(QuizQuestionType.FREE_ANSWER, null);
        when(existing.title()).thenReturn("Old question");
        when(questions.findQuestions(CATALOG)).thenReturn(List.of(existing));
        when(catalogs.findCategories(STATION)).thenReturn(List.of(new QuizCategory(2, STATION, "Knots", "Ropes", 0)));
        var chat = mock(ChatSession.class);
        var titlesSeen = new ArrayList<String>();
        when(ai.createQuestionSession(
                        eq(STATION),
                        eq(ACCOUNT),
                        eq(AiVendor.OPENAI),
                        isNull(),
                        eq(QuizQuestionType.FREE_ANSWER),
                        any(),
                        isNull(),
                        eq("de"),
                        any(),
                        eq("Knots"),
                        eq("Ropes"),
                        any(),
                        any()))
                .thenAnswer(call -> {
                    titlesSeen.addAll(call.getArgument(11));
                    return chat;
                });
        when(ai.generateNextQuestion(eq(chat), eq(QuizQuestionType.FREE_ANSWER), any()))
                .thenReturn(List.of(new GeneratedQuestion("Bowline?", BOWLINE)))
                .thenThrow(new IllegalStateException("offline"));

        String jobId =
                service.startQuestions(STATION, ACCOUNT, order(new GenerateEntry(QuizQuestionType.FREE_ANSWER, 2, 2)));

        assertEquals(List.of("Old question"), titlesSeen);
        assertEquals(QuizRefusal.AI_GENERATION_NOT_HERE, refusalOf(() -> service.poll(STATION + 1, jobId)));
        var poll = service.poll(STATION, jobId);
        assertTrue(poll.done());
        assertEquals("Bowline?", poll.questions().getFirst().title());
        assertEquals(2, poll.questions().getFirst().categoryId());
        assertEquals(QuizRefusal.AI_GENERATION_NOT_HERE, refusalOf(() -> service.poll(STATION, jobId)));
    }

    @Test
    void entriesThatAskForNothingAreSkipped() {
        when(catalogs.findCategories(STATION)).thenReturn(List.of());
        var request = new GenerateQuestionsRequest(
                null,
                null,
                null,
                null,
                null,
                List.of(new GenerateEntry(null, 2, null), new GenerateEntry(QuizQuestionType.FREE_ANSWER, 0, null)));

        String jobId = service.startQuestions(STATION, ACCOUNT, request);

        assertTrue(service.poll(STATION, jobId).questions().isEmpty());
        verify(ai, never())
                .createQuestionSession(
                        anyInt(), anyInt(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(),
                        any());
    }

    @Test
    void aRequestWithoutEntriesOrForAnotherStationsCatalogIsRefused() {
        catalog(STATION + 1);

        assertEquals(
                QuizRefusal.AI_GENERATION_NEEDS_ENTRIES,
                refusalOf(() -> service.startQuestions(STATION, ACCOUNT, order())));
        assertEquals(
                QuizRefusal.AI_GENERATION_CATALOG_NOT_HERE,
                refusalOf(() -> service.startQuestions(
                        STATION, ACCOUNT, order(new GenerateEntry(QuizQuestionType.FREE_ANSWER, 1, null)))));
        verifyNoInteractions(scheduler);
    }

    /** Questions built around a picture are refused before any provider is asked. */
    @Test
    void questionsWithPicturesAreNotWritten() {
        for (var type :
                List.of(QuizQuestionType.IMAGE_TEXT, QuizQuestionType.IMAGE_LABEL, QuizQuestionType.IMAGE_MATCH)) {
            assertEquals(
                    QuizRefusal.AI_GENERATION_TYPE_NOT_WRITTEN,
                    refusalOf(() -> service.startQuestions(STATION, ACCOUNT, order(new GenerateEntry(type, 2, null)))),
                    type.name());
        }
        verifyNoInteractions(scheduler);
    }

    /** Parts that cannot be written for a type are refused before any provider is asked. */
    @Test
    void unfitPartsAreRefusedBeforeAnythingStarts() {
        var tooManyRight = new GenerationShape(
                new GenerationShape.ShapeRange(1, 6), null, null, null, null, null, null, null, null, null, null, null);

        assertEquals(
                QuizRefusal.AI_GENERATION_SHAPE_UNFIT,
                refusalOf(() -> service.startQuestions(
                        STATION,
                        ACCOUNT,
                        order(new GenerateEntry(QuizQuestionType.MULTIPLE_CHOICE, 2, null, tooManyRight)))));
        verifyNoInteractions(scheduler);
    }

    /** The questions of an entry are spread over the catalog's range, each asked for and kept with its level. */
    @Test
    void questionsAreSpreadOverTheCatalogsRange() {
        catalog(STATION);
        var context = new AiCatalogContext("Knoten", "", new DifficultyRange(3, 4), "de");
        when(catalogs.aiContextOf(any())).thenReturn(context);
        when(ai.levelRequest(anyInt(), eq(context), any())).thenAnswer(call -> "level " + call.getArgument(0));
        var chat = mock(ChatSession.class);
        when(ai.createQuestionSession(
                        anyInt(),
                        anyInt(),
                        any(),
                        any(),
                        any(),
                        any(),
                        any(),
                        any(),
                        any(),
                        any(),
                        any(),
                        any(),
                        eq("level 3")))
                .thenReturn(chat);
        when(ai.generateNextQuestion(chat, QuizQuestionType.FREE_ANSWER, "level 4"))
                .thenReturn(List.of(new GeneratedQuestion("Bowline?", BOWLINE)));
        when(ai.generateNextQuestion(chat, QuizQuestionType.FREE_ANSWER, null))
                .thenReturn(List.of(new GeneratedQuestion("Clove hitch?", BOWLINE)));

        String jobId = service.startQuestions(
                STATION, ACCOUNT, order(new GenerateEntry(QuizQuestionType.FREE_ANSWER, 2, null)));

        assertEquals(
                List.of(3, 4),
                service.poll(STATION, jobId).questions().stream()
                        .map(GeneratedQuestionWithMeta::difficulty)
                        .toList());
    }

    /**
     * A turn that writes nothing is asked again at the same level, so every question keeps the level it was asked
     * for; a turn whose question misses its parts still moves on to the next level.
     */
    @Test
    void aTurnWithoutAQuestionIsAskedAgainAtTheSameLevel() {
        catalog(STATION);
        var context = new AiCatalogContext("Knoten", "", new DifficultyRange(3, 5), "de");
        when(catalogs.aiContextOf(any())).thenReturn(context);
        when(ai.levelRequest(anyInt(), eq(context), any())).thenAnswer(call -> "level " + call.getArgument(0));
        var chat = mock(ChatSession.class);
        when(ai.createQuestionSession(
                        anyInt(),
                        anyInt(),
                        any(),
                        any(),
                        any(),
                        any(),
                        any(),
                        any(),
                        any(),
                        any(),
                        any(),
                        any(),
                        eq("level 3")))
                .thenReturn(chat);
        when(ai.generateNextQuestion(chat, QuizQuestionType.FREE_ANSWER, "level 4"))
                .thenReturn(List.of())
                .thenReturn(List.of(new GeneratedQuestion("Bowline?", BOWLINE)));
        when(ai.generateNextQuestion(chat, QuizQuestionType.FREE_ANSWER, "level 5"))
                .thenReturn(List.of(new GeneratedQuestion("Without samples?", "{\"answers\":[],\"lines\":2}")));

        String jobId = service.startQuestions(
                STATION, ACCOUNT, order(new GenerateEntry(QuizQuestionType.FREE_ANSWER, 3, null)));

        assertEquals(
                List.of(3),
                service.poll(STATION, jobId).questions().stream()
                        .map(GeneratedQuestionWithMeta::difficulty)
                        .toList());
        verify(ai, times(2)).generateNextQuestion(chat, QuizQuestionType.FREE_ANSWER, "level 4");
        verify(ai).generateNextQuestion(chat, QuizQuestionType.FREE_ANSWER, "level 5");
    }

    /** Levels spread evenly from the easiest to the hardest, and an entry's own range narrows the catalog's. */
    @Test
    void levelsSpreadEvenlyOverTheRange() {
        assertEquals(List.of(3, 3, 4, 4, 5, 5, 6, 6), QuizGenerationService.levelsFor(new DifficultyRange(3, 6), 8));
        assertEquals(List.of(3, 6), QuizGenerationService.levelsFor(new DifficultyRange(3, 6), 2));
        assertEquals(List.of(3, 5, 6), QuizGenerationService.levelsFor(new DifficultyRange(3, 6), 3));
        assertEquals(List.of(5), QuizGenerationService.levelsFor(new DifficultyRange(3, 6), 1));
        assertEquals(List.of(), QuizGenerationService.levelsFor(DifficultyRange.ANY, 3));
        var catalog = new AiCatalogContext("Knoten", "", new DifficultyRange(3, 6), "de");
        assertEquals(
                new DifficultyRange(3, 4),
                QuizGenerationService.rangeOf(
                        new GenerateEntry(QuizQuestionType.FREE_ANSWER, 2, null, null, new DifficultyRange(3, 4)),
                        catalog));
        assertEquals(
                new DifficultyRange(3, 6),
                QuizGenerationService.rangeOf(new GenerateEntry(QuizQuestionType.FREE_ANSWER, 2, null), catalog));
    }

    /** A written question that misses the chosen parts is dropped and the others are kept. */
    @Test
    void questionsMissingTheChosenPartsAreDropped() {
        catalog(STATION);
        var chat = mock(ChatSession.class);
        when(ai.createQuestionSession(
                        anyInt(), anyInt(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(),
                        any()))
                .thenReturn(chat);
        when(ai.generateNextQuestion(eq(chat), eq(QuizQuestionType.FREE_ANSWER), any()))
                .thenReturn(List.of(new GeneratedQuestion("Without samples?", "{\"answers\":[],\"lines\":2}")))
                .thenReturn(List.of(new GeneratedQuestion("Bowline?", BOWLINE)));

        String jobId = service.startQuestions(
                STATION, ACCOUNT, order(new GenerateEntry(QuizQuestionType.FREE_ANSWER, 2, null)));

        assertEquals(
                List.of("Bowline?"),
                service.poll(STATION, jobId).questions().stream()
                        .map(GeneratedQuestionWithMeta::title)
                        .toList());
    }

    @Test
    void wrongAnswersFillMultipleChoiceQuestionsUpToTheTarget() {
        catalog(STATION);
        var shortOfOptions = question(
                QuizQuestionType.MULTIPLE_CHOICE,
                new QuestionConfig.MultipleChoice(
                        List.of(new ChoiceOption("Red", true), new ChoiceOption("Blue", false)), 1));
        when(shortOfOptions.title()).thenReturn("Colour?");
        when(shortOfOptions.id()).thenReturn(41);
        var full = question(
                QuizQuestionType.MULTIPLE_CHOICE,
                new QuestionConfig.MultipleChoice(
                        List.of(
                                new ChoiceOption("A", true),
                                new ChoiceOption("B", false),
                                new ChoiceOption("C", false)),
                        1));
        when(full.id()).thenReturn(42);
        var noRightAnswer = question(
                QuizQuestionType.MULTIPLE_CHOICE,
                new QuestionConfig.MultipleChoice(List.of(new ChoiceOption("A", false)), 1));
        var free = question(QuizQuestionType.FREE_ANSWER, null);
        var failing = question(
                QuizQuestionType.MULTIPLE_CHOICE,
                new QuestionConfig.MultipleChoice(List.of(new ChoiceOption("Yes", true)), 1));
        when(failing.title()).thenReturn("Broken?");
        when(questions.findQuestions(CATALOG)).thenReturn(List.of(shortOfOptions, full, noRightAnswer, free, failing));
        var context = new AiCatalogContext("Farben", "", DifficultyRange.level(7), "de");
        when(catalogs.aiContextOf(any())).thenReturn(context);
        when(ai.generate(STATION, ACCOUNT, AiVendor.CLAUDE, null, "Colour?", "Red", 1, context))
                .thenReturn(List.of("Green"));
        when(ai.generate(STATION, ACCOUNT, AiVendor.CLAUDE, null, "Broken?", "Yes", 2, context))
                .thenThrow(new IllegalStateException("offline"));

        var result =
                service.fillDistractors(STATION, ACCOUNT, CATALOG, new BatchGenerateRequest(AiVendor.CLAUDE, null, 3));

        assertEquals(1, result.generatedCount());
        assertEquals(List.of("Broken?: offline"), result.errors());
        verify(questions)
                .updateQuestion(
                        anyInt(), any(), eq("Colour?"), any(), any(), eq(0.0), eq(false), contains("Green"), anyInt());
        verify(questions).markRewrittenByAi(41);
        verify(questions, never()).markRewrittenByAi(42);
    }

    /** Matching questions without distractors get two on their side; those with some are left as they are. */
    @Test
    void matchingQuestionsWithoutDistractorsGetTwo() {
        catalog(STATION);
        var pairs = List.of(new QuestionConfig.Connect.Pair("LF", "Löschfahrzeug"));
        var bare = new QuestionConfig.Connect(pairs, List.of(), QuestionConfig.Connect.Side.LEFT, 1);
        var without = question(QuizQuestionType.CONNECT, bare);
        when(without.title()).thenReturn("Ordne zu");
        when(without.id()).thenReturn(51);
        var with = question(
                QuizQuestionType.CONNECT,
                new QuestionConfig.Connect(pairs, List.of("ELW"), QuestionConfig.Connect.Side.RIGHT, 1));
        when(with.id()).thenReturn(52);
        when(questions.findQuestions(CATALOG)).thenReturn(List.of(without, with));
        when(ai.connectDistractors(STATION, ACCOUNT, AiVendor.CLAUDE, null, "Ordne zu", bare, 2, null))
                .thenReturn(List.of("HLF", "TLF"));

        var result =
                service.fillDistractors(STATION, ACCOUNT, CATALOG, new BatchGenerateRequest(AiVendor.CLAUDE, null, 3));

        assertEquals(1, result.generatedCount());
        verify(questions)
                .updateQuestion(
                        eq(51),
                        any(),
                        eq("Ordne zu"),
                        any(),
                        any(),
                        anyDouble(),
                        anyBoolean(),
                        contains("\"distractors\":[\"HLF\",\"TLF\"],\"distractorSide\":\"LEFT\""),
                        anyInt());
        verify(questions).markRewrittenByAi(51);
        verify(questions, never()).markRewrittenByAi(52);
    }

    /** Points per correct pair left unset stay unset, so the question keeps scoring as it did. */
    @Test
    void addedDistractorsKeepUnsetPointsPerPair() {
        catalog(STATION);
        var bare = new QuestionConfig.Connect(List.of(new QuestionConfig.Connect.Pair("LF", "Löschfahrzeug")), 0);
        var question = question(QuizQuestionType.CONNECT, bare);
        when(question.title()).thenReturn("Ordne zu");
        when(question.id()).thenReturn(53);
        when(questions.findQuestions(CATALOG)).thenReturn(List.of(question));
        when(ai.connectDistractors(STATION, ACCOUNT, AiVendor.CLAUDE, null, "Ordne zu", bare, 2, null))
                .thenReturn(List.of("HLF"));

        service.fillDistractors(STATION, ACCOUNT, CATALOG, new BatchGenerateRequest(AiVendor.CLAUDE, null, 3));

        verify(questions)
                .updateQuestion(
                        eq(53),
                        any(),
                        any(),
                        any(),
                        any(),
                        anyDouble(),
                        anyBoolean(),
                        contains("\"pointsPerCorrect\":0.0"),
                        anyInt());
    }

    @Test
    void anotherStationsCatalogGetsNoWrongAnswers() {
        catalog(STATION + 1);

        assertEquals(
                QuizRefusal.AI_GENERATION_CATALOG_NOT_HERE,
                refusalOf(() -> service.fillDistractors(
                        STATION, ACCOUNT, CATALOG, new BatchGenerateRequest(null, null, null))));
        verify(questions, never()).findQuestions(anyInt());
        verifyNoInteractions(ai);
    }

    @Test
    void aMissingCatalogIsRefused() {
        when(catalogs.findCatalog(CATALOG)).thenReturn(Optional.empty());

        assertEquals(
                QuizRefusal.AI_GENERATION_CATALOG_NOT_HERE,
                refusalOf(() -> service.fillDistractors(
                        STATION, ACCOUNT, CATALOG, new BatchGenerateRequest(null, null, null))));
        verify(questions, never()).findQuestions(anyInt());
    }

    private void catalog(int stationId) {
        var catalog = mock(QuizCatalog.class);
        when(catalog.stationId()).thenReturn(stationId);
        when(catalogs.findCatalog(CATALOG)).thenReturn(Optional.of(catalog));
    }

    private static QuizQuestion question(QuizQuestionType type, QuestionConfig config) {
        var question = mock(QuizQuestion.class);
        when(question.quizQuestionType()).thenReturn(type);
        when(question.config()).thenReturn(config);
        return question;
    }

    private static GenerateQuestionsRequest order(GenerateEntry... entries) {
        return new GenerateQuestionsRequest(null, null, null, "de", CATALOG, List.of(entries));
    }

    private static Refusal refusalOf(Executable call) {
        return assertThrows(RefusalResponse.class, call).refusal();
    }
}
