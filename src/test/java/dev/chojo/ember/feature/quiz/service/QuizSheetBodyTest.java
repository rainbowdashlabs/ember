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

        var question = (QuizSheetBody.Matching) QuizSheetBody.of(config, false, files);
        var solution = (QuizSheetBody.Matching) QuizSheetBody.of(config, true, files);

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
}
