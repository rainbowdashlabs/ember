/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.entity;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class QuestionConfigTest {

    @Test
    void multipleChoiceAutoPoints() {
        var config = QuizQuestionType.MULTIPLE_CHOICE.parseConfig("""
                {"options":[{"text":"A","correct":true},{"text":"B","correct":false},{"text":"C","correct":true}],"pointsPerCorrect":0.5}
                """);
        assertInstanceOf(QuestionConfig.MultipleChoice.class, config);
        var mc = (QuestionConfig.MultipleChoice) config;
        assertEquals(2, mc.gradableItemCount());
        assertEquals(0.5, mc.pointsPerCorrect());
        assertEquals(1.0, mc.autoPoints());
    }

    @Test
    void multipleChoiceDefaultPointsPerCorrect() {
        var config = QuizQuestionType.MULTIPLE_CHOICE.parseConfig("""
                {"options":[{"text":"A","correct":true},{"text":"B","correct":false}]}
                """);
        assertInstanceOf(QuestionConfig.MultipleChoice.class, config);
        assertEquals(1.0, config.pointsPerCorrect());
        assertEquals(1.0, config.autoPoints());
    }

    @Test
    void partialAnswerTypesDefaultToHalfAPointPerCorrect() {
        var enumeration = QuizQuestionType.ENUMERATION.parseConfig("""
                {"answers":["red","green"],"requiredCount":2,"orderedRequired":false}
                """);
        var connect = QuizQuestionType.CONNECT.parseConfig("""
                {"pairs":[{"left":"A","right":"1"},{"left":"B","right":"2"}]}
                """);
        var ordering = QuizQuestionType.ORDERING.parseConfig("""
                {"items":["first","second"]}
                """);
        var freeAnswer = QuizQuestionType.FREE_ANSWER.parseConfig("""
                {"answers":["one","two"],"lines":1}
                """);

        assertEquals(0.5, enumeration.pointsPerCorrect());
        assertEquals(0.5, connect.pointsPerCorrect());
        assertEquals(0.5, ordering.pointsPerCorrect());
        assertEquals(1.0, freeAnswer.pointsPerCorrect());
    }

    @Test
    void connectAutoPoints() {
        var config = QuizQuestionType.CONNECT.parseConfig("""
                {"pairs":[{"left":"A","right":"1"},{"left":"B","right":"2"},{"left":"C","right":"3"}],"pointsPerCorrect":2}
                """);
        assertInstanceOf(QuestionConfig.Connect.class, config);
        assertEquals(3, config.gradableItemCount());
        assertEquals(2.0, config.pointsPerCorrect());
        assertEquals(6.0, config.autoPoints());
    }

    @Test
    void orderingAutoPoints() {
        var config = QuizQuestionType.ORDERING.parseConfig("""
                {"items":["first","second","third","fourth"],"pointsPerCorrect":0.5}
                """);
        assertInstanceOf(QuestionConfig.Ordering.class, config);
        assertEquals(4, config.gradableItemCount());
        assertEquals(2.0, config.autoPoints());
    }

    @Test
    void fillInTheBlankAutoPoints() {
        var config = QuizQuestionType.FILL_IN_THE_BLANK.parseConfig("""
                {"text":"The ___ is ___","answers":["sky","blue"],"pointsPerCorrect":1.5}
                """);
        assertInstanceOf(QuestionConfig.FillInTheBlank.class, config);
        assertEquals(2, config.gradableItemCount());
        assertEquals(3.0, config.autoPoints());
    }

    @Test
    void enumerationAutoPoints() {
        var config = QuizQuestionType.ENUMERATION.parseConfig("""
                {"answers":["red","green","blue"],"requiredCount":2,"orderedRequired":false,"pointsPerCorrect":1}
                """);
        assertInstanceOf(QuestionConfig.Enumeration.class, config);
        assertEquals(2, config.gradableItemCount());
        assertEquals(2.0, config.autoPoints());
    }

    @Test
    void trueFalseAutoPoints() {
        var config = QuizQuestionType.TRUE_FALSE.parseConfig("""
                {"correctAnswer":true}
                """);
        assertInstanceOf(QuestionConfig.TrueFalse.class, config);
        assertEquals(1, config.gradableItemCount());
        assertEquals(1.0, config.autoPoints());
    }

    @Test
    void freeAnswerAutoPoints() {
        var config = QuizQuestionType.FREE_ANSWER.parseConfig("""
                {"answers":["answer1","answer2"],"lines":3,"pointsPerCorrect":2}
                """);
        assertInstanceOf(QuestionConfig.FreeAnswer.class, config);
        assertEquals(2, config.gradableItemCount());
        assertEquals(4.0, config.autoPoints());
    }

    @Test
    void freeAnswerNoAnswersFallsBackToOne() {
        var config = QuizQuestionType.FREE_ANSWER.parseConfig("""
                {"answers":[],"lines":3}
                """);
        assertInstanceOf(QuestionConfig.FreeAnswer.class, config);
        assertEquals(1, config.gradableItemCount());
    }

    @Test
    void invalidConfigReturnsUnknown() {
        var config = QuizQuestionType.MULTIPLE_CHOICE.parseConfig("not json");
        assertInstanceOf(QuestionConfig.Unknown.class, config);
        assertEquals(1.0, config.autoPoints());
    }

    @Test
    void nullConfigReturnsUnknown() {
        var config = QuizQuestionType.MULTIPLE_CHOICE.parseConfig(null);
        assertInstanceOf(QuestionConfig.Unknown.class, config);
    }

    @Test
    void emptyConfigReturnsUnknown() {
        var config = QuizQuestionType.ORDERING.parseConfig("");
        assertInstanceOf(QuestionConfig.Unknown.class, config);
    }

    /** Distractors stand on one side; blank ones and ones repeating an entry of their side are dropped. */
    @Test
    void connectDistractorsExtendOneSide() {
        var config = QuizQuestionType.CONNECT.parseConfig("""
                {"pairs":[{"left":"LF","right":"Löschfahrzeug"},{"left":"DLK","right":"Drehleiter"}],
                 "distractors":["Rüstwagen"," ","drehleiter","Rüstwagen","ELW"],"distractorSide":"RIGHT"}
                """);
        var connect = assertInstanceOf(QuestionConfig.Connect.class, config);

        assertEquals(List.of("Rüstwagen", "ELW"), connect.distractors());
        assertEquals(List.of("LF", "DLK"), connect.leftEntries());
        assertEquals(List.of("Löschfahrzeug", "Drehleiter", "Rüstwagen", "ELW"), connect.rightEntries());
        assertEquals(2, connect.gradableItemCount());
    }

    /** Left distractors extend the left side, and a side chosen before any distractor is kept. */
    @Test
    void connectDistractorsOnTheLeftAndNone() {
        var left = (QuestionConfig.Connect) QuizQuestionType.CONNECT.parseConfig("""
                {"pairs":[{"left":"LF","right":"Löschfahrzeug"}],"distractors":["HLF"],"distractorSide":"LEFT"}
                """);
        var none = (QuestionConfig.Connect) QuizQuestionType.CONNECT.parseConfig("""
                {"pairs":[{"left":"LF","right":"Löschfahrzeug"}],"distractors":[" "],"distractorSide":"LEFT"}
                """);

        assertEquals(List.of("LF", "HLF"), left.leftEntries());
        assertEquals(List.of("Löschfahrzeug"), left.rightEntries());
        assertEquals(QuestionConfig.Connect.Side.LEFT, none.distractorSide());
        assertEquals(List.of(), none.distractors());
    }

    @Test
    void aFreeAnswerWithoutPointsPerItemIsGradedInHalvesAndKeepsItsStoredValue() {
        var free = new QuestionConfig.FreeAnswer(List.of("A"), 1, 0);

        assertEquals(0.5, free.gradingStep());
        assertEquals(1, free.pointsPerCorrect());
        assertTrue(free.withAnswers(List.of("A", "B")).toString().contains("pointsPerCorrect=0.0"));
        assertEquals(2, new QuestionConfig.FreeAnswer(List.of("A"), 1, 2).gradingStep());
    }

    @Test
    void anEnumerationEarnsPointsForTheItemsItExpectsAndTakesFurtherAnswersAsAlternatives() {
        var answers = List.of("Wasser", "Schaum", "Pulver", "Kohlendioxid", "Sand");

        assertEquals(1.5, new QuestionConfig.Enumeration(answers, 3, false, 0.5).autoPoints());
        assertEquals(2.5, new QuestionConfig.Enumeration(answers, 0, false, 0.5).autoPoints());
        assertEquals(2.5, new QuestionConfig.Enumeration(answers, 9, false, 0.5).autoPoints());
        assertEquals(2.5, new QuestionConfig.Enumeration(answers, 3, true, 0.5).autoPoints());
        assertEquals(3.5, new QuestionConfig.Enumeration(answers, 3, true, 0.5, 2).autoPoints());
    }
}
