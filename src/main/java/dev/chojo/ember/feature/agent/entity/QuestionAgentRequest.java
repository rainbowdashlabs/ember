/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.agent.entity;

import dev.chojo.ember.feature.quiz.entity.AiVendor;
import dev.chojo.ember.feature.quiz.entity.QuizQuestionType;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * What a person asks the question agent for in the start dialog.
 *
 * @param catalogId        the catalog the questions are for
 * @param categoryId       the category they go into by default, or {@code null}
 * @param topic            what the questions are about, or {@code null} when documents are picked
 * @param documents        the wiki documents to read first, as refs like {@code wiki:12}; may be empty with a topic
 * @param count            how many questions, 1 to 30, or {@code null} for 10
 * @param difficultyMin    the easiest level, or {@code null} for the catalog's
 * @param difficultyMax    the hardest level, or {@code null} for the catalog's
 * @param types            the types allowed, or {@code null} for every type an AI writes
 * @param note             a note for the agent, such as the audience, or {@code null}
 * @param generalKnowledge whether questions may come from general knowledge where the wiki has nothing
 * @param vendor           the AI provider to use; a request without one is refused
 * @param model            the model to use, or {@code null} for the station's chosen one
 */
public record QuestionAgentRequest(
        int catalogId,
        @Nullable Integer categoryId,
        @Nullable String topic,
        @Nullable List<String> documents,
        @Nullable Integer count,
        @Nullable Integer difficultyMin,
        @Nullable Integer difficultyMax,
        @Nullable List<QuizQuestionType> types,
        @Nullable String note,
        boolean generalKnowledge,
        @Nullable AiVendor vendor,
        @Nullable String model) {}
