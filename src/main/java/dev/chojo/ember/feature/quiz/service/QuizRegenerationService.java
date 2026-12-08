/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.service;

import dev.chojo.ember.api.refusal.QuizRefusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.feature.quiz.entity.AiVendor;
import dev.chojo.ember.feature.quiz.entity.QuizQuestion;
import dev.chojo.ember.feature.quiz.entity.QuizQuestionType;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

/**
 * Has the AI write questions of the station again as the same type, keeping their meaning, so a person can review
 * the result before it replaces the question.
 */
@Singleton
public class QuizRegenerationService {
    private final AiService aiService;
    private final QuizCatalogService catalogService;
    private final QuizQuestionService questionService;

    @Inject
    public QuizRegenerationService(
            AiService aiService, QuizCatalogService catalogService, QuizQuestionService questionService) {
        this.aiService = aiService;
        this.catalogService = catalogService;
        this.questionService = questionService;
    }

    /**
     * Writes one question of the station again without saving it.
     *
     * @return the rewritten question for a person to review
     * @throws RefusalResponse when the question is not the station's or its type cannot be written by the AI
     */
    public RegeneratedQuestion propose(int stationId, int accountId, RegenerateQuestionRequest request) {
        var question = QuizAiSupport.ownedQuestion(catalogService, questionService, stationId, request.questionId());
        return rewrite(stationId, accountId, request.provider(), request.model(), question, request.note());
    }

    RegeneratedQuestion rewrite(
            int stationId,
            int accountId,
            @Nullable AiVendor provider,
            @Nullable String model,
            QuizQuestion question,
            @Nullable String note) {
        if (!question.quizQuestionType().writtenByAi()) throw QuizRefusal.AI_GENERATION_TYPE_NOT_WRITTEN.raise();
        var catalog = QuizAiSupport.catalogContextOf(catalogService, question);
        var written = aiService.regenerateQuestion(
                stationId,
                accountId,
                QuizAiSupport.providerOf(provider),
                model,
                QuizQuestionText.describe(question),
                question.quizQuestionType(),
                note,
                catalog);
        return new RegeneratedQuestion(question.id(), question.quizQuestionType(), written.title(), written.config());
    }

    /**
     * @param questionId the question to write again
     * @param provider   the AI provider, the default one when absent
     * @param model      the model, the station's choice when absent
     * @param note       what a person wants corrected, absent when the AI only rewords and fixes plain errors
     */
    public record RegenerateQuestionRequest(
            int questionId,
            @Nullable AiVendor provider,
            @Nullable String model,
            @Nullable String note) {}

    /**
     * A question written again as its own type, not saved yet.
     *
     * @param questionId       the question it replaces once a person saves it
     * @param quizQuestionType the question's type, unchanged
     * @param title            the question text
     * @param config           the config of that type, as JSON
     */
    public record RegeneratedQuestion(int questionId, QuizQuestionType quizQuestionType, String title, String config) {}
}
