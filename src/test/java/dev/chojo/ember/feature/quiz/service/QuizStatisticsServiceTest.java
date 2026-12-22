/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.service;

import dev.chojo.ember.feature.quiz.entity.QuestionConfig;
import dev.chojo.ember.feature.quiz.entity.QuizCategory;
import dev.chojo.ember.feature.quiz.entity.QuizQuestion;
import dev.chojo.ember.feature.quiz.entity.QuizQuestionSource;
import dev.chojo.ember.feature.quiz.entity.QuizQuestionType;
import dev.chojo.ember.feature.quiz.repository.QuizStatisticsRepository.AttemptTally;
import dev.chojo.ember.feature.quiz.repository.QuizStatisticsRepository.HandedInAnswer;
import dev.chojo.ember.feature.quiz.repository.QuizStatisticsRepository.TestAnswer;
import dev.chojo.ember.feature.quiz.repository.QuizStatisticsRepository.TrainingCounts;
import dev.chojo.ember.feature.quiz.service.QuizStatisticsService.ChoiceCount;
import dev.chojo.ember.feature.quiz.service.QuizStatisticsService.OutcomeTally;
import dev.chojo.ember.feature.quiz.service.QuizStatisticsService.TrainingTally;
import dev.chojo.ember.feature.quiz.service.QuizStatisticsService.WrongEntry;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/** Each question sums up its graded share, what was chosen, what was written wrong and how training went. */
class QuizStatisticsServiceTest {

    private static QuizQuestion question(QuizQuestionType type, double points, QuestionConfig config) {
        return new QuizQuestion(
                1,
                2,
                null,
                type,
                "Frage",
                "",
                null,
                points,
                true,
                config,
                0,
                Instant.EPOCH,
                Instant.EPOCH,
                QuizQuestionSource.HUMAN,
                null);
    }

    @Test
    void choicesAreCountedAndTheShareTakesOnlyGradedAnswers() {
        var choice = question(
                QuizQuestionType.MULTIPLE_CHOICE,
                2,
                new QuestionConfig.MultipleChoice(
                        List.of(
                                new QuestionConfig.MultipleChoice.ChoiceOption("Wasser", true),
                                new QuestionConfig.MultipleChoice.ChoiceOption("Öl", false)),
                        1));

        var statistics = QuizStatisticsService.statisticsOf(
                choice,
                Instant.EPOCH,
                List.of(
                        new HandedInAnswer(1, "{\"selected\":[0]}", 2.0, true),
                        new HandedInAnswer(1, "{\"selected\":[0,1]}", 0.0, true),
                        new HandedInAnswer(1, "{\"selected\":[1]}", null, false),
                        new HandedInAnswer(1, "not json", null, false)),
                new TrainingCounts(1, 3, 1, 2));

        assertEquals(4, statistics.answers());
        assertEquals(2, statistics.gradedAnswers());
        assertEquals(0.5, statistics.shareRight());
        assertEquals(List.of(new ChoiceCount("0", 2), new ChoiceCount("1", 2)), statistics.choices());
        assertEquals(new TrainingTally(3, 1, 2), statistics.training());
    }

    @Test
    void wrongGapEntriesAndWrongPairsAreNamedMostFrequentFirst() {
        var gap = question(
                QuizQuestionType.FILL_IN_THE_BLANK,
                1,
                new QuestionConfig.FillInTheBlank("Ein C-Schlauch ist [15 Meter] lang.", List.of("15 Meter"), null, 1));
        var gaps = QuizStatisticsService.statisticsOf(
                gap,
                Instant.EPOCH,
                List.of(
                        new HandedInAnswer(1, "{\"gaps\":{\"0\":\"20 Meter\"}}", 0.0, true),
                        new HandedInAnswer(1, "{\"gaps\":{\"0\":\"20 Meter\"}}", 0.0, true),
                        new HandedInAnswer(1, "{\"gaps\":{\"0\":\"15 meter\"}}", 1.0, true),
                        new HandedInAnswer(1, "{\"gaps\":{\"0\":\"10 Meter\"}}", 0.0, true)),
                null);

        assertEquals(
                List.of(new WrongEntry("1", "20 Meter", 2), new WrongEntry("1", "10 Meter", 1)), gaps.wrongEntries());
        assertEquals(new TrainingTally(0, 0, 0), gaps.training());

        var pairs = question(
                QuizQuestionType.CONNECT,
                0,
                new QuestionConfig.Connect(
                        List.of(new QuestionConfig.Connect.Pair("LF", "Löschfahrzeug")), List.of(), null, 1));
        var connect = QuizStatisticsService.statisticsOf(
                pairs,
                Instant.EPOCH,
                List.of(new HandedInAnswer(1, "{\"pairs\":{\"0\":\"Drehleiter\"}}", 0.0, true)),
                null);

        assertEquals(List.of(new WrongEntry("LF", "Drehleiter", 1)), connect.wrongEntries());
        assertNull(connect.shareRight());
    }

    @Test
    void aVariantOfAGapIsNoWrongEntry() {
        var gap = question(
                QuizQuestionType.FILL_IN_THE_BLANK,
                1,
                new QuestionConfig.FillInTheBlank("Die Feuerwehr löscht [Brände|Feuer].", List.of("Brände"), null, 1));

        var statistics = QuizStatisticsService.statisticsOf(
                gap,
                Instant.EPOCH,
                List.of(
                        new HandedInAnswer(1, "{\"gaps\":{\"0\":\"Feuer\"}}", 1.0, true),
                        new HandedInAnswer(1, "{\"gaps\":{\"0\":\"Brand\"}}", 0.0, true)),
                null);

        assertEquals(List.of(new WrongEntry("1", "Brand", 1)), statistics.wrongEntries());
    }

    private static QuizQuestion inCategory(int id, Integer categoryId, double points) {
        return new QuizQuestion(
                id,
                2,
                categoryId,
                QuizQuestionType.FREE_ANSWER,
                "Frage " + id,
                "",
                null,
                points,
                false,
                new QuestionConfig.FreeAnswer(null, 3, 0),
                0,
                Instant.EPOCH,
                Instant.EPOCH,
                QuizQuestionSource.HUMAN,
                null);
    }

    private static TestAnswer graded(int questionId, double points) {
        return new TestAnswer(new HandedInAnswer(questionId, null, points, true), true);
    }

    @Test
    void aTestIsSummedUpPerQuestionAndPerCategoryWorstFirst() {
        var questions =
                List.of(inCategory(1, 10, 2), inCategory(2, 10, 1), inCategory(3, null, 4), inCategory(4, 11, 1));
        var answers = List.of(
                graded(1, 2),
                graded(1, 1),
                graded(2, 0),
                graded(2, 0),
                graded(3, 4),
                new TestAnswer(new HandedInAnswer(3, null, null, false), true),
                new TestAnswer(new HandedInAnswer(1, null, 0.0, true), false),
                new TestAnswer(new HandedInAnswer(4, null, 1.0, true), false));

        var statistics = QuizStatisticsService.testStatisticsOf(
                new AttemptTally(2, 1, 0.6),
                answers,
                questions,
                List.of(new QuizCategory(10, 3, "Brandlehre", "", 0), new QuizCategory(11, 3, "Technik", "", 1)));

        assertEquals(2, statistics.handedIn());
        assertEquals(1, statistics.graded());
        assertEquals(0.6, statistics.averageShare());
        assertEquals(2, statistics.leftOut());
        assertEquals(2, statistics.questions().get(1).statistics().answers());
        assertEquals(0.75, statistics.questions().get(1).statistics().shareRight());
        assertEquals(
                List.of(2, 1, 3),
                statistics.questions().stream()
                        .map(entry -> entry.question().id())
                        .toList());
        assertEquals(new OutcomeTally(1, 1, 0), statistics.questions().get(1).outcomes());
        assertEquals(
                new OutcomeTally(0, 0, 2), statistics.questions().getFirst().outcomes());
        assertEquals(2, statistics.questions().get(2).statistics().answers());

        var brandlehre = statistics.categories().getFirst();
        assertEquals("Brandlehre", brandlehre.name());
        assertEquals(2, brandlehre.questions());
        assertEquals(4, brandlehre.gradedAnswers());
        assertEquals(0.5, brandlehre.shareRight());
        assertEquals(new OutcomeTally(1, 1, 2), brandlehre.outcomes());
        var uncategorised = statistics.categories().get(1);
        assertNull(uncategorised.categoryId());
        assertNull(uncategorised.name());
        assertEquals(1.0, uncategorised.shareRight());
        assertEquals(2, statistics.categories().size());
    }

    @Test
    void aTestWithoutGradedAnswersHasNoShares() {
        var statistics = QuizStatisticsService.testStatisticsOf(
                new AttemptTally(1, 0, null),
                List.of(new TestAnswer(new HandedInAnswer(1, null, null, false), true)),
                List.of(inCategory(1, null, 1)),
                List.of());

        assertNull(statistics.questions().getFirst().statistics().shareRight());
        assertNull(statistics.categories().getFirst().shareRight());
        assertEquals(
                new OutcomeTally(0, 0, 0), statistics.categories().getFirst().outcomes());
    }
}
