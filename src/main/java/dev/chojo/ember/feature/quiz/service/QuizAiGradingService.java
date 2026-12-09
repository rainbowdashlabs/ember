/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.service;

import dev.chojo.ember.api.refusal.QuizRefusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.feature.quiz.entity.AiVendor;
import dev.chojo.ember.feature.quiz.entity.AttemptStatus;
import dev.chojo.ember.feature.quiz.entity.QuestionConfig;
import dev.chojo.ember.feature.quiz.entity.QuizQuestion;
import dev.chojo.ember.feature.quiz.entity.QuizTestAnswer;
import dev.chojo.ember.feature.quiz.entity.QuizTestAttempt;
import dev.chojo.ember.feature.quiz.repository.QuizTestRepository;
import dev.chojo.ember.lifecycle.TaskScheduler;
import dev.chojo.ember.util.Json;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tools.jackson.databind.JsonNode;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Has the AI propose points for test answers: free answers and pictures with text, which the grader cannot grade, and
 * typed gaps and enumerations the grader did not find fully right, which the AI judges gap by gap and line by line. A
 * proposal is kept beside the answer and counts only once a person takes it into the points; the AI sees the answer
 * text, never who gave it.
 */
@Singleton
public class QuizAiGradingService {
    private static final Logger log = LoggerFactory.getLogger(QuizAiGradingService.class);
    private final AiService aiService;
    private final QuizCatalogService catalogService;
    private final QuizQuestionService questionService;
    private final QuizTestRepository testRepository;
    private final AiJobs<GradeProposal> jobs;

    @Inject
    public QuizAiGradingService(
            AiService aiService,
            QuizCatalogService catalogService,
            QuizQuestionService questionService,
            QuizTestRepository testRepository,
            TaskScheduler scheduler) {
        this.aiService = aiService;
        this.catalogService = catalogService;
        this.questionService = questionService;
        this.testRepository = testRepository;
        this.jobs = new AiJobs<>(scheduler, "ai-answer-grading");
    }

    /** Starts proposing points for the open free answers of one attempt. */
    public String startForAttempt(int stationId, int accountId, QuizTestAttempt attempt, GradeRequest request) {
        return start(stationId, accountId, List.of(attempt.id()), request);
    }

    /** Starts proposing points for the open free answers of every attempt of a test that was handed in. */
    public String startForTest(int stationId, int accountId, int testId, GradeRequest request) {
        var handedIn = testRepository.findAttempts(testId).stream()
                .filter(attempt -> attempt.status() != AttemptStatus.IN_PROGRESS)
                .map(QuizTestAttempt::id)
                .toList();
        return start(stationId, accountId, handedIn, request);
    }

    /**
     * Hands over the proposals made since the last poll.
     *
     * @throws RefusalResponse when the job is unknown or another station's
     */
    public GradePollResponse poll(int stationId, String jobId) {
        var collected = jobs.poll(stationId, jobId);
        return new GradePollResponse(collected.items(), collected.done());
    }

    private String start(int stationId, int accountId, List<Integer> attemptIds, GradeRequest request) {
        var answers = testRepository.findAnswersForAiGrading(attemptIds);
        return jobs.start(stationId, proposal -> {
            for (var answer : answers) {
                var made = proposeOne(stationId, accountId, request, answer);
                if (made != null) proposal.accept(made);
            }
        });
    }

    private @Nullable GradeProposal proposeOne(
            int stationId, int accountId, GradeRequest request, QuizTestAnswer answer) {
        try {
            var question = questionService
                    .findQuestion(answer.questionId())
                    .orElseThrow(QuizRefusal.QUIZ_QUESTION_NOT_HERE::raise);
            var parts = partsOf(question.config(), answer.answer());
            if (parts != null) return proposeParts(stationId, accountId, request, answer, question, parts);
            String text = answerText(answer.answer());
            if (text.isBlank()) return null;
            double step = question.config() instanceof QuestionConfig.FreeAnswer free
                    ? free.gradingStep()
                    : QuestionConfig.FreeAnswer.HALF;
            var grade = aiService.gradeAnswer(
                    stationId,
                    accountId,
                    QuizAiSupport.providerOf(request.provider()),
                    request.model(),
                    QuizQuestionText.describe(question),
                    question.points(),
                    step,
                    text,
                    QuizAiSupport.catalogContextOf(catalogService, question));
            if (!testRepository.proposeGrade(
                    answer.id(), answer.answer(), grade.points(), grade.reason(), grade.beyondSamples())) {
                return null;
            }
            return new GradeProposal(
                    answer.id(), answer.attemptId(), grade.points(), grade.reason(), grade.beyondSamples(), null);
        } catch (RefusalResponse e) {
            return new GradeProposal(answer.id(), answer.attemptId(), null, null, false, e.getMessage());
        } catch (RuntimeException e) {
            log.warn("AI grading of answer {} failed: {}", answer.id(), e.getMessage());
            return new GradeProposal(answer.id(), answer.attemptId(), null, null, false, e.getMessage());
        }
    }

    /**
     * Has the AI judge a gap text or an enumeration part by part and turns the verdicts into points the way the grader
     * counts them. An answer with nothing written gets no proposal.
     */
    private @Nullable GradeProposal proposeParts(
            int stationId,
            int accountId,
            GradeRequest request,
            QuizTestAnswer answer,
            QuizQuestion question,
            List<String> parts) {
        if (parts.stream().allMatch(String::isBlank)) return null;
        var grade = aiService.gradeParts(
                stationId,
                accountId,
                QuizAiSupport.providerOf(request.provider()),
                request.model(),
                QuizQuestionText.describe(question),
                parts,
                QuizAiSupport.catalogContextOf(catalogService, question));
        double points = pointsOfParts(question, grade.parts(), parts);
        if (!testRepository.proposeGrade(answer.id(), answer.answer(), points, grade.reason(), false, grade.parts())) {
            return null;
        }
        return new GradeProposal(answer.id(), answer.attemptId(), points, grade.reason(), false, null);
    }

    /**
     * The parts of an answer judged one by one: the word written in each gap of a gap text, empty where a gap was left
     * open, or the filled fields of an enumeration. Null for an answer taken as a whole.
     */
    static @Nullable List<String> partsOf(QuestionConfig config, @Nullable String answer) {
        JsonNode given;
        try {
            given = Json.MAPPER.readTree(answer == null ? "{}" : answer);
        } catch (RuntimeException e) {
            given = Json.MAPPER.createObjectNode();
        }
        return switch (config) {
            case QuestionConfig.FillInTheBlank fill -> {
                var gaps = given.path("gaps");
                var parts = new ArrayList<String>();
                for (int i = 0; i < QuizGapText.gapCount(fill.text()); i++) {
                    parts.add(gaps.path(String.valueOf(i)).asString("").strip());
                }
                yield parts;
            }
            case QuestionConfig.Enumeration _ -> {
                var lines = new ArrayList<String>();
                for (var item : given.path("items")) lines.add(item.asString(""));
                yield EnumerationMatch.pieces(lines);
            }
            default -> null;
        };
    }

    /**
     * The points the parts judged right earn, as the grader counts them: per right gap, or the share of the expected
     * items of an enumeration, never above the question's points. A right enumeration line counts the accepted answers
     * it names, at least one, wherever it stands, as the marks in the review do, so a reviewer who takes the proposal
     * sees the points the marks give. The points for the order come from the answers as written.
     */
    static double pointsOfParts(QuizQuestion question, List<Boolean> verdicts, List<String> parts) {
        double max = question.points();
        return switch (question.config()) {
            case QuestionConfig.Enumeration enumeration -> {
                var answers = Objects.requireNonNullElse(enumeration.answers(), List.<String>of());
                int expected = enumeration.requiredCount() > 0 ? enumeration.requiredCount() : answers.size();
                var match = EnumerationMatch.of(answers, parts, parts.size());
                int right = 0;
                for (int i = 0; i < verdicts.size(); i++) {
                    if (Boolean.TRUE.equals(verdicts.get(i))) right += match.weightOf(i);
                }
                yield QuizAnswerGrader.enumerationPoints(
                        right, expected, max, enumeration.orderBonus(), match.inOrder(expected));
            }
            case QuestionConfig.FillInTheBlank fill -> {
                int right = (int) verdicts.stream().filter(Boolean.TRUE::equals).count();
                yield QuizAnswerGrader.gapPoints(right, parts.size(), fill.pointsPerCorrect(), max);
            }
            default -> 0;
        };
    }

    /** The text of a free answer or a picture answer, empty for one left blank or unreadable. */
    static String answerText(@Nullable String answer) {
        if (answer == null) return "";
        try {
            return Json.MAPPER.readTree(answer).path("text").asString("").strip();
        } catch (RuntimeException e) {
            return "";
        }
    }

    /**
     * @param provider the AI provider, the default one when absent
     * @param model    the model, the station's choice when absent
     */
    public record GradeRequest(
            @Nullable AiVendor provider, @Nullable String model) {}

    /**
     * What the AI proposed for one answer.
     *
     * @param answerId      the answer
     * @param attemptId     the attempt it belongs to
     * @param points        the proposed points, absent when it failed
     * @param reason        one sentence on why, absent when it failed
     * @param beyondSamples whether the answer is right in substance but not among the sample answers
     * @param failure       why no proposal was made, absent when one was
     */
    public record GradeProposal(
            int answerId,
            int attemptId,
            @Nullable Double points,
            @Nullable String reason,
            boolean beyondSamples,
            @Nullable String failure) {}

    /**
     * @param results the proposals since the last poll
     * @param done    whether every answer has one
     */
    public record GradePollResponse(List<GradeProposal> results, boolean done) {}
}
