/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.service;

import dev.chojo.ember.feature.quiz.entity.QuestionConfig;
import dev.chojo.ember.feature.quiz.entity.QuizQuestionType;
import dev.chojo.ember.util.Json;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Whether a config holds what a question of its type needs to be asked at all: options with a right one, pairs,
 * items, a gap, answers. Used for what an AI wrote and for a question given another type.
 */
final class QuizConfigFit {
    private static final Logger log = LoggerFactory.getLogger(QuizConfigFit.class);

    private QuizConfigFit() {}

    /**
     * Whether the config fits the type.
     *
     * @param configJson the config as JSON
     * @param quizQuestionType the type it is meant for
     * @return true when a question of that type can be asked with it
     */
    static boolean fits(String configJson, QuizQuestionType quizQuestionType) {
        try {
            return switch (quizQuestionType) {
                case MULTIPLE_CHOICE -> {
                    var options = Json.MAPPER
                            .readValue(configJson, QuestionConfig.MultipleChoice.class)
                            .options();
                    yield options != null
                            && options.size() >= 2
                            && options.stream().anyMatch(QuestionConfig.MultipleChoice.ChoiceOption::correct)
                            && options.stream().allMatch(o -> filled(o.text()));
                }
                case TRUE_FALSE -> {
                    Json.MAPPER.readValue(configJson, QuestionConfig.TrueFalse.class);
                    yield true;
                }
                case FREE_ANSWER -> {
                    var cfg = Json.MAPPER.readValue(configJson, QuestionConfig.FreeAnswer.class);
                    yield cfg.lines() > 0;
                }
                case FILL_IN_THE_BLANK -> {
                    var cfg = Json.MAPPER.readValue(configJson, QuestionConfig.FillInTheBlank.class);
                    var answers = cfg.answers();
                    yield filled(cfg.text())
                            && (!QuizGapText.answersOf(cfg.text()).isEmpty() || answers != null && !answers.isEmpty());
                }
                case CONNECT -> {
                    var pairs = Json.MAPPER
                            .readValue(configJson, QuestionConfig.Connect.class)
                            .pairs();
                    yield pairs != null
                            && pairs.size() >= 2
                            && pairs.stream().allMatch(p -> filled(p.left()) && filled(p.right()));
                }
                case ORDERING -> {
                    var items = Json.MAPPER
                            .readValue(configJson, QuestionConfig.Ordering.class)
                            .items();
                    yield items != null && items.size() >= 2 && items.stream().allMatch(QuizConfigFit::filled);
                }
                case IMAGE_TEXT -> true;
                case IMAGE_LABEL, IMAGE_MATCH -> false;
                case ENUMERATION -> {
                    var cfg = Json.MAPPER.readTree(configJson);
                    yield cfg.has("answers")
                            && cfg.get("answers").isArray()
                            && !cfg.get("answers").isEmpty();
                }
            };
        } catch (Exception e) {
            log.debug("Config validation failed for type {}: {}", quizQuestionType, e.getMessage());
            return false;
        }
    }

    private static boolean filled(@Nullable String text) {
        return text != null && !text.isBlank();
    }
}
