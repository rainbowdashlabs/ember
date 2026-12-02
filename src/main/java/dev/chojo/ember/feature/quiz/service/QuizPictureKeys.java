/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.service;

import dev.chojo.ember.feature.quiz.entity.QuestionConfig;
import dev.chojo.ember.feature.quiz.entity.QuizQuestionType;
import dev.chojo.ember.util.Json;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * The further pictures a question's config names, renamed without knowing the type.
 *
 * <p>Every config names a picture in a field called {@value #FIELD}, wherever in the config it sits. A
 * copy of a question into another catalog stores its pictures under new keys and renames them here, so
 * the copy never shares a key with its source.
 */
public final class QuizPictureKeys {
    /** The name of every config field that holds a picture key. */
    public static final String FIELD = "pictureKey";

    private QuizPictureKeys() {}

    /**
     * The config with every named picture key replaced by its new key. A key without a replacement is
     * dropped, so the copy never names a picture of its source.
     *
     * @param type    the question's type, which reads the result back
     * @param config  the config to rename
     * @param renamed the new key of every old one
     * @return the renamed config
     */
    public static QuestionConfig rename(QuizQuestionType type, QuestionConfig config, Map<UUID, UUID> renamed) {
        JsonNode tree = Json.MAPPER.valueToTree(config);
        replace(tree, renamed);
        return type.parseConfig(tree.toString());
    }

    private static void replace(JsonNode node, Map<UUID, UUID> renamed) {
        if (node instanceof ObjectNode object) {
            for (var entry : object.properties()) {
                if (FIELD.equals(entry.getKey())) {
                    var replacement = parse(entry.getValue()).map(renamed::get);
                    if (replacement.isPresent())
                        object.put(FIELD, replacement.get().toString());
                    else object.putNull(FIELD);
                } else {
                    replace(entry.getValue(), renamed);
                }
            }
        } else if (node.isArray()) {
            node.forEach(child -> replace(child, renamed));
        }
    }

    private static Optional<UUID> parse(JsonNode value) {
        if (value == null || !value.isString()) return Optional.empty();
        try {
            return Optional.of(UUID.fromString(value.asString()));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }
}
