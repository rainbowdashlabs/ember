/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.service;

import dev.chojo.ember.feature.quiz.entity.QuestionConfig;
import dev.chojo.ember.feature.quiz.entity.QuizCategory;
import dev.chojo.ember.feature.quiz.entity.QuizQuestion;
import dev.chojo.ember.feature.quiz.entity.TrainingOutcome;
import dev.chojo.ember.feature.quiz.repository.QuizCatalogRepository;
import dev.chojo.ember.feature.quiz.repository.QuizStatisticsRepository;
import dev.chojo.ember.feature.quiz.repository.QuizStatisticsRepository.AttemptTally;
import dev.chojo.ember.feature.quiz.repository.QuizStatisticsRepository.ContentSince;
import dev.chojo.ember.feature.quiz.repository.QuizStatisticsRepository.HandedInAnswer;
import dev.chojo.ember.feature.quiz.repository.QuizStatisticsRepository.TestAnswer;
import dev.chojo.ember.feature.quiz.repository.QuizStatisticsRepository.TrainingCounts;
import dev.chojo.ember.util.Json;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import tools.jackson.databind.JsonNode;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * How questions fare, for one catalog or one test: in tests, the share of points reached and what was chosen or
 * written; in training, how often they were known. Everything counts only since a question's content last changed, and
 * is computed when asked for.
 */
@Singleton
public class QuizStatisticsService {
    /** How many of the most frequent wrong entries are named per gap or per question. */
    private static final int WRONG_ENTRIES = 5;

    /** The lowest share first, then the most wrong answers, then the catalog's order, so ties stay put. */
    private static final Comparator<TestQuestionStatistics> MOST_OFTEN_WRONG_FIRST = Comparator.comparing(
                    (TestQuestionStatistics entry) -> entry.statistics().shareRight(),
                    Comparator.nullsLast(Comparator.naturalOrder()))
            .thenComparing(entry -> entry.outcomes().wrong(), Comparator.reverseOrder())
            .thenComparingInt(entry -> entry.question().catalogId())
            .thenComparingInt(entry -> entry.question().position())
            .thenComparingInt(entry -> entry.question().id());

    /** The lowest share first, then by name with the questions without a category last, so ties stay put. */
    private static final Comparator<CategoryStatistics> WORST_CATEGORY_FIRST = Comparator.comparing(
                    CategoryStatistics::shareRight, Comparator.nullsLast(Comparator.<Double>naturalOrder()))
            .thenComparing(CategoryStatistics::name, Comparator.nullsLast(Comparator.<String>naturalOrder()))
            .thenComparing(CategoryStatistics::categoryId, Comparator.nullsLast(Comparator.<Integer>naturalOrder()));

    private final QuizStatisticsRepository repository;
    private final QuizQuestionService questionService;
    private final QuizCatalogRepository catalogRepository;

    @Inject
    public QuizStatisticsService(
            QuizStatisticsRepository repository,
            QuizQuestionService questionService,
            QuizCatalogRepository catalogRepository) {
        this.repository = repository;
        this.questionService = questionService;
        this.catalogRepository = catalogRepository;
    }

    /** The statistics of every question of the catalog, in the catalog's order. */
    public List<QuestionStatistics> catalogStatistics(int catalogId) {
        var since = repository.contentSince(catalogId).stream()
                .collect(Collectors.toMap(ContentSince::questionId, ContentSince::since));
        var answers = repository.handedInAnswers(catalogId).stream()
                .collect(Collectors.groupingBy(HandedInAnswer::questionId));
        var training = repository.trainingCounts(catalogId).stream()
                .collect(Collectors.toMap(TrainingCounts::questionId, Function.identity()));
        return questionService.findQuestions(catalogId).stream()
                .map(question -> statisticsOf(
                        question,
                        since.get(question.id()),
                        answers.getOrDefault(question.id(), List.of()),
                        training.get(question.id())))
                .toList();
    }

    /**
     * How a test went over all its handed in attempts: per question, most often wrong first, and per catalog category,
     * worst first. Answers handed in before their question's content last changed are left out and counted.
     */
    public TestStatistics testStatistics(int testId, int stationId) {
        var answers = repository.testAnswers(testId);
        var questionIds = answers.stream()
                .map(answer -> answer.answer().questionId())
                .distinct()
                .toList();
        return testStatisticsOf(
                repository.attemptTally(testId),
                answers,
                questionService.findQuestionsByIds(questionIds),
                catalogRepository.findCategoriesByStation(stationId));
    }

    static TestStatistics testStatisticsOf(
            AttemptTally attempts,
            List<TestAnswer> answers,
            List<QuizQuestion> questions,
            List<QuizCategory> categories) {
        var counted = answers.stream()
                .filter(TestAnswer::counts)
                .map(TestAnswer::answer)
                .collect(Collectors.groupingBy(HandedInAnswer::questionId));
        int leftOut = (int) answers.stream().filter(answer -> !answer.counts()).count();
        var perQuestion = questions.stream()
                .filter(question -> counted.containsKey(question.id()))
                .map(question -> testQuestionOf(question, counted.get(question.id())))
                .sorted(MOST_OFTEN_WRONG_FIRST)
                .toList();
        var names = categories.stream().collect(Collectors.toMap(QuizCategory::id, QuizCategory::name));
        var perCategory = perQuestion.stream()
                .collect(Collectors.groupingBy(
                        question -> Optional.ofNullable(question.question().categoryId()),
                        LinkedHashMap::new,
                        Collectors.toList()))
                .entrySet()
                .stream()
                .map(entry -> categoryOf(
                        entry.getKey().orElse(null),
                        entry.getKey().map(names::get).orElse(null),
                        entry.getValue(),
                        counted))
                .sorted(WORST_CATEGORY_FIRST)
                .toList();
        return new TestStatistics(
                attempts.handedIn(), attempts.graded(), attempts.averageShare(), leftOut, perCategory, perQuestion);
    }

    private static TestQuestionStatistics testQuestionOf(QuizQuestion question, List<HandedInAnswer> answers) {
        return new TestQuestionStatistics(
                question, statisticsOf(question, null, answers, null), outcomesOf(question, gradedOf(answers)));
    }

    private static CategoryStatistics categoryOf(
            @Nullable Integer categoryId,
            @Nullable String name,
            List<TestQuestionStatistics> questions,
            Map<Integer, List<HandedInAnswer>> answers) {
        double reached = 0;
        double possible = 0;
        int graded = 0;
        var outcomes = new OutcomeTally(0, 0, 0);
        for (var entry : questions) {
            var question = entry.question();
            var gradedAnswers = gradedOf(answers.get(question.id()));
            graded += gradedAnswers.size();
            outcomes = outcomes.plus(entry.outcomes());
            if (question.points() <= 0) continue;
            possible += gradedAnswers.size() * question.points();
            reached += reachedOf(question, gradedAnswers);
        }
        Double share = possible > 0 ? reached / possible : null;
        return new CategoryStatistics(categoryId, name, questions.size(), graded, share, outcomes);
    }

    /** The points graded answers reached, each at most the question's points as they are now. */
    private static double reachedOf(QuizQuestion question, List<Double> graded) {
        return graded.stream()
                .mapToDouble(points -> Math.min(points, question.points()))
                .sum();
    }

    /** The points of the answers that are graded, one entry per graded answer. */
    private static List<Double> gradedOf(List<HandedInAnswer> answers) {
        List<Double> points = new ArrayList<>();
        for (HandedInAnswer answer : answers) {
            Double earned = answer.points();
            if (answer.graded() && earned != null) points.add(earned);
        }
        return points;
    }

    private static OutcomeTally outcomesOf(QuizQuestion question, List<Double> graded) {
        if (question.points() <= 0) return new OutcomeTally(0, 0, 0);
        var counts = graded.stream()
                .collect(Collectors.groupingBy(
                        points -> TrainingOutcome.ofShare(points / question.points()), Collectors.counting()));
        return new OutcomeTally(
                counts.getOrDefault(TrainingOutcome.RIGHT, 0L).intValue(),
                counts.getOrDefault(TrainingOutcome.PARTLY, 0L).intValue(),
                counts.getOrDefault(TrainingOutcome.WRONG, 0L).intValue());
    }

    static QuestionStatistics statisticsOf(
            QuizQuestion question,
            @Nullable Instant since,
            List<HandedInAnswer> answers,
            @Nullable TrainingCounts training) {
        var graded = gradedOf(answers);
        Double share = graded.isEmpty() || question.points() <= 0
                ? null
                : reachedOf(question, graded) / (graded.size() * question.points());
        var choices = new LinkedHashMap<String, Integer>();
        var wrong = new LinkedHashMap<WrongKey, Integer>();
        for (var answer : answers) {
            var node = readAnswer(answer.answer());
            if (node == null) continue;
            countChoices(question.config(), node, choices);
            countWrongEntries(question.config(), node, wrong);
        }
        return new QuestionStatistics(
                question.id(),
                since,
                answers.size(),
                graded.size(),
                share,
                choices.entrySet().stream()
                        .map(entry -> new ChoiceCount(entry.getKey(), entry.getValue()))
                        .toList(),
                mostFrequent(wrong),
                training == null
                        ? new TrainingTally(0, 0, 0)
                        : new TrainingTally(training.right(), training.partly(), training.wrong()));
    }

    private static @Nullable JsonNode readAnswer(@Nullable String answer) {
        if (answer == null) return null;
        try {
            return Json.MAPPER.readTree(answer);
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static void countChoices(QuestionConfig config, JsonNode answer, Map<String, Integer> choices) {
        if (config instanceof QuestionConfig.MultipleChoice) {
            var selected = answer.get("selected");
            if (selected == null || !selected.isArray()) return;
            for (var index : selected) choices.merge(String.valueOf(index.asInt()), 1, Integer::sum);
        } else if (config instanceof QuestionConfig.TrueFalse && answer.has("value")) {
            choices.merge(String.valueOf(answer.get("value").asBoolean()), 1, Integer::sum);
        }
    }

    private static void countWrongEntries(QuestionConfig config, JsonNode answer, Map<WrongKey, Integer> wrong) {
        List<String> fillAnswers = config instanceof QuestionConfig.FillInTheBlank fill ? fill.answers() : null;
        List<List<String>> fillVariants =
                config instanceof QuestionConfig.FillInTheBlank fill ? QuizGapText.variantsOf(fill.text()) : List.of();
        List<QuestionConfig.Connect.Pair> connectPairs =
                config instanceof QuestionConfig.Connect connect ? connect.pairs() : null;
        if (fillAnswers != null) {
            var gaps = answer.get("gaps");
            if (gaps == null || !gaps.isObject()) return;
            for (int i = 0; i < fillAnswers.size(); i++) {
                var given = gaps.get(String.valueOf(i));
                if (given == null) continue;
                String text = given.asString().strip();
                var accepted = QuizGapText.acceptedAt(fillVariants, fillAnswers, i);
                if (!text.isEmpty() && accepted.stream().noneMatch(text::equalsIgnoreCase)) {
                    wrong.merge(new WrongKey(String.valueOf(i + 1), text), 1, Integer::sum);
                }
            }
        } else if (connectPairs != null) {
            var pairs = answer.get("pairs");
            if (pairs == null || !pairs.isObject()) return;
            for (int i = 0; i < connectPairs.size(); i++) {
                var given = pairs.get(String.valueOf(i));
                var pair = connectPairs.get(i);
                if (given != null && !given.asString().equals(pair.right())) {
                    wrong.merge(new WrongKey(pair.left(), given.asString()), 1, Integer::sum);
                }
            }
        }
    }

    private static List<WrongEntry> mostFrequent(Map<WrongKey, Integer> wrong) {
        var entries = new ArrayList<WrongEntry>();
        wrong.forEach((key, count) -> entries.add(new WrongEntry(key.slot(), key.text(), count)));
        return entries.stream()
                .sorted(Comparator.comparingInt(WrongEntry::count).reversed())
                .limit(WRONG_ENTRIES)
                .toList();
    }

    private record WrongKey(String slot, String text) {}

    /**
     * How one question fares.
     *
     * @param questionId    the question
     * @param since         when its content last changed, from which on answers count
     * @param answers       the answers handed in to tests since then
     * @param gradedAnswers how many of them are graded
     * @param shareRight    the share of the question's points the graded answers reached, 0 to 1; absent without
     *                      graded answers
     * @param choices       how often each option was chosen: a multiple choice option by its index, true or false by
     *                      its value; empty for other types
     * @param wrongEntries  the most frequent wrong entries: per gap by its number, per pair by its left term
     * @param training      how often it was known in training since then
     */
    public record QuestionStatistics(
            int questionId,
            @Nullable Instant since,
            int answers,
            int gradedAnswers,
            @Nullable Double shareRight,
            List<ChoiceCount> choices,
            List<WrongEntry> wrongEntries,
            TrainingTally training) {}

    /**
     * @param choice the option's index, or {@code true} or {@code false}
     * @param count  how often it was chosen
     */
    public record ChoiceCount(String choice, int count) {}

    /**
     * @param slot  where it was written: the gap's number or the pair's left term
     * @param text  what was written or paired there
     * @param count how often
     */
    public record WrongEntry(String slot, String text, int count) {}

    /**
     * @param right  training answers that were right
     * @param partly training answers that were partly right
     * @param wrong  training answers that were wrong
     */
    public record TrainingTally(int right, int partly, int wrong) {}

    /**
     * @param right  graded answers that reached all of the question's points
     * @param partly graded answers that reached some
     * @param wrong  graded answers that reached none
     */
    public record OutcomeTally(int right, int partly, int wrong) {
        OutcomeTally plus(OutcomeTally other) {
            return new OutcomeTally(right + other.right, partly + other.partly, wrong + other.wrong);
        }
    }

    /**
     * How a test went over all its handed in attempts.
     *
     * @param handedIn     attempts handed in, graded or not
     * @param graded       attempts graded
     * @param averageShare the average share of points of the graded attempts, 0 to 1; absent without any
     * @param leftOut      answers left out because their question's content changed after they were handed in
     * @param categories   per catalog category, worst first
     * @param questions    per question, most often wrong first
     */
    public record TestStatistics(
            int handedIn,
            int graded,
            @Nullable Double averageShare,
            int leftOut,
            List<CategoryStatistics> categories,
            List<TestQuestionStatistics> questions) {}

    /**
     * @param question   the question as it is now
     * @param statistics what was chosen and written, and the share of points reached
     * @param outcomes   the graded answers by right, partly and wrong
     */
    public record TestQuestionStatistics(QuizQuestion question, QuestionStatistics statistics, OutcomeTally outcomes) {}

    /**
     * @param categoryId    the catalog category, absent for questions without one
     * @param name          its name, absent for questions without one
     * @param questions     how many of the test's questions it holds
     * @param gradedAnswers graded answers to those questions
     * @param shareRight    the points reached over the points possible of those answers, 0 to 1; absent without any
     * @param outcomes      those answers by right, partly and wrong
     */
    public record CategoryStatistics(
            @Nullable Integer categoryId,
            @Nullable String name,
            int questions,
            int gradedAnswers,
            @Nullable Double shareRight,
            OutcomeTally outcomes) {}
}
