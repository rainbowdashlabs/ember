/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.service;

import dev.chojo.ember.feature.quiz.entity.QuizQuestionType;
import dev.chojo.ember.util.Json;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

import static org.junit.jupiter.api.Assertions.assertTrue;

class QuizProposalCheckTest {

    private static JsonNode json(String text) {
        return Json.MAPPER.readTree(text);
    }

    private static String options(int right, int wrong) {
        var text = new StringBuilder("{\"pointsPerCorrect\":0.5,\"options\":[");
        for (int i = 0; i < right + wrong; i++) {
            if (i > 0) text.append(',');
            text.append("{\"text\":\"Antwort ")
                    .append(i)
                    .append("\",\"correct\":")
                    .append(i < right)
                    .append('}');
        }
        return text.append("]}").toString();
    }

    @Test
    void aCompleteQuestionWithinTheRulesHasNoProblems() {
        assertTrue(QuizProposalCheck.problems(QuizQuestionType.MULTIPLE_CHOICE, json(options(1, 3)))
                .isEmpty());
        assertTrue(QuizProposalCheck.problems(QuizQuestionType.ORDERING, json("{\"items\":[\"a\",\"b\",\"c\"]}"))
                .isEmpty());
    }

    @Test
    void aTypeNoAiWritesIsRefused() {
        var problems = QuizProposalCheck.problems(QuizQuestionType.IMAGE_LABEL, json("{}"));

        assertTrue(problems.getFirst().contains("not written by an AI"));
    }

    @Test
    void aConfigThatIsNoObjectIsRefused() {
        assertTrue(QuizProposalCheck.problems(QuizQuestionType.TRUE_FALSE, json("[1]"))
                .getFirst()
                .contains("JSON object"));
    }

    @Test
    void anIncompleteConfigIsRefused() {
        var problems = QuizProposalCheck.problems(QuizQuestionType.MULTIPLE_CHOICE, json(options(0, 3)));

        assertTrue(problems.getFirst().contains("not a complete"));
    }

    @Test
    void aConfigBreakingTheRulesOfItsTypeNamesThem() {
        var problems = QuizProposalCheck.problems(QuizQuestionType.MULTIPLE_CHOICE, json(options(1, 6)));

        assertTrue(problems.getFirst().contains("breaks the rules"));
        assertTrue(problems.getFirst().contains("wrong 2 to 3"));
    }
}
