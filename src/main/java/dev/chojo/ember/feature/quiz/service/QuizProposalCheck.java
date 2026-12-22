/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.service;

import dev.chojo.ember.feature.quiz.entity.QuizQuestionType;
import dev.chojo.ember.util.Json;
import tools.jackson.databind.JsonNode;

import java.util.List;
import java.util.stream.Collectors;

/**
 * Whether a question an AI wrote may be offered for review: the type is one an AI writes, the config holds what a
 * question of the type needs to be asked, and it keeps to the parts the type is written with. The answer names what
 * is wrong in words an AI can correct its next attempt by.
 */
public final class QuizProposalCheck {

    private QuizProposalCheck() {}

    /**
     * What is wrong with a written question.
     *
     * @param type   the type it is written as
     * @param config its config as JSON
     * @return the problems, none for a question that may be proposed
     */
    public static List<String> problems(QuizQuestionType type, JsonNode config) {
        if (!type.writtenByAi()) return List.of("Questions of type " + type + " are not written by an AI.");
        if (!config.isObject()) return List.of("The config has to be a JSON object.");
        String json = config.toString();
        if (!QuizConfigFit.fits(json, type)) {
            return List.of("The config is not a complete " + type + " question; follow the schema of the type.");
        }
        var parsed = type.readConfig(json);
        if (parsed.isEmpty()) return List.of("The config does not match the schema of " + type + ".");
        var shape = GenerationShape.defaultsFor(type).completedFor(type);
        if (shape.fits(parsed.get())) return List.of();
        String rules = shape.rulesFor(type).stream()
                .map(rule -> rule.part() + " " + rule.min() + " to " + rule.max())
                .collect(Collectors.joining(", "));
        return List.of("The config breaks the rules of " + type + ": " + rules + ".");
    }

    /**
     * A config as its type reads it, without the fields the type does not know.
     *
     * @param config a config {@link #problems} found nothing wrong with
     * @return the config written back from what the type read
     * @throws IllegalArgumentException when the config cannot be read as the type
     */
    public static JsonNode cleaned(QuizQuestionType type, JsonNode config) {
        var parsed = type.readConfig(config.toString())
                .orElseThrow(() -> new IllegalArgumentException("The config cannot be read as " + type));
        return Json.MAPPER.valueToTree(parsed);
    }
}
