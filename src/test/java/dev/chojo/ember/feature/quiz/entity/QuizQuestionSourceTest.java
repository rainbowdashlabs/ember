/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.entity;

import dev.chojo.ember.util.Json;
import org.junit.jupiter.api.Test;

import static dev.chojo.ember.feature.quiz.entity.QuizQuestionSource.AI_GENERATED;
import static dev.chojo.ember.feature.quiz.entity.QuizQuestionSource.AI_GENERATED_VERIFIED;
import static dev.chojo.ember.feature.quiz.entity.QuizQuestionSource.HUMAN;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Which changes of a question's source a person may make, and what a new question starts as. */
class QuizQuestionSourceTest {
    @Test
    void anAiQuestionMovesBetweenCheckedAndUncheckedOnly() {
        assertTrue(AI_GENERATED.mayBecome(AI_GENERATED_VERIFIED));
        assertTrue(AI_GENERATED_VERIFIED.mayBecome(AI_GENERATED));
        assertFalse(AI_GENERATED.mayBecome(HUMAN));
        assertFalse(AI_GENERATED_VERIFIED.mayBecome(HUMAN));
    }

    @Test
    void aPersonsQuestionStaysOne() {
        assertTrue(HUMAN.mayBecome(HUMAN));
        assertFalse(HUMAN.mayBecome(AI_GENERATED));
        assertFalse(HUMAN.mayBecome(AI_GENERATED_VERIFIED));
    }

    @Test
    void aSourceNamedByAFileOrAPartnerFallsBackToAPersonsQuestion() {
        assertEquals(AI_GENERATED_VERIFIED, QuizQuestionSource.readOrHuman(" AI_GENERATED_VERIFIED "));
        assertEquals(HUMAN, QuizQuestionSource.readOrHuman(null));
        assertEquals(HUMAN, QuizQuestionSource.readOrHuman("WRITTEN_BY_A_ROBOT"));
    }

    @Test
    void aQuestionFromAPartnerWithoutSourceIsAPersonsQuestion() {
        var question = Json.MAPPER.readValue("""
                {"id": 1, "catalogId": 2, "quizQuestionType": "TRUE_FALSE", "title": "Is it?", "description": "",
                 "points": 1, "autoPoints": true, "config": {"correctAnswer": true}, "position": 0}""", QuizQuestion.class);
        assertEquals(HUMAN, question.source());
        var newer = Json.MAPPER.readValue("""
                {"id": 1, "catalogId": 2, "quizQuestionType": "TRUE_FALSE", "title": "Is it?", "description": "",
                 "points": 1, "autoPoints": true, "config": {"correctAnswer": true}, "position": 0,
                 "source": "SOMETHING_NEWER"}""", QuizQuestion.class);
        assertEquals(HUMAN, newer.source());
    }

    @Test
    void aNewQuestionIsAPersonsOrAnUncheckedAiQuestion() {
        assertEquals(HUMAN, QuizQuestionSource.forCreation(null));
        assertEquals(HUMAN, QuizQuestionSource.forCreation(HUMAN));
        assertEquals(AI_GENERATED, QuizQuestionSource.forCreation(AI_GENERATED));
        assertEquals(AI_GENERATED, QuizQuestionSource.forCreation(AI_GENERATED_VERIFIED));
    }
}
