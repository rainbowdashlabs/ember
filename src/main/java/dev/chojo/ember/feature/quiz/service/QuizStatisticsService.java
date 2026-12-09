/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.service;

import dev.chojo.ember.feature.quiz.entity.QuestionConfig;
import dev.chojo.ember.feature.quiz.entity.QuizQuestion;
import dev.chojo.ember.feature.quiz.repository.QuizStatisticsRepository;
import dev.chojo.ember.feature.quiz.repository.QuizStatisticsRepository.ContentSince;
import dev.chojo.ember.feature.quiz.repository.QuizStatisticsRepository.HandedInAnswer;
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
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * How the questions of a catalog fare: in tests, the share of points reached and what was chosen or written; in
 * training, how often they were known. Everything counts only since a question's content last changed, and is
 * computed when asked for.
 */
@Singleton
public class QuizStatisticsService {
    /** How many of the most frequent wrong entries are named per gap or per question. */
    private static final int WRONG_ENTRIES = 5;

    private final QuizStatisticsRepository repository;
    private final QuizQuestionService questionService;

    @Inject
    public QuizStatisticsService(QuizStatisticsRepository repository, QuizQuestionService questionService) {
        this.repository = repository;
        this.questionService = questionService;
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

    static QuestionStatistics statisticsOf(
            QuizQuestion question,
            @Nullable Instant since,
            List<HandedInAnswer> answers,
            @Nullable TrainingCounts training) {
        var graded = answers.stream()
                .filter(answer -> answer.graded() && answer.points() != null)
                .toList();
        Double share = graded.isEmpty() || question.points() <= 0
                ? null
                : graded.stream().mapToDouble(HandedInAnswer::points).sum() / (graded.size() * question.points());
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
                share == null ? null : Math.min(1, share),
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
}
