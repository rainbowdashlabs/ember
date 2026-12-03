/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.service;

import dev.chojo.ember.api.refusal.QuizRefusal;
import dev.chojo.ember.feature.quiz.entity.CreateQuestionCommand;
import dev.chojo.ember.feature.quiz.entity.QuestionConfig;
import dev.chojo.ember.feature.quiz.entity.QuizQuestion;
import dev.chojo.ember.feature.quiz.entity.QuizQuestionPicture;
import dev.chojo.ember.feature.quiz.entity.QuizQuestionType;
import dev.chojo.ember.feature.quiz.repository.QuizCatalogRepository;
import dev.chojo.ember.feature.quiz.repository.QuizQuestionPictureRepository;
import dev.chojo.ember.util.Json;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * The questions inside a catalog, including the point value a question derives from its
 * own config when it is configured for automatic points.
 */
@Singleton
public class QuizQuestionService {
    private static final Logger log = LoggerFactory.getLogger(QuizQuestionService.class);

    private final QuizCatalogRepository catalogRepository;
    private final QuizQuestionPictureRepository pictureRepository;

    @Inject
    public QuizQuestionService(
            QuizCatalogRepository catalogRepository, QuizQuestionPictureRepository pictureRepository) {
        this.catalogRepository = catalogRepository;
        this.pictureRepository = pictureRepository;
    }

    public List<QuizQuestion> findQuestions(int catalogId) {
        return catalogRepository.findQuestions(catalogId);
    }

    public Optional<QuizQuestion> findQuestion(int id) {
        return catalogRepository.findQuestionById(id);
    }

    public List<QuizQuestion> findQuestionsByIds(List<Integer> ids) {
        return catalogRepository.findQuestionsByIds(ids);
    }

    public int countQuestions(int catalogId) {
        return catalogRepository.countQuestions(catalogId);
    }

    /**
     * Creates a question someone set up from scratch. Such a question has no further pictures yet, so a
     * config naming one names a picture of another question and is refused.
     */
    public QuizQuestion createNewQuestion(CreateQuestionCommand command) {
        if (command.config() instanceof QuestionConfig.ImageMatch match) {
            QuizImageMatchRules.requireValid(match);
            QuizImageMatchRules.requireOwnPictures(match, Set.of());
        }
        return createQuestion(command);
    }

    /**
     * Creates a question from a {@link CreateQuestionCommand}. When the command asks for
     * automatic points, the point value is derived from the config instead of the value
     * the command carries.
     */
    public QuizQuestion createQuestion(CreateQuestionCommand command) {
        requireFittingConfig(command.config());
        String configStr = serializeConfig(command.config());
        double effectivePoints = command.autoPoints()
                ? calculateAutoPoints(command.questionType(), configStr, command.points())
                : command.points();
        var question = catalogRepository.createQuestion(
                command.catalogId(),
                command.categoryId(),
                command.questionType(),
                command.title(),
                command.description(),
                command.imageUrl(),
                effectivePoints,
                command.autoPoints(),
                configStr,
                command.position());
        log.info(
                "Created quiz question {} in catalog {} (type {})",
                question.id(),
                command.catalogId(),
                command.questionType());
        return question;
    }

    public boolean updateQuestion(
            int id,
            @Nullable Integer categoryId,
            String title,
            String description,
            @Nullable String imageUrl,
            double points,
            boolean autoPoints,
            String config,
            int position) {
        double effectivePoints = points;
        var stored = catalogRepository.findQuestionById(id);
        if (config != null) stored.ifPresent(question -> requireFittingConfig(id, question.quizQuestionType(), config));
        if (autoPoints && config != null) {
            var existing = stored;
            if (existing.isPresent()) {
                effectivePoints = calculateAutoPoints(existing.get().quizQuestionType(), config, points);
            }
        }
        boolean updated = catalogRepository.updateQuestion(
                id, categoryId, title, description, imageUrl, effectivePoints, autoPoints, config, position);
        if (updated) {
            log.info("Updated quiz question {}", id);
        } else {
            log.warn("Update for quiz question {} affected zero rows", id);
        }
        return updated;
    }

    public boolean deleteQuestion(int id) {
        boolean deleted = catalogRepository.deleteQuestion(id);
        if (deleted) {
            log.info("Deleted quiz question {}", id);
        } else {
            log.warn("Delete for quiz question {} affected zero rows", id);
        }
        return deleted;
    }

    /**
     * Refuses a config of a type with rules of its own when it breaks them.
     */
    private static void requireFittingConfig(@Nullable QuestionConfig config) {
        if (config instanceof QuestionConfig.ImageLabel label) QuizImageLabelRules.requireValid(label);
        if (config instanceof QuestionConfig.ImageMatch match) QuizImageMatchRules.requireValid(match);
    }

    /**
     * Refuses a stored config of a type with rules of its own when it breaks them or cannot be read as
     * that type at all, and a matching question naming a picture that is not one of its own.
     */
    private void requireFittingConfig(int questionId, QuizQuestionType type, String config) {
        var read = type.readConfig(config);
        if (type == QuizQuestionType.IMAGE_LABEL && read.isEmpty()) {
            throw QuizRefusal.QUIZ_IMAGE_LABEL_DOES_NOT_FIT.raise();
        }
        if (type == QuizQuestionType.IMAGE_MATCH && read.isEmpty()) {
            throw QuizRefusal.QUIZ_IMAGE_MATCH_DOES_NOT_FIT.raise();
        }
        read.ifPresent(QuizQuestionService::requireFittingConfig);
        if (read.orElse(null) instanceof QuestionConfig.ImageMatch match) {
            var keys = pictureRepository.findByQuestion(questionId).stream()
                    .map(QuizQuestionPicture::key)
                    .collect(Collectors.toSet());
            QuizImageMatchRules.requireOwnPictures(match, keys);
        }
    }

    private String serializeConfig(QuestionConfig config) {
        if (config == null) return "{}";
        try {
            return Json.MAPPER.writeValueAsString(config);
        } catch (Exception e) {
            return "{}";
        }
    }

    /**
     * Calculates auto-points from the question config based on type.
     * Uses {@link QuizQuestionType#parseConfig} for typed deserialization and
     * {@link QuestionConfig#autoPoints} for the calculation.
     */
    private double calculateAutoPoints(QuizQuestionType type, String configStr, double fallback) {
        var config = type.parseConfig(configStr);
        if (config instanceof QuestionConfig.Unknown) return fallback;
        double points = config.autoPoints();
        return points > 0 ? points : fallback;
    }
}
