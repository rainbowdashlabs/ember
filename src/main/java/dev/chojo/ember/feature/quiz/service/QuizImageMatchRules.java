/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.service;

import dev.chojo.ember.api.refusal.QuizRefusal;
import dev.chojo.ember.feature.quiz.entity.QuestionConfig;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * What makes the pictures and terms of a matching question fit together.
 *
 * <p>A question still being set up may have no pictures and no terms yet, and a picture may wait for its
 * file. Once they are there, every id is given once and no picture shares its id with a term, since a
 * picture's id reaches the learner. Every picture names a term that exists, no two pictures name the same
 * term, and a picture key is a key.
 */
public final class QuizImageMatchRules {
    private QuizImageMatchRules() {}

    /**
     * Refuses a config whose pictures and terms do not fit together.
     *
     * @param config the config of a matching question
     */
    public static void requireValid(QuestionConfig.ImageMatch config) {
        if (!fits(config)) throw QuizRefusal.QUIZ_IMAGE_MATCH_DOES_NOT_FIT.raise();
    }

    /**
     * Refuses a config naming a picture key that is not one of the question's own further pictures.
     *
     * @param config        the config of a matching question
     * @param questionsKeys the keys of the question's further pictures
     */
    public static void requireOwnPictures(QuestionConfig.ImageMatch config, Set<UUID> questionsKeys) {
        boolean foreign =
                Objects.requireNonNullElse(config.items(), List.<QuestionConfig.ImageMatch.MatchItem>of()).stream()
                        .map(QuestionConfig.ImageMatch.MatchItem::pictureKey)
                        .filter(Objects::nonNull)
                        .anyMatch(key -> !questionsKeys.contains(UUID.fromString(key)));
        if (foreign) throw QuizRefusal.QUIZ_IMAGE_MATCH_DOES_NOT_FIT.raise();
    }

    static boolean fits(QuestionConfig.ImageMatch config) {
        var items = Objects.requireNonNullElse(config.items(), List.<QuestionConfig.ImageMatch.MatchItem>of());
        var terms = Objects.requireNonNullElse(config.terms(), List.<QuestionConfig.ImageLabel.LabelTerm>of());
        var termIds = new HashSet<String>();
        for (var term : terms) {
            if (blank(term.id()) || blank(term.text()) || !termIds.add(term.id())) return false;
        }
        var itemIds = new HashSet<String>();
        var namedTerms = new HashSet<String>();
        for (var item : items) {
            if (blank(item.id()) || termIds.contains(item.id()) || !itemIds.add(item.id())) return false;
            if (!termIds.contains(item.termId()) || !namedTerms.add(item.termId())) return false;
            String key = item.pictureKey();
            if (key != null && !isKey(key)) return false;
        }
        return true;
    }

    private static boolean isKey(String value) {
        try {
            UUID.fromString(value);
            return true;
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    private static boolean blank(String value) {
        return value == null || value.isBlank();
    }
}
