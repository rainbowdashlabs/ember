/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.service;

import dev.chojo.ember.feature.quiz.entity.QuestionConfig;
import dev.chojo.ember.feature.quiz.entity.QuestionConfig.ImageLabel.LabelTerm;
import dev.chojo.ember.feature.quiz.entity.QuestionConfig.ImageMatch.MatchItem;
import dev.chojo.ember.feature.quiz.entity.QuizQuestion;
import dev.chojo.ember.feature.quiz.entity.QuizQuestionSource;
import dev.chojo.ember.feature.quiz.entity.QuizQuestionType;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A question is written out for an AI with its type, its text and its answers, the right ones marked. */
class QuizQuestionTextTest {
    private static QuizQuestion question(
            QuizQuestionType type, String title, String description, QuestionConfig config) {
        return new QuizQuestion(
                1,
                2,
                null,
                type,
                title,
                description,
                null,
                1,
                true,
                config,
                0,
                Instant.EPOCH,
                Instant.EPOCH,
                QuizQuestionSource.HUMAN,
                null);
    }

    @Test
    void aFreeTextQuestionNamesItsSampleAnswer() {
        var text = QuizQuestionText.describe(question(
                QuizQuestionType.FREE_ANSWER,
                "Wofür steht PSA?",
                "Abkürzung",
                new QuestionConfig.FreeAnswer(List.of("Persönliche Schutzausrüstung"), 1, 1)));

        assertEquals("""
                Bestehende Frage
                Fragetyp: FREE_ANSWER
                Frage: Wofür steht PSA?
                Beschreibung: Abkürzung
                Musterantwort: Persönliche Schutzausrüstung""", text);
    }

    @Test
    void choicesAreMarkedRightOrWrong() {
        var text = QuizQuestionText.describe(question(
                QuizQuestionType.MULTIPLE_CHOICE,
                "Was kann man mit Sand löschen?",
                "",
                new QuestionConfig.MultipleChoice(
                        List.of(
                                new QuestionConfig.MultipleChoice.ChoiceOption("Metallbrände", true),
                                new QuestionConfig.MultipleChoice.ChoiceOption("Brennende Gase", false)),
                        1)));

        assertTrue(text.contains("- richtig: Metallbrände"));
        assertTrue(text.contains("- falsch: Brennende Gase"));
        assertTrue(!text.contains("Beschreibung"));
    }

    @Test
    void pairsOrderAndGapsAreWrittenOut() {
        var connect = QuizQuestionText.describe(question(
                QuizQuestionType.CONNECT,
                "Ordne zu",
                "",
                new QuestionConfig.Connect(
                        List.of(new QuestionConfig.Connect.Pair("TMO", "über das Netz")),
                        List.of("über Funkmeldeempfänger"),
                        QuestionConfig.Connect.Side.RIGHT,
                        1)));
        var ordering = QuizQuestionText.describe(question(
                QuizQuestionType.ORDERING,
                "Reihenfolge",
                "",
                new QuestionConfig.Ordering(List.of("Links", "Rechts", "Mitte"), 1)));
        var gap = QuizQuestionText.describe(question(
                QuizQuestionType.FILL_IN_THE_BLANK,
                "Ergänze den Lückentext.",
                "",
                new QuestionConfig.FillInTheBlank(
                        "Die [Würde] des Menschen ist unantastbar.", List.of("Würde"), List.of("Freiheit"), 1)));

        assertTrue(connect.contains("- TMO gehört zu über das Netz"));
        assertTrue(connect.contains("- passt zu nichts (rechts): über Funkmeldeempfänger"));
        assertTrue(ordering.contains("Richtige Reihenfolge:\n1. Links\n2. Rechts\n3. Mitte"));
        assertTrue(gap.contains("Die [Würde] des Menschen ist unantastbar."));
        assertTrue(gap.contains("Falsches Wort: Freiheit"));
    }

    @Test
    void aPictureQuestionIsDescribedByItsTerms() {
        var text = QuizQuestionText.describe(question(
                QuizQuestionType.IMAGE_MATCH,
                "Ordne die Bilder zu",
                "",
                new QuestionConfig.ImageMatch(
                        List.of(new MatchItem("i1", null, "t1")),
                        List.of(new LabelTerm("t1", "Verteiler"), new LabelTerm("t2", "Saugkorb")),
                        1)));

        assertTrue(text.contains("- Begriff am Bild: Verteiler"));
        assertTrue(text.contains("- falscher Begriff: Saugkorb"));
    }
}
