/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.service;

import dev.chojo.ember.api.refusal.QuizRefusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.feature.quiz.entity.CatalogProgress;
import dev.chojo.ember.feature.quiz.entity.QuizCatalog;
import dev.chojo.ember.feature.quiz.entity.QuizQuestion;
import dev.chojo.ember.feature.quiz.entity.TrainingOutcome;
import dev.chojo.ember.feature.quiz.entity.TrainingProgress;
import dev.chojo.ember.feature.quiz.repository.QuizTrainingRepository;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Training with a memory: every answer is graded here and moves the question through the member's boxes, and the
 * questions to train come in the order the boxes ask for. The progress is the member's own.
 */
@Singleton
public class QuizTrainingService {
    /** The highest box whose questions count as weak. */
    private static final int WEAK_BOX = 2;

    private final QuizCatalogService catalogService;
    private final QuizQuestionService questionService;
    private final QuizAnswerGrader grader;
    private final QuizTrainingRepository progressRepository;

    @Inject
    public QuizTrainingService(
            QuizCatalogService catalogService,
            QuizQuestionService questionService,
            QuizAnswerGrader grader,
            QuizTrainingRepository progressRepository) {
        this.catalogService = catalogService;
        this.questionService = questionService;
        this.grader = grader;
        this.progressRepository = progressRepository;
    }

    /**
     * Grades one answer given in training and moves the question through the member's boxes. A question the grader
     * cannot grade, a free answer or a picture with text, counts by the member's own word whether they knew it.
     *
     * @throws RefusalResponse when the question is not in a training catalog of the station, or a self-graded
     *                         question comes without the member's word
     */
    public TrainingVerdict answer(int stationId, int memberId, int questionId, TrainingAnswerRequest request) {
        var question = trainableQuestion(stationId, questionId);
        var now = Instant.now();
        var before = progressOf(memberId, questionId, now);
        Double share = shareOf(question, request);
        if (share == null)
            return new TrainingVerdict(
                    TrainingOutcome.WRONG, 0, before.box(), before.box(), TrainingProgress.waitDays(before.box()));
        var outcome = TrainingOutcome.ofShare(share);
        var after = record(before, outcome, now);
        return new TrainingVerdict(outcome, share, before.box(), after.box(), TrainingProgress.waitDays(after.box()));
    }

    /**
     * Takes an answer given in a live quiz into the member's training memory, where it moves the question through
     * the boxes as a training answer would and counts in the question's statistics. The live quiz graded it already.
     *
     * @param share the part of the answer that was right, from 0 to 1
     */
    public void takeLiveAnswer(int memberId, int questionId, double share) {
        var now = Instant.now();
        record(progressOf(memberId, questionId, now), TrainingOutcome.ofShare(share), now);
    }

    private TrainingProgress progressOf(int memberId, int questionId, Instant now) {
        return progressRepository
                .find(memberId, questionId)
                .orElseGet(() -> TrainingProgress.first(memberId, questionId, now));
    }

    private TrainingProgress record(TrainingProgress before, TrainingOutcome outcome, Instant now) {
        var after = before.after(outcome, now);
        progressRepository.save(after);
        return after;
    }

    /**
     * The share of the points an answer earned: by the member's own word for the types the grader cannot grade, by
     * the grader otherwise. A question the grader fails on, a broken one, counts nothing and moves no box.
     *
     * @return the share from 0 to 1, or {@code null} when the answer could not be graded
     */
    private @Nullable Double shareOf(QuizQuestion question, TrainingAnswerRequest request) {
        if (!question.quizQuestionType().gradedOnItsOwn()) {
            Boolean known = request.known();
            if (known == null) throw QuizRefusal.QUIZ_TRAINING_NEEDS_OWN_WORD.raise();
            return known ? 1.0 : 0.0;
        }
        String answer = request.answer();
        double points = grader.autoGrade(question, answer != null ? answer : "");
        if (points < 0) return null;
        if (question.points() <= 0) return points > 0 ? 1.0 : 0.0;
        return Math.min(1, points / question.points());
    }

    /**
     * The questions of a training catalog in the order a way of training asks for: the overdue ones by when they
     * became due, then the ones never seen in a shuffled order; only the weak ones; or all of them.
     *
     * @throws RefusalResponse when the catalog is not a training catalog of the station
     */
    public List<QuizQuestion> questions(
            int stationId, int memberId, int catalogId, TrainingMode mode, TrainingFilter filter) {
        var catalog = trainableCatalog(stationId, catalogId);
        var questions = questionService.findQuestions(catalog.id()).stream()
                .filter(filter::admits)
                .toList();
        if (mode == TrainingMode.ALL) return questions;
        var progress = progressOf(memberId, catalog.id());
        var now = Instant.now();
        return switch (mode) {
            case DUE -> {
                var overdue = questions.stream()
                        .filter(question -> {
                            var known = progress.get(question.id());
                            return known != null && !known.dueAt().isAfter(now);
                        })
                        .sorted(Comparator.comparing(
                                question -> progress.get(question.id()).dueAt()))
                        .toList();
                var unseen = new ArrayList<>(questions.stream()
                        .filter(question -> !progress.containsKey(question.id()))
                        .toList());
                Collections.shuffle(unseen);
                var due = new ArrayList<>(overdue);
                due.addAll(unseen);
                yield due;
            }
            case WEAK ->
                questions.stream()
                        .filter(question -> {
                            var known = progress.get(question.id());
                            return known != null && known.box() <= WEAK_BOX;
                        })
                        .toList();
            case ALL -> questions;
        };
    }

    /**
     * How far the member has got in each training catalog of the station: how many questions lie in each box, how
     * many were never seen and how many are due now.
     */
    public List<CatalogProgress> progress(int stationId, int memberId) {
        var categories = progressRepository.trainingCategories(stationId);
        return progressRepository.countByCatalog(stationId, memberId).stream()
                .map(progress -> progress.withCategories(categories.getOrDefault(progress.catalogId(), List.of())))
                .toList();
    }

    private Map<Integer, TrainingProgress> progressOf(int memberId, int catalogId) {
        return progressRepository.findInCatalog(memberId, catalogId).stream()
                .collect(Collectors.toMap(TrainingProgress::questionId, Function.identity()));
    }

    private QuizQuestion trainableQuestion(int stationId, int questionId) {
        var question = questionService.findQuestion(questionId).orElseThrow(QuizRefusal.QUIZ_QUESTION_NOT_HERE::raise);
        trainableCatalog(stationId, question.catalogId());
        return question;
    }

    private QuizCatalog trainableCatalog(int stationId, int catalogId) {
        var catalog = catalogService
                .findCatalog(catalogId)
                .filter(found -> found.stationId() == stationId)
                .orElseThrow(QuizRefusal.QUIZ_QUESTION_NOT_HERE::raise);
        if (!catalog.trainingEnabled()) throw QuizRefusal.QUIZ_CATALOG_NOT_FOR_TRAINING.raise();
        return catalog;
    }

    /**
     * Which questions of a catalog are trained: those of the chosen categories, all when none is chosen, and those
     * whose level lies in the range; a question not rated is left out only when asked to.
     *
     * @param categoryIds   the categories to train, all when empty
     * @param minDifficulty the lowest level, none when absent
     * @param maxDifficulty the highest level, none when absent
     * @param ratedOnly     whether a question that is not rated is left out
     */
    public record TrainingFilter(
            Set<Integer> categoryIds,
            @Nullable Integer minDifficulty,
            @Nullable Integer maxDifficulty,
            boolean ratedOnly) {
        public static final TrainingFilter NONE = new TrainingFilter(Set.of(), null, null, false);

        public TrainingFilter {
            categoryIds = Set.copyOf(categoryIds);
        }

        boolean admits(QuizQuestion question) {
            if (!categoryIds.isEmpty()
                    && (question.categoryId() == null || !categoryIds.contains(question.categoryId()))) {
                return false;
            }
            var difficulty = question.difficulty();
            if (difficulty == null) return !ratedOnly;
            if (minDifficulty != null && difficulty < minDifficulty) return false;
            return maxDifficulty == null || difficulty <= maxDifficulty;
        }
    }

    /** The ways to train a catalog. */
    public enum TrainingMode {
        /** The overdue questions, oldest due first, then the never seen ones in a shuffled order. */
        DUE,
        /** The questions in the first two boxes. */
        WEAK,
        /** Every question. */
        ALL;

        /** The way named, the due questions when none or an unknown one is named. */
        public static TrainingMode of(@Nullable String name) {
            if (name == null) return DUE;
            for (var mode : values()) {
                if (mode.name().equalsIgnoreCase(name.strip())) return mode;
            }
            return DUE;
        }
    }

    /**
     * @param answer the answer as a test takes it, absent for a question the member grades themselves
     * @param known  for a question the grader cannot grade, whether the member knew it
     */
    public record TrainingAnswerRequest(
            @Nullable String answer, @Nullable Boolean known) {}

    /**
     * @param outcome   right, partly right or wrong
     * @param share     the share of the points the answer earned, 0 to 1
     * @param boxBefore the box the question was in before
     * @param boxAfter  the box it is in now
     * @param waitDays  the days until it is due again, 0 for right away
     */
    public record TrainingVerdict(TrainingOutcome outcome, double share, int boxBefore, int boxAfter, int waitDays) {}
}
