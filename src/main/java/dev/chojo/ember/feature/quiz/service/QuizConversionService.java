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
import dev.chojo.ember.feature.quiz.service.QuizGenerationService.BatchResult;
import dev.chojo.ember.util.Json;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;

/**
 * Turns questions into questions of another type with an AI provider.
 *
 * <p>One question is converted into a proposal that a person reviews in the editor and saves; a batch is written
 * at once and lists the questions that could not be converted. Either way the question keeps its id, category,
 * position, description and reports, and becomes an unchecked AI question once written. Types built around a
 * picture cannot be written by an AI, so they are no target; a picture question can be converted from its terms
 * and no longer shows its pictures, whose files stay. A question a test, an attempt or a printed sheet holds keeps
 * its type, since those hold only its id and would show the new type.
 */
@Singleton
public class QuizConversionService {
    private static final Logger log = LoggerFactory.getLogger(QuizConversionService.class);

    private final AiService aiService;
    private final QuizCatalogService catalogService;
    private final QuizQuestionService questionService;

    @Inject
    public QuizConversionService(
            AiService aiService, QuizCatalogService catalogService, QuizQuestionService questionService) {
        this.aiService = aiService;
        this.catalogService = catalogService;
        this.questionService = questionService;
    }

    /**
     * Rewrites one question of the station as the target type without saving it.
     *
     * @return the rewritten question for a person to review
     * @throws RefusalResponse when the target is a picture type, the question is not the station's or it is in use
     */
    public ConvertedQuestion propose(int stationId, int accountId, ConvertQuestionRequest request) {
        requireWritableTarget(request.targetType());
        var question = ownedQuestion(stationId, request.questionId());
        if (questionService.isInUse(question.id())) throw QuizRefusal.QUIZ_QUESTION_IN_USE.raise();
        var written =
                rewrite(stationId, accountId, request.provider(), request.model(), question, request.targetType());
        return new ConvertedQuestion(request.targetType(), written.title(), written.config());
    }

    /**
     * Rewrites the given questions of a catalog as the target type and saves each one at once. A question of
     * another catalog or already of the target type is left alone; one that is in use or that the provider could
     * not rewrite is listed with its reason.
     */
    public BatchResult convertAll(int stationId, int accountId, int catalogId, BatchConvertRequest request) {
        requireWritableTarget(request.targetType());
        QuizAiSupport.ownedCatalog(catalogService, stationId, catalogId);
        var wanted = request.questionIds() != null ? request.questionIds() : List.<Integer>of();
        int converted = 0;
        var errors = new ArrayList<String>();
        for (var question : questionService.findQuestions(catalogId)) {
            if (!wanted.contains(question.id()) || question.quizQuestionType() == request.targetType()) continue;
            try {
                if (questionService.isInUse(question.id())) throw QuizRefusal.QUIZ_QUESTION_IN_USE.raise();
                var written = rewrite(
                        stationId, accountId, request.provider(), request.model(), question, request.targetType());
                write(question, request.targetType(), written.title(), written.config());
                converted++;
            } catch (Exception e) {
                errors.add(QuizAiSupport.nameOf(question) + ": " + e.getMessage());
            }
        }
        return new BatchResult(converted, errors);
    }

    /**
     * Gives a stored question another type with the title and config a person reviewed, as the editor saves a
     * proposal. The rest of the edit is saved afterwards like any other.
     *
     * @throws RefusalResponse when the target is a picture type, the question is in use or the config does not fit
     */
    public void changeType(QuizQuestion question, QuizQuestionType type, String title, String config) {
        requireWritableTarget(type);
        write(question, type, title, config);
    }

    private void write(QuizQuestion question, QuizQuestionType type, String title, String config) {
        var changed = questionService
                .changeType(question.id(), type, title, config)
                .orElseThrow(QuizRefusal.AI_GENERATION_CATALOG_NOT_HERE::raise);
        questionService.updateQuestion(
                changed.id(),
                changed.categoryId(),
                changed.title(),
                changed.description(),
                null,
                changed.points(),
                changed.autoPoints(),
                Json.MAPPER.writeValueAsString(changed.config()),
                changed.position());
        questionService.markRewrittenByAi(changed.id());
        log.info("Converted quiz question {} into {}", question.id(), type);
    }

    private AiService.GeneratedQuestion rewrite(
            int stationId,
            int accountId,
            @Nullable AiVendor provider,
            @Nullable String model,
            QuizQuestion question,
            QuizQuestionType target) {
        return aiService.convertQuestion(
                stationId,
                accountId,
                QuizAiSupport.providerOf(provider),
                model,
                QuizQuestionText.describe(question),
                target,
                catalogService
                        .findCatalog(question.catalogId())
                        .map(catalogService::aiContextOf)
                        .orElse(null));
    }

    private static void requireWritableTarget(@Nullable QuizQuestionType target) {
        if (target == null || !target.writtenByAi()) throw QuizRefusal.AI_GENERATION_TYPE_NOT_WRITTEN.raise();
    }

    private QuizQuestion ownedQuestion(int stationId, int questionId) {
        var question =
                questionService.findQuestion(questionId).orElseThrow(QuizRefusal.AI_GENERATION_CATALOG_NOT_HERE::raise);
        QuizAiSupport.ownedCatalog(catalogService, stationId, question.catalogId());
        return question;
    }

    /**
     * @param questionId the question to rewrite
     * @param targetType the type to rewrite it as
     * @param provider   the AI provider, the default one when absent
     * @param model      the model, the station's choice when absent
     */
    public record ConvertQuestionRequest(
            int questionId,
            QuizQuestionType targetType,
            @Nullable AiVendor provider,
            @Nullable String model) {}

    /**
     * @param questionIds the questions of the catalog to rewrite
     * @param targetType  the type to rewrite them as
     * @param provider    the AI provider, the default one when absent
     * @param model       the model, the station's choice when absent
     */
    public record BatchConvertRequest(
            @Nullable List<Integer> questionIds,
            QuizQuestionType targetType,
            @Nullable AiVendor provider,
            @Nullable String model) {}

    /**
     * A question rewritten as another type, not saved yet.
     *
     * @param quizQuestionType the type it was rewritten as
     * @param title            the question text
     * @param config           the config of that type, as JSON
     */
    public record ConvertedQuestion(QuizQuestionType quizQuestionType, String title, String config) {}
}
