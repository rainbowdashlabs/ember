/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.service;

import dev.chojo.ember.api.refusal.QuizRefusal;
import dev.chojo.ember.feature.quiz.entity.AiVendor;
import dev.chojo.ember.feature.quiz.entity.QuestionConfig;
import dev.chojo.ember.feature.quiz.entity.QuizCatalog;
import dev.chojo.ember.feature.quiz.entity.QuizQuestion;
import org.jspecify.annotations.Nullable;

import java.util.Objects;

/** What the services working with an AI provider share: the default provider, the asking station's catalog, a question's name. */
final class QuizAiSupport {
    private static final AiVendor DEFAULT_PROVIDER = AiVendor.OPENAI;

    private QuizAiSupport() {}

    /**
     * The provider asked for, the default one when none is.
     */
    static AiVendor providerOf(@Nullable AiVendor provider) {
        return Objects.requireNonNullElse(provider, DEFAULT_PROVIDER);
    }

    /**
     * The catalog when it belongs to the station, refused otherwise.
     */
    static QuizCatalog ownedCatalog(QuizCatalogService catalogService, int stationId, int catalogId) {
        return catalogService
                .findCatalog(catalogId)
                .filter(catalog -> catalog.stationId() == stationId)
                .orElseThrow(QuizRefusal.AI_GENERATION_CATALOG_NOT_HERE::raise);
    }

    /**
     * The question when its catalog belongs to the station, refused the same way when it is missing or foreign.
     */
    static QuizQuestion ownedQuestion(
            QuizCatalogService catalogService, QuizQuestionService questionService, int stationId, int questionId) {
        var question =
                questionService.findQuestion(questionId).orElseThrow(QuizRefusal.AI_GENERATION_CATALOG_NOT_HERE::raise);
        ownedCatalog(catalogService, stationId, question.catalogId());
        return question;
    }

    /** What the AI is told about the catalog a question belongs to, nothing when the catalog is gone. */
    static @Nullable AiCatalogContext catalogContextOf(QuizCatalogService catalogService, QuizQuestion question) {
        return catalogService
                .findCatalog(question.catalogId())
                .map(catalogService::aiContextOf)
                .orElse(null);
    }

    /**
     * How a question is called in a list of results: its title, or the text of a gap question, whose title is the
     * same fixed one for every gap question.
     */
    static String nameOf(QuizQuestion question) {
        return question.config() instanceof QuestionConfig.FillInTheBlank fill
                        && QuizGapText.isFixedTitle(question.title())
                ? QuizGapText.plain(fill.text())
                : question.title();
    }
}
