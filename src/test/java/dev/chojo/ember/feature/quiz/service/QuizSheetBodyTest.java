/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.service;

import dev.chojo.ember.feature.quiz.entity.QuestionConfig;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Arrays;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class QuizSheetBodyTest {

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void unreadableConfigPrintsNothingBelowTheTitle(boolean withAnswers) {
        assertInstanceOf(QuizSheetBody.None.class, QuizSheetBody.of(new QuestionConfig.Unknown(), withAnswers));
    }

    private static final List<QuestionConfig.ImageLabel.LabelTerm> TERMS = List.of(
            new QuestionConfig.ImageLabel.LabelTerm("t1", "Strahlrohr"),
            new QuestionConfig.ImageLabel.LabelTerm("t2", "Kupplung"),
            new QuestionConfig.ImageLabel.LabelTerm("t3", "Ablenker"));

    private static QuestionConfig.ImageLabel label(QuestionConfig.ImageLabel.LabelMode mode) {
        var zone = new QuestionConfig.ImageLabel.LabelZone(0.3, 0.4, 0.1, 0.1);
        return new QuestionConfig.ImageLabel(
                mode,
                List.of(
                        new QuestionConfig.ImageLabel.LabelPlace("p1", 0.3, 0.4, zone, "t1"),
                        new QuestionConfig.ImageLabel.LabelPlace("p2", 0.7, 0.6, zone, "t2")),
                TERMS,
                1);
    }

    /** The question sheet shows numbered markers but never which term belongs to which. */
    @Test
    void aLabellingQuestionSheetKeepsTheAnswerToItself() {
        var body =
                (QuizSheetBody.Labelling) QuizSheetBody.of(label(QuestionConfig.ImageLabel.LabelMode.MARKERS), false);

        assertEquals(
                List.of(1, 2),
                body.marks().stream().map(QuizSheetBody.Labelling.Mark::number).toList());
        assertEquals(3, body.terms().size());
        assertTrue(body.terms().stream().allMatch(term -> term.marker() == null));
        assertTrue(body.areas().isEmpty());
    }

    /** The solution sheet names every term's marker; a distractor has none. */
    @Test
    void aLabellingSolutionNamesTheMarkerOfEveryTerm() {
        var body = (QuizSheetBody.Labelling) QuizSheetBody.of(label(QuestionConfig.ImageLabel.LabelMode.MARKERS), true);

        assertEquals(
                Arrays.asList(1, 2, null),
                body.terms().stream().map(QuizSheetBody.Labelling.Term::marker).toList());
    }

    /** With zones nothing marks the picture on the question sheet; the solution draws each zone with its term. */
    @Test
    void zonesShowOnlyOnTheSolutionSheetWithTheirTerm() {
        var question =
                (QuizSheetBody.Labelling) QuizSheetBody.of(label(QuestionConfig.ImageLabel.LabelMode.ZONES), false);
        var solution =
                (QuizSheetBody.Labelling) QuizSheetBody.of(label(QuestionConfig.ImageLabel.LabelMode.ZONES), true);

        assertTrue(question.marks().isEmpty());
        assertTrue(question.areas().isEmpty());
        assertEquals(2, solution.areas().size());
        for (var area : solution.areas()) {
            assertEquals(solution.terms().get(area.number() - 1).text(), area.text());
        }
    }

    /** Pictures are lettered; the question sheet keeps their terms to itself and a picture without a file prints none. */
    @Test
    void matchingLettersThePicturesAndKeepsTheirTermsForTheSolution() {
        var config = new QuestionConfig.ImageMatch(
                List.of(
                        new QuestionConfig.ImageMatch.MatchItem("i1", "00000000-0000-0000-0000-000000000001", "t1"),
                        new QuestionConfig.ImageMatch.MatchItem("i2", null, "t2")),
                TERMS,
                1);
        QuizSheetBody.PictureFiles files = key -> "pic-" + key;

        var question = (QuizSheetBody.Matching) QuizSheetBody.of(config, false, files, new Random());
        var solution = (QuizSheetBody.Matching) QuizSheetBody.of(config, true, files, new Random());

        assertEquals(
                List.of("A", "B"),
                question.pictures().stream()
                        .map(QuizSheetBody.Matching.Picture::letter)
                        .toList());
        assertTrue(question.pictures().stream().allMatch(picture -> picture.term() == null));
        assertEquals("Strahlrohr", solution.pictures().get(0).term());
        assertEquals(
                "pic-00000000-0000-0000-0000-000000000001",
                solution.pictures().get(0).file());
        assertNull(solution.pictures().get(1).file());
        assertEquals(3, question.terms().size());
    }

    /** Letters run on past Z the way the screen shows them. */
    @Test
    void lettersRunOnPastZ() {
        assertEquals("A", QuizSheetBody.Matching.letter(0));
        assertEquals("Z", QuizSheetBody.Matching.letter(25));
        assertEquals("AA", QuizSheetBody.Matching.letter(26));
        assertEquals("AB", QuizSheetBody.Matching.letter(27));
    }

    /**
     * A printed sheet keeps only its seed, and entering its answers draws the same order again. The orders
     * below are what seed 42 printed; a change in how random numbers are drawn would scramble every sheet
     * already handed out, so it has to fail here first.
     */
    @Test
    void aSeedPrintsTheSameOrderAsBefore() {
        var choice = (QuizSheetBody.Choice) QuizSheetBody.of(
                new QuestionConfig.MultipleChoice(
                        List.of(
                                new QuestionConfig.MultipleChoice.ChoiceOption("A", true),
                                new QuestionConfig.MultipleChoice.ChoiceOption("B", false),
                                new QuestionConfig.MultipleChoice.ChoiceOption("C", false),
                                new QuestionConfig.MultipleChoice.ChoiceOption("D", false),
                                new QuestionConfig.MultipleChoice.ChoiceOption("E", false)),
                        1),
                false,
                QuizSheetBody.PictureFiles.NONE,
                QuizPdfService.shuffleOf(42, 1));
        var ordering = (QuizSheetBody.Ordering) QuizSheetBody.of(
                new QuestionConfig.Ordering(List.of("1", "2", "3", "4", "5"), 1),
                false,
                QuizSheetBody.PictureFiles.NONE,
                QuizPdfService.shuffleOf(42, 4));
        var labelling = (QuizSheetBody.Labelling) QuizSheetBody.of(
                label(QuestionConfig.ImageLabel.LabelMode.MARKERS),
                false,
                QuizSheetBody.PictureFiles.NONE,
                QuizPdfService.shuffleOf(42, 3));

        var connect = (QuizSheetBody.Connect) QuizSheetBody.of(
                new QuestionConfig.Connect(
                        List.of(
                                new QuestionConfig.Connect.Pair("1", "a"),
                                new QuestionConfig.Connect.Pair("2", "b"),
                                new QuestionConfig.Connect.Pair("3", "c"),
                                new QuestionConfig.Connect.Pair("4", "d")),
                        1),
                false,
                QuizSheetBody.PictureFiles.NONE,
                QuizPdfService.shuffleOf(42, 5));
        var gaps = (QuizSheetBody.Gaps) QuizSheetBody.of(
                new QuestionConfig.FillInTheBlank("_ _ _", List.of("x", "y", "z"), List.of("w"), true, 1),
                false,
                QuizSheetBody.PictureFiles.NONE,
                QuizPdfService.shuffleOf(42, 6));
        var matching = (QuizSheetBody.Matching) QuizSheetBody.of(
                new QuestionConfig.ImageMatch(
                        List.of(
                                new QuestionConfig.ImageMatch.MatchItem("i1", "k1", "t1"),
                                new QuestionConfig.ImageMatch.MatchItem("i2", "k2", "t2"),
                                new QuestionConfig.ImageMatch.MatchItem("i3", "k3", "t3")),
                        TERMS,
                        1),
                false,
                key -> key,
                QuizPdfService.shuffleOf(42, 7));

        assertEquals(
                List.of("c", "a", "d", "b"),
                connect.pairs().stream().map(QuizSheetBody.Connect.Pair::right).toList());
        assertEquals(List.of("w", "z", "x", "y"), gaps.words());
        assertEquals(
                List.of("k2", "k3", "k1"),
                matching.pictures().stream()
                        .map(QuizSheetBody.Matching.Picture::file)
                        .toList());
        assertEquals(
                List.of("Ablenker", "Kupplung", "Strahlrohr"),
                matching.terms().stream().map(QuizSheetBody.Matching.Term::text).toList());
        assertEquals(
                List.of("D", "B", "A", "C", "E"),
                choice.options().stream().map(QuizSheetBody.Choice.Option::text).toList());
        assertEquals(List.of("3", "5", "1", "2", "4"), ordering.items());
        assertEquals(
                List.of("Ablenker", "Strahlrohr", "Kupplung"),
                labelling.terms().stream()
                        .map(QuizSheetBody.Labelling.Term::text)
                        .toList());
    }
}
