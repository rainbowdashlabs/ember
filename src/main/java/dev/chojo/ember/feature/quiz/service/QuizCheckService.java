/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.refusal.QuizRefusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.feature.quiz.entity.AiVendor;
import dev.chojo.ember.feature.quiz.entity.QuizQuestion;
import dev.chojo.ember.feature.quiz.repository.QuizQuestionReportRepository;
import dev.chojo.ember.lifecycle.TaskScheduler;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;

/**
 * Has the AI check questions of the station for flaws without changing them. Each flaw is filed as a note on the
 * question, marked as written by the AI, so it is regenerated from or dismissed like a member's report. A new check
 * of a question replaces the AI notes still open on it.
 */
@Singleton
public class QuizCheckService {
    /** The most findings one check files, so a rambling answer cannot flood the notes of a question. */
    private static final int MAX_FINDINGS = 10;

    private static final Logger log = LoggerFactory.getLogger(QuizCheckService.class);
    private final AiService aiService;
    private final QuizCatalogService catalogService;
    private final QuizQuestionService questionService;
    private final QuizQuestionReportRepository reportRepository;
    private final QuizSourceRefService sources;
    private final AiJobs<QuestionCheckResult> jobs;

    @Inject
    public QuizCheckService(
            AiService aiService,
            QuizCatalogService catalogService,
            QuizQuestionService questionService,
            QuizQuestionReportRepository reportRepository,
            QuizSourceRefService sources,
            TaskScheduler scheduler) {
        this.sources = sources;
        this.aiService = aiService;
        this.catalogService = catalogService;
        this.questionService = questionService;
        this.reportRepository = reportRepository;
        this.jobs = new AiJobs<>(scheduler, "ai-question-check");
    }

    /**
     * Checks one question of the station and files what was found.
     *
     * @return how many flaws were filed
     * @throws RefusalResponse when the question is not the station's or its type cannot be read by the AI
     */
    public QuestionCheckResult check(StationSession session, QuestionCheckRequest request) {
        var question =
                QuizAiSupport.ownedQuestion(catalogService, questionService, session.stationId(), request.questionId());
        return new QuestionCheckResult(
                question.id(), checkAndFile(session, request.provider(), request.model(), question), null);
    }

    /**
     * Starts checking the given questions one after another. A question that is not the station's, cannot be read by
     * the AI or that the provider failed on is answered with its reason, and the rest carry on.
     *
     * @return the id the results are collected by
     * @throws RefusalResponse when no question is named
     */
    public String startBatch(StationSession session, QuestionCheckBatchRequest request) {
        var questionIds = request.questionIds() == null ? List.<Integer>of() : List.copyOf(request.questionIds());
        if (questionIds.isEmpty()) throw QuizRefusal.AI_BATCH_NEEDS_QUESTIONS.raise();
        return jobs.start(session.stationId(), answer -> {
            for (int questionId : questionIds) {
                answer.accept(checkOne(session, request, questionId));
            }
        });
    }

    /**
     * Hands over the results since the last poll.
     *
     * @throws RefusalResponse when the job is unknown or another station's
     */
    public QuestionCheckPollResponse poll(int stationId, String jobId) {
        var collected = jobs.poll(stationId, jobId);
        return new QuestionCheckPollResponse(collected.items(), collected.done());
    }

    private QuestionCheckResult checkOne(StationSession session, QuestionCheckBatchRequest request, int questionId) {
        try {
            var question =
                    QuizAiSupport.ownedQuestion(catalogService, questionService, session.stationId(), questionId);
            int filed = checkAndFile(session, request.provider(), request.model(), question);
            return new QuestionCheckResult(questionId, filed, null);
        } catch (RefusalResponse e) {
            return new QuestionCheckResult(questionId, 0, e.getMessage());
        } catch (RuntimeException e) {
            log.warn("AI check of question {} failed: {}", questionId, e.getMessage());
            return new QuestionCheckResult(questionId, 0, e.getMessage());
        }
    }

    private int checkAndFile(
            StationSession session, @Nullable AiVendor provider, @Nullable String model, QuizQuestion question) {
        if (!question.quizQuestionType().writtenByAi()) throw QuizRefusal.AI_GENERATION_TYPE_NOT_WRITTEN.raise();
        var catalog = QuizAiSupport.catalogContextOf(catalogService, question);
        String locale = catalog == null ? "de" : catalog.locale();
        var findings = aiService.checkQuestion(
                session.stationId(),
                session.accountId(),
                QuizAiSupport.providerOf(provider),
                model,
                QuizQuestionText.describe(question) + sourcesOf(session, question, locale),
                catalog);
        var notes = findings.stream()
                .limit(MAX_FINDINGS)
                .map(finding -> cut(finding.note(locale)))
                .toList();
        reportRepository.replaceAiFindings(question.id(), notes);
        log.info("AI check filed {} findings on question {}", notes.size(), question.id());
        return notes.size();
    }

    /**
     * The wiki passages a question rests on, as context for the check: only those of documents the member running
     * the check may open, so the AI provider gets nothing of the wiki the member could not read; empty without any.
     */
    private String sourcesOf(StationSession session, QuizQuestion question, String locale) {
        String passages = sources.passagesOf(session, question.id());
        if (passages.isEmpty()) return "";
        return "\n\n"
                + aiService.promptTemplate("check_sources", locale).strip().replace("{sources}", passages);
    }

    private static String cut(String note) {
        return note.length() > QuizQuestionReportService.MAX_NOTE_LENGTH
                ? note.substring(0, QuizQuestionReportService.MAX_NOTE_LENGTH)
                : note;
    }

    /**
     * @param questionId the question to check
     * @param provider   the AI provider, the default one when absent
     * @param model      the model, the station's choice when absent
     */
    public record QuestionCheckRequest(
            int questionId,
            @Nullable AiVendor provider,
            @Nullable String model) {}

    /**
     * @param questionIds the questions to check
     * @param provider    the AI provider, the default one when absent
     * @param model       the model, the station's choice when absent
     */
    public record QuestionCheckBatchRequest(
            @Nullable List<Integer> questionIds,
            @Nullable AiVendor provider,
            @Nullable String model) {}

    /**
     * What came of checking one question.
     *
     * @param questionId the question
     * @param findings   how many flaws were filed as notes on it
     * @param failure    why it could not be checked, absent when it was
     */
    public record QuestionCheckResult(
            int questionId, int findings, @Nullable String failure) {}

    /**
     * @param results what came of the questions checked since the last poll
     * @param done    whether every question is checked
     */
    public record QuestionCheckPollResponse(List<QuestionCheckResult> results, boolean done) {}
}
