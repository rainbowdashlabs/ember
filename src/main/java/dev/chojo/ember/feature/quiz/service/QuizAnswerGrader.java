/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.service;

import dev.chojo.ember.feature.quiz.entity.QuestionConfig;
import dev.chojo.ember.feature.quiz.entity.QuizAnswerValue;
import dev.chojo.ember.feature.quiz.entity.QuizAnswerValue.ImageLabel.Placement;
import dev.chojo.ember.feature.quiz.entity.QuizQuestion;
import dev.chojo.ember.feature.quiz.entity.QuizQuestionType;
import dev.chojo.ember.util.Json;
import jakarta.inject.Singleton;
import tools.jackson.databind.JsonNode;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Scores a submitted answer against the solution stored in its question's config. Question
 * types that have no machine-checkable solution, and answers that do not fit the shape
 * their type prescribes, are handed back for manual grading.
 */
@Singleton
public class QuizAnswerGrader {

    /**
     * Scores one answer.
     *
     * @param question   the answered question
     * @param answerJson the raw submitted payload
     * @return the awarded points, or a negative value when the answer needs manual grading
     */
    public double autoGrade(QuizQuestion question, String answerJson) {
        if (answerJson == null || answerJson.isBlank()) return 0;
        try {
            var config = question.configNode();
            var answer = Json.MAPPER.readTree(answerJson);
            return switch (question.quizQuestionType()) {
                case MULTIPLE_CHOICE -> gradeMultipleChoice(config, answer, question.points());
                case TRUE_FALSE -> gradeTrueFalse(config, answer, question.points());
                case CONNECT -> gradeConnect(config, answer, question.points());
                case ORDERING -> gradeOrdering(config, answer, question.points());
                case FILL_IN_THE_BLANK -> gradeFillBlank(config, answer, question.points());
                case ENUMERATION -> gradeEnumeration(config, answer, question.points());
                case IMAGE_LABEL -> gradeImageLabel(question, answerJson);
                case IMAGE_MATCH -> gradeImageMatch(question, answerJson);
                case FREE_ANSWER, IMAGE_TEXT -> -1;
            };
        } catch (Exception e) {
            return -1;
        }
    }

    private double gradeMultipleChoice(JsonNode config, JsonNode answer, double maxPoints) {
        var options = config.get("options");
        var selected = answer.get("selected");
        if (options == null || selected == null || !selected.isArray()) return 0;

        var correctSet = new HashSet<Integer>();
        for (int i = 0; i < options.size(); i++) {
            if (options.get(i).has("correct") && options.get(i).get("correct").asBoolean()) {
                correctSet.add(i);
            }
        }

        double pointsPerCorrect =
                config.has("pointsPerCorrect") ? config.get("pointsPerCorrect").asDouble() : 1;
        var picked = new HashSet<Integer>();
        for (var s : selected) picked.add(s.asInt());
        int correct = 0;
        int wrong = 0;
        for (int s : picked) {
            if (correctSet.contains(s)) correct++;
            else wrong++;
        }

        double points = (correct * pointsPerCorrect) - (wrong * pointsPerCorrect);
        return Math.clamp(points, 0, maxPoints);
    }

    private double gradeTrueFalse(JsonNode config, JsonNode answer, double maxPoints) {
        if (!config.has("correctAnswer") || !answer.has("value")) return 0;
        boolean correct = config.get("correctAnswer").asBoolean();
        boolean given = answer.get("value").asBoolean();
        return correct == given ? maxPoints : 0;
    }

    /**
     * The question's points when every pair is right, else the points per correct pair up to them, or the share of
     * pairs right when the question sets no points per pair. Every pair right earns all points even where the points
     * per pair, multiplied out, fall short of them.
     */
    private double gradeConnect(JsonNode config, JsonNode answer, double maxPoints) {
        var pairs = config.get("pairs");
        var givenPairs = answer.get("pairs");
        if (pairs == null || givenPairs == null) return 0;

        double ppc =
                config.has("pointsPerCorrect") ? config.get("pointsPerCorrect").asDouble() : 0;

        int correct = 0;
        for (int i = 0; i < pairs.size(); i++) {
            String expectedRight = pairs.get(i).get("right").asString();
            var given = givenPairs.get(String.valueOf(i));
            if (given != null && given.asString().equals(expectedRight)) {
                correct++;
            }
        }

        int totalPairs = pairs.size();
        if (totalPairs > 0 && correct == totalPairs) return maxPoints;
        if (ppc > 0) return Math.min(correct * ppc, maxPoints);
        return totalPairs == 0 ? 0 : (double) correct / totalPairs * maxPoints;
    }

    /**
     * The question's points per correct term for each term put where it belongs, on its own marker or
     * inside its own zone, up to the question's points. A distractor put anywhere earns nothing and costs
     * nothing, as a wrong pair does when connecting.
     */
    private double gradeImageLabel(QuizQuestion question, String answerJson) {
        if (!(question.config() instanceof QuestionConfig.ImageLabel label)) return 0;
        var places = label.places();
        if (places == null) return 0;
        if (!(QuizAnswerValue.parse(QuizQuestionType.IMAGE_LABEL, answerJson)
                instanceof QuizAnswerValue.ImageLabel given)) return 0;
        var placements = Objects.requireNonNullElse(given.placements(), Map.<String, Placement>of());
        boolean zones = label.modeOrDefault() == QuestionConfig.ImageLabel.LabelMode.ZONES;
        int correct = 0;
        for (var place : places) {
            var placement = placements.get(place.termId());
            if (placement != null && placedOn(place, placement, zones)) correct++;
        }
        return Math.min(correct * label.pointsPerCorrect(), question.points());
    }

    /**
     * The question's points per correct picture for each picture given its own term, up to the
     * question's points. A distractor given to a picture earns nothing and costs nothing.
     */
    private double gradeImageMatch(QuizQuestion question, String answerJson) {
        if (!(question.config() instanceof QuestionConfig.ImageMatch match)) return 0;
        var items = match.items();
        if (items == null) return 0;
        if (!(QuizAnswerValue.parse(QuizQuestionType.IMAGE_MATCH, answerJson)
                instanceof QuizAnswerValue.ImageMatch given)) return 0;
        var matches = Objects.requireNonNullElse(given.matches(), Map.<String, String>of());
        long correct = items.stream()
                .filter(item -> item.termId().equals(matches.get(item.id())))
                .count();
        return Math.min(correct * match.pointsPerCorrect(), question.points());
    }

    private static boolean placedOn(QuestionConfig.ImageLabel.LabelPlace place, Placement placement, boolean zones) {
        if (!zones) return place.id().equals(placement.placeId());
        var zone = place.zone();
        Double x = placement.x();
        Double y = placement.y();
        return zone != null && x != null && y != null && zone.contains(x, y);
    }

    /**
     * The question's points when every item is in place, else the points per item in place up to them, or nothing
     * when the question sets no points per item. Every item in place earns all points even where the points per
     * item, multiplied out, fall short of them.
     */
    private double gradeOrdering(JsonNode config, JsonNode answer, double maxPoints) {
        var items = config.get("items");
        var order = answer.get("order");
        if (items == null || order == null || !order.isArray()) return 0;

        double ppc =
                config.has("pointsPerCorrect") ? config.get("pointsPerCorrect").asDouble() : 0;

        int correct = 0;
        for (int i = 0; i < order.size(); i++) {
            if (order.get(i).asInt() == i) correct++;
        }

        if (correct == items.size()) return maxPoints;
        return ppc > 0 ? Math.min(correct * ppc, maxPoints) : 0;
    }

    /** Whether a written gap matches one of its right variants, regardless of case and surrounding space. */
    private static boolean accepts(List<String> variants, String given) {
        String written = given.trim();
        return variants.stream().anyMatch(variant -> variant.trim().equalsIgnoreCase(written));
    }

    /**
     * Scores a fill-in-the-blank answer. Answers arrive either as a map of gap index to
     * text, or as a single text for the one-gap questions that predate the map form. A gap counts when it matches
     * any of the variants written in its brackets.
     */
    private double gradeFillBlank(JsonNode config, JsonNode answer, double maxPoints) {
        var correctAnswers = config.get("answers");
        if ((correctAnswers == null || !correctAnswers.isArray() || correctAnswers.isEmpty()) && config.has("text")) {
            correctAnswers = Json.MAPPER.valueToTree(
                    QuizGapText.answersOf(config.path("text").asString(null)));
        }
        if (correctAnswers == null || !correctAnswers.isArray()) return -1;
        if (correctAnswers.isEmpty()) return -1;

        double ppc =
                config.has("pointsPerCorrect") ? config.get("pointsPerCorrect").asDouble() : 0;

        var gaps = answer.get("gaps");
        if (gaps != null && gaps.isObject()) {
            var variants = QuizGapText.variantsOf(config.path("text").asString(null));
            var shown = new ArrayList<String>();
            for (var answerNode : correctAnswers) shown.add(answerNode.asString());
            int correct = 0;
            for (int i = 0; i < correctAnswers.size(); i++) {
                var given = gaps.get(String.valueOf(i));
                var accepted = QuizGapText.acceptedAt(variants, shown, i);
                if (given != null && accepts(accepted, given.asString())) correct++;
            }
            return gapPoints(correct, correctAnswers.size(), ppc, maxPoints);
        }

        String given = answer.has("text") ? answer.get("text").asString().trim() : "";
        if (given.isEmpty()) return 0;
        var anyVariant = new ArrayList<String>();
        for (var a : correctAnswers) anyVariant.add(a.asString());
        QuizGapText.variantsOf(config.path("text").asString(null)).forEach(anyVariant::addAll);
        return accepts(anyVariant, given) ? (ppc > 0 ? ppc : maxPoints) : 0;
    }

    /** The points of an enumeration with this many items named right: their share of the expected items. */
    static double enumerationPoints(int right, int expected, double maxPoints) {
        return expected == 0 ? 0 : (double) Math.min(right, expected) / expected * maxPoints;
    }

    /**
     * The points of an enumeration: the share of expected items named of the points left beside the order points, plus
     * the order points when every expected item is named in its order.
     */
    static double enumerationPoints(int right, int expected, double maxPoints, double orderBonus, boolean inOrder) {
        double bonus = Math.min(Math.max(orderBonus, 0), maxPoints);
        return enumerationPoints(right, expected, maxPoints - bonus) + (inOrder ? bonus : 0);
    }

    /**
     * The points of a gap text with this many gaps right: the points per gap when the question sets them, up to its
     * points, otherwise the share of its gaps.
     */
    static double gapPoints(int right, int gaps, double perGap, double maxPoints) {
        if (perGap > 0) return Math.min(right * perGap, maxPoints);
        return gaps == 0 ? 0 : (double) right / gaps * maxPoints;
    }

    private double gradeEnumeration(JsonNode config, JsonNode answer, double maxPoints) {
        var correctAnswers = config.get("answers");
        if (correctAnswers == null || !correctAnswers.isArray()) return -1;
        int requiredCount = config.path("requiredCount").asInt(0) > 0
                ? config.get("requiredCount").asInt()
                : correctAnswers.size();
        boolean ordered =
                config.has("orderedRequired") && config.get("orderedRequired").asBoolean();
        double orderPoints = config.path("orderPoints").asDouble(0) > 0
                ? config.get("orderPoints").asDouble()
                : QuestionConfig.ORDER_POINTS;

        var written = answer.get("items");
        if (written == null || !written.isArray()) return 0;
        var lines = new ArrayList<String>();
        for (var item : written) lines.add(item.asString(""));
        var accepted = new ArrayList<String>();
        for (var a : correctAnswers) accepted.add(a.asString(""));

        var match = EnumerationMatch.of(accepted, lines, requiredCount);
        return enumerationPoints(
                match.right(), requiredCount, maxPoints, ordered ? orderPoints : 0, match.inOrder(requiredCount));
    }
}
