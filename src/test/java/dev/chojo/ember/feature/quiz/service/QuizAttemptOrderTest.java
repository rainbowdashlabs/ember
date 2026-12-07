/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.service;

import dev.chojo.ember.feature.quiz.entity.QuestionConfig;
import dev.chojo.ember.feature.quiz.entity.QuizQuestion;
import dev.chojo.ember.feature.quiz.entity.QuizQuestionSource;
import dev.chojo.ember.feature.quiz.entity.QuizQuestionType;
import dev.chojo.ember.feature.quiz.entity.QuizTestAttemptQuestion;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

/**
 * An attempt shows every question's answers in the order a sheet printed with its seed shows them.
 */
class QuizAttemptOrderTest {
    private static final QuestionConfig.MultipleChoice CHOICE = new QuestionConfig.MultipleChoice(
            List.of(
                    new QuestionConfig.MultipleChoice.ChoiceOption("A", true),
                    new QuestionConfig.MultipleChoice.ChoiceOption("B", false),
                    new QuestionConfig.MultipleChoice.ChoiceOption("C", false),
                    new QuestionConfig.MultipleChoice.ChoiceOption("D", false),
                    new QuestionConfig.MultipleChoice.ChoiceOption("E", false)),
            1);

    private static QuizQuestion question(int id, QuizQuestionType type, QuestionConfig config) {
        return new QuizQuestion(
                id,
                0,
                null,
                type,
                "Frage",
                "",
                null,
                1,
                false,
                config,
                0,
                Instant.EPOCH,
                Instant.EPOCH,
                QuizQuestionSource.HUMAN);
    }

    /** The order on screen is the order a sheet printed with the same seed shows under the same number. */
    @Test
    void theScreenShowsWhatTheSheetPrints() {
        var choice = question(7, QuizQuestionType.MULTIPLE_CHOICE, CHOICE);
        var printed = (QuizSheetBody.SheetChoice)
                QuizSheetBody.of(CHOICE, false, QuizSheetBody.PictureFiles.NONE, QuizPdfService.shuffleOf(42, 1));

        var orders = QuizAttemptOrder.of(42, List.of(new QuizTestAttemptQuestion(1, 1, 7, null, 0)), Map.of(7, choice));

        assertEquals(
                printed.options().stream()
                        .map(QuizSheetBody.SheetChoice.SheetOption::index)
                        .toList(),
                orders.getFirst().indices());
        assertEquals(List.of(3, 1, 0, 2, 4), orders.getFirst().indices());
    }

    /** The same attempt gives the same order every time; another seed gives another one. */
    @Test
    void anAttemptKeepsItsOrder() {
        var choice = question(7, QuizQuestionType.MULTIPLE_CHOICE, CHOICE);
        var attemptQuestion = List.of(new QuizTestAttemptQuestion(1, 1, 7, null, 0));

        var first = QuizAttemptOrder.of(42, attemptQuestion, Map.of(7, choice));
        var again = QuizAttemptOrder.of(42, attemptQuestion, Map.of(7, choice));
        var other = QuizAttemptOrder.of(43, attemptQuestion, Map.of(7, choice));

        assertEquals(first, again);
        assertNotEquals(first.getFirst().indices(), other.getFirst().indices());
    }

    /** Right-hand items, terms and pictures follow the orders a sheet with seed 42 printed. */
    @Test
    void connectingLabellingAndMatchingAreOrdered() {
        var connect = new QuestionConfig.Connect(
                List.of(
                        new QuestionConfig.Connect.Pair("1", "a"),
                        new QuestionConfig.Connect.Pair("2", "b"),
                        new QuestionConfig.Connect.Pair("3", "c"),
                        new QuestionConfig.Connect.Pair("4", "d")),
                1);
        var terms = List.of(
                new QuestionConfig.ImageLabel.LabelTerm("t1", "Strahlrohr"),
                new QuestionConfig.ImageLabel.LabelTerm("t2", "Kupplung"),
                new QuestionConfig.ImageLabel.LabelTerm("t3", "Ablenker"));
        var match = new QuestionConfig.ImageMatch(
                List.of(
                        new QuestionConfig.ImageMatch.MatchItem("i1", "k1", "t1"),
                        new QuestionConfig.ImageMatch.MatchItem("i2", "k2", "t2"),
                        new QuestionConfig.ImageMatch.MatchItem("i3", "k3", "t3")),
                terms,
                1);

        var connectOrder = QuizAttemptOrder.orderOf(42, 5, question(1, QuizQuestionType.CONNECT, connect));
        var matchOrder = QuizAttemptOrder.orderOf(42, 7, question(2, QuizQuestionType.IMAGE_MATCH, match));

        assertEquals(List.of(2, 0, 3, 1), connectOrder.indices());
        assertEquals(List.of("i2", "i3", "i1"), matchOrder.items());
        assertEquals(List.of("t3", "t2", "t1"), matchOrder.terms());
    }

    /** The word list of a gap question is shown as the sheet printed it; a question asking for no list has none. */
    @Test
    void theWordListFollowsTheSheet() {
        var withBank = new QuestionConfig.FillInTheBlank("_ _ _", List.of("x", "y", "z"), List.of("w"), true, 1);
        var withoutBank = new QuestionConfig.FillInTheBlank("_", List.of("x"), List.of(), false, 1);
        var listWithoutDistractors = new QuestionConfig.FillInTheBlank("_ _", List.of("x", "y"), List.of(), true, 1);

        var order = QuizAttemptOrder.orderOf(42, 6, question(3, QuizQuestionType.FILL_IN_THE_BLANK, withBank));
        var none = QuizAttemptOrder.orderOf(42, 6, question(4, QuizQuestionType.FILL_IN_THE_BLANK, withoutBank));

        assertEquals(List.of("w", "z", "x", "y"), order.words());
        assertEquals(List.of(), none.words());
        var listed = QuizAttemptOrder.orderOf(
                42, 6, question(5, QuizQuestionType.FILL_IN_THE_BLANK, listWithoutDistractors));
        assertEquals(2, listed.words().size(), "a list asked for is printed and ordered without distractors too");
    }

    /** An attempt shows the left entries in a mixed order when the distractors stand on the left. */
    @Test
    void leftDistractorsGiveALeftOrder() {
        var connect = new QuestionConfig.Connect(
                List.of(new QuestionConfig.Connect.Pair("1", "a"), new QuestionConfig.Connect.Pair("2", "b")),
                List.of("3"),
                QuestionConfig.Connect.Side.LEFT,
                1);
        var plain = new QuestionConfig.Connect(
                List.of(new QuestionConfig.Connect.Pair("1", "a"), new QuestionConfig.Connect.Pair("2", "b")), 1);

        var order = QuizAttemptOrder.orderOf(42, 1, question(1, QuizQuestionType.CONNECT, connect));
        var plainOrder = QuizAttemptOrder.orderOf(42, 1, question(2, QuizQuestionType.CONNECT, plain));

        assertEquals(3, order.left().size());
        assertEquals(Set.of(0, 1, 2), Set.copyOf(order.left()));
        assertEquals(2, order.indices().size());
        assertEquals(List.of(0, 1), plainOrder.left());
    }
}
