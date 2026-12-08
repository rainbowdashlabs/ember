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
 * Has the AI draft why the answers of questions of the station are right. A draft is never kept here: a person
 * reads it and saves the ones worth keeping, so the question's source stays what it was.
 */
@Singleton
public class QuizExplanationService {
    private static final Logger log = LoggerFactory.getLogger(QuizExplanationService.class);
    private final AiService aiService;
    private final QuizCatalogService catalogService;
    private final QuizQuestionService questionService;
    private final AiJobs<ExplanationDraft> jobs;

    @Inject
    public QuizExplanationService(
            AiService aiService,
            QuizCatalogService catalogService,
            QuizQuestionService questionService,
            TaskScheduler scheduler) {
        this.aiService = aiService;
        this.catalogService = catalogService;
        this.questionService = questionService;
        this.jobs = new AiJobs<>(scheduler, "ai-question-explanation");
    }

    /**
     * Drafts the explanation of one question of the station.
     *
     * @throws RefusalResponse when the question is not the station's or its type cannot be read by the AI
     */
    public ExplanationDraft draft(int stationId, int accountId, ExplainQuestionRequest request) {
        var question = QuizAiSupport.ownedQuestion(catalogService, questionService, stationId, request.questionId());
        return new ExplanationDraft(
                question.id(), write(stationId, accountId, request.provider(), request.model(), question), null);
    }

    /**
     * Drafts the explanation of a question just written again, so a regenerated question keeps having one.
     *
     * @param question the question as it was written again, unsaved
     * @return the draft, or the question's old explanation when the AI could not write one
     */
    public String draftFor(
            int stationId, int accountId, @Nullable AiVendor provider, @Nullable String model, QuizQuestion question) {
        try {
            return write(stationId, accountId, provider, model, question);
        } catch (RuntimeException e) {
            log.warn("AI explanation of regenerated question {} failed: {}", question.id(), e.getMessage());
            return question.explanation();
        }
    }

    /**
     * Starts drafting the explanations of the given questions one after another.
     *
     * @return the id the drafts are collected by
     * @throws RefusalResponse when no question is named
     */
    public String startBatch(int stationId, int accountId, ExplainBatchRequest request) {
        var questionIds = request.questionIds() == null ? List.<Integer>of() : List.copyOf(request.questionIds());
        if (questionIds.isEmpty()) throw QuizRefusal.AI_BATCH_NEEDS_QUESTIONS.raise();
        return jobs.start(stationId, answer -> {
            for (int questionId : questionIds) {
                answer.accept(draftOne(stationId, accountId, request, questionId));
            }
        });
    }

    /**
     * Hands over the drafts since the last poll.
     *
     * @throws RefusalResponse when the job is unknown or another station's
     */
    public ExplanationPollResponse poll(int stationId, String jobId) {
        var collected = jobs.poll(stationId, jobId);
        return new ExplanationPollResponse(collected.items(), collected.done());
    }

    private ExplanationDraft draftOne(int stationId, int accountId, ExplainBatchRequest request, int questionId) {
        try {
            var question = QuizAiSupport.ownedQuestion(catalogService, questionService, stationId, questionId);
            return new ExplanationDraft(
                    questionId, write(stationId, accountId, request.provider(), request.model(), question), null);
        } catch (RefusalResponse e) {
            return new ExplanationDraft(questionId, null, e.getMessage());
        } catch (RuntimeException e) {
            log.warn("AI explanation of question {} failed: {}", questionId, e.getMessage());
            return new ExplanationDraft(questionId, null, e.getMessage());
        }
    }

    private String write(
            int stationId, int accountId, @Nullable AiVendor provider, @Nullable String model, QuizQuestion question) {
        if (!question.quizQuestionType().writtenByAi()) throw QuizRefusal.AI_GENERATION_TYPE_NOT_WRITTEN.raise();
        return aiService.draftExplanation(
                stationId,
                accountId,
                QuizAiSupport.providerOf(provider),
                model,
                QuizQuestionText.describe(question),
                QuizAiSupport.catalogContextOf(catalogService, question));
    }

    /**
     * @param questionId the question to explain
     * @param provider   the AI provider, the default one when absent
     * @param model      the model, the station's choice when absent
     */
    public record ExplainQuestionRequest(
            int questionId,
            @Nullable AiVendor provider,
            @Nullable String model) {}

    /**
     * @param questionIds the questions to explain
     * @param provider    the AI provider, the default one when absent
     * @param model       the model, the station's choice when absent
     */
    public record ExplainBatchRequest(
            @Nullable List<Integer> questionIds,
            @Nullable AiVendor provider,
            @Nullable String model) {}

    /**
     * What came of drafting the explanation of one question.
     *
     * @param questionId  the question
     * @param explanation the draft, absent when none could be written
     * @param failure     why none could be written, absent when one was
     */
    public record ExplanationDraft(
            int questionId,
            @Nullable String explanation,
            @Nullable String failure) {}

    /**
     * @param results the drafts since the last poll
     * @param done    whether every question has its draft
     */
    public record ExplanationPollResponse(List<ExplanationDraft> results, boolean done) {}
}
