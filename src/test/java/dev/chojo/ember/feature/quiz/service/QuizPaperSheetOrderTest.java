/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.service;

import dev.chojo.ember.feature.quiz.entity.PaperSheetSnapshot.PrintedQuestion;
import dev.chojo.ember.feature.quiz.entity.QuizQuestionType;
import dev.chojo.ember.util.Json;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

/** A shuffling test prints every sheet in an order of its own within the sections, numbered as printed. */
class QuizPaperSheetOrderTest {
    private static final List<PrintedQuestion> PRINTABLE = IntStream.range(0, 20)
            .mapToObj(i -> new PrintedQuestion(
                    100 + i,
                    i + 1,
                    i < 10 ? "Teil 1" : "Teil 2",
                    QuizQuestionType.TRUE_FALSE,
                    "Frage " + i,
                    "",
                    1,
                    null,
                    Json.MAPPER.createObjectNode()))
            .toList();

    @Test
    void aSheetKeepsItsSectionsAndNumbersItsQuestionsAsPrinted() {
        var sheet = QuizPaperSheetService.sheetOrderOf(PRINTABLE, 42);

        assertEquals(
                PRINTABLE.stream().map(PrintedQuestion::section).toList(),
                sheet.stream().map(PrintedQuestion::section).toList());
        assertEquals(
                IntStream.rangeClosed(1, 20).boxed().toList(),
                sheet.stream().map(PrintedQuestion::number).toList());
        assertNotEquals(
                PRINTABLE.stream().map(PrintedQuestion::questionId).toList(),
                sheet.stream().map(PrintedQuestion::questionId).toList());
    }

    @Test
    void twoSheetsDrawTwoOrdersAndOneSeedTheSameOneAgain() {
        assertEquals(
                QuizPaperSheetService.sheetOrderOf(PRINTABLE, 42), QuizPaperSheetService.sheetOrderOf(PRINTABLE, 42));
        assertNotEquals(
                QuizPaperSheetService.sheetOrderOf(PRINTABLE, 42), QuizPaperSheetService.sheetOrderOf(PRINTABLE, 43));
    }
}
