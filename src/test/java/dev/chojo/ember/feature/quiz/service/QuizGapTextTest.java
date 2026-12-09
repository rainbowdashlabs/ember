/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.service;

import dev.chojo.ember.api.refusal.QuizRefusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.feature.quiz.entity.QuestionConfig;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * A gap text keeps every answer in brackets where it belongs, reads the older underscore form, and
 * never shows an answer to a learner.
 */
class QuizGapTextTest {
    private static QuestionConfig.FillInTheBlank fill(String text, List<String> answers) {
        return new QuestionConfig.FillInTheBlank(text, answers, List.of("Rom"), 1);
    }

    @Test
    void theAnswersAreTakenFromTheBrackets() {
        var kept = QuizGapText.normalized(fill("Ein C-Schlauch ist [15 Meter] lang, ein B-Schlauch [20 m].", null), "");

        assertEquals(List.of("15 Meter", "20 m"), kept.answers());
        assertEquals(List.of("Rom"), kept.distractors());
    }

    /** However many underscores a run has, it is one gap, and it takes the answer at its position. */
    @Test
    void theOlderFormIsWrittenInBrackets() {
        var kept = QuizGapText.normalized(fill("Erst _ dann ___ und ____.", List.of("eins", "zwei", "drei")), "");

        assertEquals("Erst [eins] dann [zwei] und [drei].", kept.text());
    }

    /** A sheet row keeps the sentence in the title. */
    @Test
    void anEmptyTextFallsBackToTheTitle() {
        var kept = QuizGapText.normalized(fill("", List.of("15 Meter")), "Ein C-Schlauch ist ___ lang.");

        assertEquals("Ein C-Schlauch ist [15 Meter] lang.", kept.text());
    }

    /** In a text with brackets an underscore is plain text. */
    @Test
    void anUnderscoreBesideBracketsIsText() {
        assertEquals(1, QuizGapText.gapCount("Der C_Schlauch ist [15 Meter] lang."));
        assertEquals("Der C_Schlauch ist ___ lang.", QuizGapText.withoutAnswers("Der C_Schlauch ist [15 Meter] lang."));
    }

    @Test
    void aTextWithoutAGapOrWithAGapLeftOpenIsRefused() {
        assertRefused(fill("Kein Platz für eine Antwort.", null));
        assertRefused(fill("Leer [] hier.", null));
        assertRefused(fill("Eine Lücke __ zu viel.", List.of()));
    }

    @Test
    void theTitleFollowsTheStationsLanguage() {
        assertEquals("Ergänze den Lückentext.", QuizGapText.titleIn("de"));
        assertEquals("Fill in the gaps.", QuizGapText.titleIn("en"));
    }

    private static void assertRefused(QuestionConfig.FillInTheBlank config) {
        assertEquals(
                QuizRefusal.QUIZ_GAP_TEXT_DOES_NOT_FIT,
                assertThrows(RefusalResponse.class, () -> QuizGapText.normalized(config, ""))
                        .refusal());
    }

    /** A gap question is named by its sentence, since every one carries the same title. */
    @Test
    void aGapQuestionIsNamedByItsSentence() {
        assertEquals(
                "Der Helm schützt den Kopf.",
                QuizGapText.nameOf("Ergänze den Lückentext.", "{\"text\":\"Der [Helm] schützt den [Kopf].\"}"));
        assertEquals("Eigener Titel", QuizGapText.nameOf("Eigener Titel", "{\"text\":\"[x]\"}"));
    }

    /** An empty text under the fixed title is built from the answers alone, never from the title. */
    @Test
    void theFixedTitleIsNeverTheText() {
        var kept = QuizGapText.normalized(fill("", List.of("x")), "Ergänze den Lückentext.");

        assertEquals("[x]", kept.text());
    }

    @Test
    void aGapWithVariantsShowsTheFirstAndAcceptsEach() {
        String text = "Die Feuerwehr löscht [Brände | Feuer] und rettet [Menschen].";

        assertEquals(List.of("Brände", "Menschen"), QuizGapText.answersOf(text));
        assertEquals(List.of(List.of("Brände", "Feuer"), List.of("Menschen")), QuizGapText.variantsOf(text));
        assertEquals("Die Feuerwehr löscht Brände und rettet Menschen.", QuizGapText.plain(text));
        assertEquals(
                text,
                QuizGapText.normalized(new QuestionConfig.FillInTheBlank(text, null, List.of(), 0), "Ergänze")
                        .text());
    }

    @Test
    void aGapOfOnlyBarsIsRefused() {
        var refused = assertThrows(
                RefusalResponse.class,
                () -> QuizGapText.normalized(
                        new QuestionConfig.FillInTheBlank("Die [ | ] löscht.", null, List.of(), 0), "Ergänze"));
        assertEquals(QuizRefusal.QUIZ_GAP_TEXT_DOES_NOT_FIT, refused.refusal());
    }
}
