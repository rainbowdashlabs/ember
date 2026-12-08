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
import dev.chojo.ember.lifecycle.TaskScheduler;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;

/**
 * Has the AI rate how hard questions of the station are, on the scale of the catalog difficulty, and keeps the level
 * at once: a rating changes nothing of what a question asks, so there is nothing to review.
 */
@Singleton
public class QuizRatingService {
    private static final Logger log = LoggerFactory.getLogger(QuizRatingService.class);
    private final AiService aiService;
    private final QuizCatalogService catalogService;
    private final QuizQuestionService questionService;
    private final AiJobs<QuestionRating> jobs;

    @Inject
    public QuizRatingService(
            AiService aiService,
            QuizCatalogService catalogService,
            QuizQuestionService questionService,
            TaskScheduler scheduler) {
        this.aiService = aiService;
        this.catalogService = catalogService;
        this.questionService = questionService;
        this.jobs = new AiJobs<>(scheduler, "ai-question-rating");
    }

    /**
     * Rates one question of the station and keeps the level.
     *
     * @throws RefusalResponse when the question is not the station's or its type cannot be read by the AI
     */
    public QuestionRating rate(int stationId, int accountId, RateQuestionRequest request) {
        var question = QuizAiSupport.ownedQuestion(catalogService, questionService, stationId, request.questionId());
        int level = rateAndKeep(stationId, accountId, request.provider(), request.model(), question);
        return new QuestionRating(question.id(), level, null);
    }

    /**
     * Starts rating the given questions one after another, keeping each level as it comes.
     *
     * @return the id the ratings are collected by
     * @throws RefusalResponse when no question is named
     */
    public String startBatch(int stationId, int accountId, RateBatchRequest request) {
        var questionIds = request.questionIds() == null ? List.<Integer>of() : List.copyOf(request.questionIds());
        if (questionIds.isEmpty()) throw QuizRefusal.AI_BATCH_NEEDS_QUESTIONS.raise();
        return jobs.start(stationId, answer -> {
            for (int questionId : questionIds) {
                answer.accept(rateOne(stationId, accountId, request, questionId));
            }
        });
    }

    /**
     * Hands over the ratings since the last poll.
     *
     * @throws RefusalResponse when the job is unknown or another station's
     */
    public RatingPollResponse poll(int stationId, String jobId) {
        var collected = jobs.poll(stationId, jobId);
        return new RatingPollResponse(collected.items(), collected.done());
    }

    private QuestionRating rateOne(int stationId, int accountId, RateBatchRequest request, int questionId) {
        try {
            var question = QuizAiSupport.ownedQuestion(catalogService, questionService, stationId, questionId);
            int level = rateAndKeep(stationId, accountId, request.provider(), request.model(), question);
            return new QuestionRating(questionId, level, null);
        } catch (RefusalResponse e) {
            return new QuestionRating(questionId, null, e.getMessage());
        } catch (RuntimeException e) {
            log.warn("AI rating of question {} failed: {}", questionId, e.getMessage());
            return new QuestionRating(questionId, null, e.getMessage());
        }
    }

    private int rateAndKeep(
            int stationId, int accountId, @Nullable AiVendor provider, @Nullable String model, QuizQuestion question) {
        if (!question.quizQuestionType().writtenByAi()) throw QuizRefusal.AI_GENERATION_TYPE_NOT_WRITTEN.raise();
        int level = aiService.rateDifficulty(
                stationId,
                accountId,
                QuizAiSupport.providerOf(provider),
                model,
                QuizQuestionText.describe(question),
                QuizAiSupport.catalogContextOf(catalogService, question));
        questionService.setDifficulty(question.id(), level);
        return level;
    }

    /**
     * @param questionId the question to rate
     * @param provider   the AI provider, the default one when absent
     * @param model      the model, the station's choice when absent
     */
    public record RateQuestionRequest(
            int questionId,
            @Nullable AiVendor provider,
            @Nullable String model) {}

    /**
     * @param questionIds the questions to rate
     * @param provider    the AI provider, the default one when absent
     * @param model       the model, the station's choice when absent
     */
    public record RateBatchRequest(
            @Nullable List<Integer> questionIds,
            @Nullable AiVendor provider,
            @Nullable String model) {}

    /**
     * What came of rating one question.
     *
     * @param questionId the question
     * @param difficulty the level it was given, absent when it could not be rated
     * @param failure    why it could not be rated, absent when it was
     */
    public record QuestionRating(
            int questionId,
            @Nullable Integer difficulty,
            @Nullable String failure) {}

    /**
     * @param results the ratings since the last poll
     * @param done    whether every question is rated
     */
    public record RatingPollResponse(List<QuestionRating> results, boolean done) {}
}
