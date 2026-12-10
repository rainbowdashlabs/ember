/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.service;

import dev.chojo.ember.feature.quiz.entity.QuizQuestion;
import dev.chojo.ember.feature.quiz.entity.QuizQuestionType;
import dev.chojo.ember.util.Json;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** The bars of a revealed question count each answer once per participant, whatever a phone sent. */
class LiveQuizViewsTest {

    @Test
    void anAnswerPickedTwiceIsCountedOnceAndOddPicksNotAtAll() {
        var question = mock(QuizQuestion.class);
        when(question.quizQuestionType()).thenReturn(QuizQuestionType.MULTIPLE_CHOICE);
        when(question.configNode())
                .thenReturn(Json.MAPPER.readTree("{\"options\":[{\"text\":\"A\"},{\"text\":\"B\"}]}"));
        var answers = List.of(
                new LiveQuizSession.LiveQuizAnswer("{\"selected\":[0,0]}", 1, 1000),
                new LiveQuizSession.LiveQuizAnswer("{\"selected\":[1,7,-1]}", 0, 0),
                new LiveQuizSession.LiveQuizAnswer("not json", 0, 0));

        assertEquals(List.of(1, 1), LiveQuizViews.choices(question, answers));
    }

    @Test
    void trueAndFalseAreCountedAndOtherTypesHaveNoBars() {
        var trueFalse = mock(QuizQuestion.class);
        when(trueFalse.quizQuestionType()).thenReturn(QuizQuestionType.TRUE_FALSE);
        var ordering = mock(QuizQuestion.class);
        when(ordering.quizQuestionType()).thenReturn(QuizQuestionType.ORDERING);
        var answers = List.of(
                new LiveQuizSession.LiveQuizAnswer("{\"value\":true}", 1, 1000),
                new LiveQuizSession.LiveQuizAnswer("{\"value\":false}", 0, 0),
                new LiveQuizSession.LiveQuizAnswer("{}", 0, 0));

        assertEquals(List.of(1, 1), LiveQuizViews.choices(trueFalse, answers));
        assertEquals(List.of(), LiveQuizViews.choices(ordering, answers));
    }
}
