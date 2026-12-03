/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.service;

import dev.chojo.ember.api.refusal.QuizRefusal;
import dev.chojo.ember.feature.quiz.entity.QuestionConfig;
import dev.chojo.ember.feature.quiz.entity.QuestionConfig.ImageLabel.LabelMode;
import org.jspecify.annotations.Nullable;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;

/**
 * What makes the places and terms of a picture to label fit together.
 *
 * <p>A question still being set up may have no places and no terms yet. Once it has them, every id is
 * given once and no place shares its id with a term, since a marker's id reaches the learner. Every place
 * names a term that exists and no two places name the same term, every marker and zone lies on the
 * picture, and in zone mode every place has a zone.
 */
public final class QuizImageLabelRules {
    private QuizImageLabelRules() {}

    /**
     * Refuses a config whose places and terms do not fit together.
     *
     * @param config the config of a question to label a picture
     */
    public static void requireValid(QuestionConfig.ImageLabel config) {
        if (!fits(config)) throw QuizRefusal.QUIZ_IMAGE_LABEL_DOES_NOT_FIT.raise();
    }

    static boolean fits(QuestionConfig.ImageLabel config) {
        var places = Objects.requireNonNullElse(config.places(), List.<QuestionConfig.ImageLabel.LabelPlace>of());
        var terms = Objects.requireNonNullElse(config.terms(), List.<QuestionConfig.ImageLabel.LabelTerm>of());
        var termIds = new HashSet<String>();
        for (var term : terms) {
            if (blank(term.id()) || blank(term.text()) || !termIds.add(term.id())) return false;
        }
        var placeIds = new HashSet<String>();
        if (places.stream().anyMatch(place -> termIds.contains(place.id()))) return false;
        var namedTerms = new HashSet<String>();
        boolean zones = config.modeOrDefault() == LabelMode.ZONES;
        for (var place : places) {
            if (blank(place.id()) || !placeIds.add(place.id())) return false;
            if (!termIds.contains(place.termId()) || !namedTerms.add(place.termId())) return false;
            if (!onPicture(place.x()) || !onPicture(place.y())) return false;
            if (zones && !fitsOnPicture(place.zone())) return false;
        }
        return true;
    }

    private static boolean fitsOnPicture(QuestionConfig.ImageLabel.@Nullable LabelZone zone) {
        return zone != null && onPicture(zone.x()) && onPicture(zone.y()) && zone.rx() > 0 && zone.ry() > 0;
    }

    private static boolean onPicture(double fraction) {
        return !Double.isNaN(fraction) && fraction >= 0 && fraction <= 1;
    }

    private static boolean blank(String value) {
        return value == null || value.isBlank();
    }
}
