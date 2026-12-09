/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.service;

import dev.chojo.ember.api.refusal.QuizRefusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.feature.quiz.entity.AiDifficulty;
import dev.chojo.ember.feature.quiz.entity.AiVendor;
import dev.chojo.ember.feature.quiz.entity.QuizQuestion;
import dev.chojo.ember.feature.quiz.entity.QuizQuestionType;
import dev.chojo.ember.lifecycle.TaskScheduler;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/**
 * Has the AI write questions of the station again as the same type, keeping their meaning, so a person can review
 * the result before it replaces the question.
 */
@Singleton
public class QuizRegenerationService {
    private static final Logger log = LoggerFactory.getLogger(QuizRegenerationService.class);
    private final AiService aiService;
    private final QuizCatalogService catalogService;
    private final QuizQuestionService questionService;
    private final QuizExplanationService explanationService;
    private final AiJobs<RegenerationResult> jobs;

    @Inject
    public QuizRegenerationService(
            AiService aiService,
            QuizCatalogService catalogService,
            QuizQuestionService questionService,
            QuizExplanationService explanationService,
            TaskScheduler scheduler) {
        this.aiService = aiService;
        this.catalogService = catalogService;
        this.questionService = questionService;
        this.explanationService = explanationService;
        this.jobs = new AiJobs<>(scheduler, "ai-question-regeneration");
    }

    /**
     * Starts writing the given questions again, one after another, without saving any. A question that
     * is not the station's, cannot be written by the AI or that the provider could not write is answered with its
     * reason, and the rest carry on.
     *
     * @return the id the proposals are collected by
     * @throws RefusalResponse when no question is named
     */
    public String startBatch(int stationId, int accountId, RegenerateBatchRequest request) {
        var questionIds = request.questionIds() == null ? List.<Integer>of() : List.copyOf(request.questionIds());
        if (questionIds.isEmpty()) throw QuizRefusal.AI_BATCH_NEEDS_QUESTIONS.raise();
        request.shapesOrNone().forEach((type, shape) -> shape.completedFor(type).check(type));
        AiDifficulty.checked(request.difficulty());
        return jobs.start(stationId, answer -> {
            for (int questionId : questionIds) {
                answer.accept(regenerateOne(stationId, accountId, request, questionId));
            }
        });
    }

    /**
     * Hands over the proposals written since the last poll.
     *
     * @throws RefusalResponse when the job is unknown or another station's
     */
    public RegenerationPollResponse poll(int stationId, String jobId) {
        var collected = jobs.poll(stationId, jobId);
        return new RegenerationPollResponse(collected.items(), collected.done());
    }

    private RegenerationResult regenerateOne(
            int stationId, int accountId, RegenerateBatchRequest request, int questionId) {
        try {
            var question = QuizAiSupport.ownedQuestion(catalogService, questionService, stationId, questionId);
            var proposal = rewrite(
                    stationId,
                    accountId,
                    request.provider(),
                    request.model(),
                    question,
                    request.noteFor(questionId),
                    request.shapesOrNone().get(question.quizQuestionType()),
                    request.difficulty());
            return new RegenerationResult(questionId, proposal, null);
        } catch (RefusalResponse e) {
            return new RegenerationResult(questionId, null, e.getMessage());
        } catch (RuntimeException e) {
            log.warn("AI regeneration of question {} failed: {}", questionId, e.getMessage());
            return new RegenerationResult(questionId, null, e.getMessage());
        }
    }

    /**
     * Writes one question of the station again without saving it.
     *
     * @return the rewritten question for a person to review
     * @throws RefusalResponse when the question is not the station's or its type cannot be written by the AI
     */
    public RegeneratedQuestion propose(int stationId, int accountId, RegenerateQuestionRequest request) {
        AiDifficulty.checked(request.difficulty());
        var question = QuizAiSupport.ownedQuestion(catalogService, questionService, stationId, request.questionId());
        return rewrite(
                stationId,
                accountId,
                request.provider(),
                request.model(),
                question,
                request.note(),
                request.shape(),
                request.difficulty());
    }

    RegeneratedQuestion rewrite(
            int stationId,
            int accountId,
            @Nullable AiVendor provider,
            @Nullable String model,
            QuizQuestion question,
            @Nullable String note,
            @Nullable GenerationShape chosen,
            @Nullable Integer target) {
        var type = question.quizQuestionType();
        if (!type.writtenByAi()) throw QuizRefusal.AI_GENERATION_TYPE_NOT_WRITTEN.raise();
        var shape = (chosen != null ? chosen : GenerationShape.ownedBy(question.config())).completedFor(type);
        shape.check(type);
        var catalog = QuizAiSupport.catalogContextOf(catalogService, question);
        Integer level = target != null ? target : question.difficulty();
        String levelRequest = level == null ? null : aiService.levelRequest(level, catalog, null);
        var written = aiService.regenerateQuestion(
                stationId,
                accountId,
                QuizAiSupport.providerOf(provider),
                model,
                QuizQuestionText.describe(question),
                type,
                shape,
                note,
                catalog,
                levelRequest == null || levelRequest.isEmpty() ? null : levelRequest);
        String explanation = question.explanation().isBlank()
                ? null
                : explanationService.draftFor(
                        stationId,
                        accountId,
                        provider,
                        model,
                        question.withContent(
                                written.title(), question.quizQuestionType().parseConfig(written.config())));
        return new RegeneratedQuestion(
                question.id(), question.quizQuestionType(), written.title(), written.config(), explanation, level);
    }

    /**
     * @param questionId the question to write again
     * @param provider   the AI provider, the default one when absent
     * @param model      the model, the station's choice when absent
     * @param note       what a person wants corrected, absent when the AI only rewords and fixes plain errors
     * @param shape      the parts the question is written with; absent keeps the parts the question has
     * @param difficulty the level to write the question at, 1 to 10; absent keeps the question's own level, or the
     *                   catalog's range for a question without one
     */
    public record RegenerateQuestionRequest(
            int questionId,
            @Nullable AiVendor provider,
            @Nullable String model,
            @Nullable String note,
            @Nullable GenerationShape shape,
            @Nullable Integer difficulty) {

        public RegenerateQuestionRequest(
                int questionId, @Nullable AiVendor provider, @Nullable String model, @Nullable String note) {
            this(questionId, provider, model, note, null, null);
        }

        public RegenerateQuestionRequest(
                int questionId,
                @Nullable AiVendor provider,
                @Nullable String model,
                @Nullable String note,
                @Nullable GenerationShape shape) {
            this(questionId, provider, model, note, shape, null);
        }
    }

    /**
     * A question written again as its own type, not saved yet.
     *
     * @param questionId       the question it replaces once a person saves it
     * @param quizQuestionType the question's type, unchanged
     * @param title            the question text
     * @param config           the config of that type, as JSON
     * @param explanation      why the answer of the rewritten question is right, drafted only when the question had
     *                         an explanation; absent otherwise
     * @param difficulty       the level the question was written at, the one asked for or its own; absent when it
     *                         had none and none was asked for
     */
    public record RegeneratedQuestion(
            int questionId,
            QuizQuestionType quizQuestionType,
            String title,
            String config,
            @Nullable String explanation,
            @Nullable Integer difficulty) {}

    /**
     * @param questionIds the questions to write again
     * @param provider    the AI provider, the default one when absent
     * @param model       the model, the station's choice when absent
     * @param note        what a person wants corrected in every one of them, absent for none
     * @param notes       what a person wants corrected in single questions, by question id, as reports name it
     * @param shapes      the parts to write the questions of a type with; a type left out keeps each question's own
     *                    size
     * @param difficulty  the level to write every question at, 1 to 10; absent keeps each question's own level, or
     *                    the catalog's range for a question without one
     */
    public record RegenerateBatchRequest(
            @Nullable List<Integer> questionIds,
            @Nullable AiVendor provider,
            @Nullable String model,
            @Nullable String note,
            @Nullable Map<Integer, String> notes,
            @Nullable Map<QuizQuestionType, GenerationShape> shapes,
            @Nullable Integer difficulty) {
        private static final int MAX_NOTE_LENGTH = 4000;

        public RegenerateBatchRequest(
                @Nullable List<Integer> questionIds,
                @Nullable AiVendor provider,
                @Nullable String model,
                @Nullable String note,
                @Nullable Map<Integer, String> notes) {
            this(questionIds, provider, model, note, notes, null, null);
        }

        public RegenerateBatchRequest(
                @Nullable List<Integer> questionIds,
                @Nullable AiVendor provider,
                @Nullable String model,
                @Nullable String note,
                @Nullable Map<Integer, String> notes,
                @Nullable Map<QuizQuestionType, GenerationShape> shapes) {
            this(questionIds, provider, model, note, notes, shapes, null);
        }

        /** The parts chosen per type; a type left out, or given without parts, keeps each question's own size. */
        Map<QuizQuestionType, GenerationShape> shapesOrNone() {
            if (shapes == null) return Map.of();
            var given = new EnumMap<QuizQuestionType, GenerationShape>(QuizQuestionType.class);
            shapes.forEach((type, shape) -> {
                if (type != null && shape != null) given.put(type, shape);
            });
            return given;
        }

        /** What to correct in one question: the note for all of them and the question's own, one after the other. */
        @Nullable
        String noteFor(int questionId) {
            var own = notes == null ? null : notes.get(questionId);
            var parts = Stream.of(note, own)
                    .filter(part -> part != null && !part.isBlank())
                    .map(String::strip)
                    .toList();
            if (parts.isEmpty()) return null;
            String joined = String.join("\n", parts);
            return joined.length() > MAX_NOTE_LENGTH ? joined.substring(0, MAX_NOTE_LENGTH) : joined;
        }
    }

    /**
     * What came of one question of a batch: a proposal, or why there is none.
     *
     * @param questionId the question
     * @param proposal   the question written again, absent when it failed
     * @param failure    why it failed, absent when there is a proposal
     */
    public record RegenerationResult(
            int questionId,
            @Nullable RegeneratedQuestion proposal,
            @Nullable String failure) {}

    /**
     * @param results what came of the questions done since the last poll
     * @param done    whether every question is done
     */
    public record RegenerationPollResponse(List<RegenerationResult> results, boolean done) {}
}
