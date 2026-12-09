/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.service;

import dev.chojo.ember.api.refusal.QuizRefusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.feature.quiz.entity.AiDifficulty;
import dev.chojo.ember.feature.quiz.entity.CreateQuestionCommand;
import dev.chojo.ember.feature.quiz.entity.QuestionConfig;
import dev.chojo.ember.feature.quiz.entity.QuizQuestion;
import dev.chojo.ember.feature.quiz.entity.QuizQuestionPicture;
import dev.chojo.ember.feature.quiz.entity.QuizQuestionSource;
import dev.chojo.ember.feature.quiz.entity.QuizQuestionType;
import dev.chojo.ember.feature.quiz.repository.QuizCatalogRepository;
import dev.chojo.ember.feature.quiz.repository.QuizQuestionPictureRepository;
import dev.chojo.ember.util.Json;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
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
     * automatic points, or the type is graded part by part, the point value is derived from the config instead of the
     * value the command carries.
     */
    public QuizQuestion createQuestion(CreateQuestionCommand given) {
        var command = withGapText(given);
        requireFittingConfig(command.config());
        String configStr = serializeConfig(command.config());
        boolean autoPoints = command.autoPoints() || command.questionType().scoresByParts();
        double effectivePoints = autoPoints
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
                autoPoints,
                configStr,
                command.position(),
                command.source(),
                AiDifficulty.checked(command.difficulty()),
                command.explanation().strip());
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
            String givenTitle,
            String description,
            @Nullable String imageUrl,
            double points,
            boolean autoPoints,
            String givenConfig,
            int position) {
        double effectivePoints = points;
        var stored = catalogRepository.findQuestionById(id);
        boolean gapText = givenConfig != null
                && stored.isPresent()
                && stored.get().quizQuestionType() == QuizQuestionType.FILL_IN_THE_BLANK;
        String config = gapText ? keptGapConfig(givenConfig, givenTitle) : givenConfig;
        String title = gapText
                ? QuizGapText.titleIn(
                        catalogRepository.findLanguage(stored.get().catalogId()))
                : givenTitle;
        if (config != null) stored.ifPresent(question -> requireFittingConfig(id, question.quizQuestionType(), config));
        boolean auto = autoPoints
                || stored.map(question -> question.quizQuestionType().scoresByParts())
                        .orElse(false);
        if (auto && config != null && stored.isPresent()) {
            effectivePoints = calculateAutoPoints(stored.get().quizQuestionType(), config, points);
        }
        boolean updated = catalogRepository.updateQuestion(
                id, categoryId, title, description, imageUrl, effectivePoints, auto, config, position);
        if (updated) {
            log.info("Updated quiz question {}", id);
        } else {
            log.warn("Update for quiz question {} affected zero rows", id);
        }
        return updated;
    }

    /**
     * Sets where a stored question comes from, as a person editing it may: an AI question between checked
     * and unchecked. A source the question already has changes nothing.
     *
     * @throws RefusalResponse when a person's question would become an AI question or the other way round
     */
    public void updateSource(int id, QuizQuestionSource target) {
        var stored = catalogRepository.findQuestionById(id);
        if (stored.isEmpty() || stored.get().source() == target) return;
        if (!stored.get().source().mayBecome(target)) throw QuizRefusal.QUIZ_QUESTION_SOURCE_FIXED.raise();
        catalogRepository.updateSource(id, target);
    }

    /**
     * Refuses a source a person may not give a stored question, without changing anything, so an edit can be
     * checked before any part of it is written.
     *
     * @throws RefusalResponse when a person's question would become an AI question or the other way round
     */
    public void requireSourceChange(int id, QuizQuestionSource target) {
        var stored = catalogRepository.findQuestionById(id);
        if (stored.isPresent() && !stored.get().source().mayBecome(target)) {
            throw QuizRefusal.QUIZ_QUESTION_SOURCE_FIXED.raise();
        }
    }

    /**
     * Gives a stored question another type, with the title and config written for that type. A gap question gets
     * its fixed title and the answers taken from its text. A question a test, an attempt or a printed sheet holds
     * keeps its type, and a config that does not fit the new type is refused; both before anything is written. The
     * question no longer shows its main picture, while every picture file stays in place.
     *
     * @return the question as it is stored afterwards, empty when there is none
     * @throws RefusalResponse when the question is in use or the config does not fit the new type
     */
    public Optional<QuizQuestion> changeType(int id, QuizQuestionType type, String givenTitle, String givenConfig) {
        var stored = catalogRepository.findQuestionById(id);
        if (stored.isEmpty()) return Optional.empty();
        if (catalogRepository.isQuestionInUse(id)) throw QuizRefusal.QUIZ_QUESTION_IN_USE.raise();
        boolean gapText = type == QuizQuestionType.FILL_IN_THE_BLANK;
        String config = gapText ? keptGapConfig(givenConfig, givenTitle) : givenConfig;
        String title = gapText
                ? QuizGapText.titleIn(
                        catalogRepository.findLanguage(stored.get().catalogId()))
                : givenTitle;
        requireFittingConfig(id, type, config);
        if (!QuizConfigFit.fits(config, type)) throw QuizRefusal.QUIZ_QUESTION_TYPE_DOES_NOT_FIT.raise();
        catalogRepository.changeType(id, type, title, config);
        log.info("Changed quiz question {} from {} to {}", id, stored.get().quizQuestionType(), type);
        return catalogRepository.findQuestionById(id);
    }

    /**
     * Whether a test's question set, an attempt or a printed sheet holds the question, so it keeps its type.
     */
    public boolean isInUse(int id) {
        return catalogRepository.isQuestionInUse(id);
    }

    /**
     * The language a catalog's station writes in, which the AI prompts and the fixed title of a gap question follow.
     */
    public String languageOf(int catalogId) {
        return catalogRepository.findLanguage(catalogId);
    }

    /**
     * Sets the source an edit of a stored question asks for, once the edit itself is saved. Answers an AI wrote
     * make it an unchecked AI question whatever the edit names; otherwise a named source is set as a person may,
     * and none keeps what is stored.
     *
     * @param id            the question
     * @param source        the source the edit names, or null
     * @param rewrittenByAi whether an AI wrote the answers of the edit
     */
    public void applyEditedSource(int id, @Nullable QuizQuestionSource source, boolean rewrittenByAi) {
        if (rewrittenByAi) markRewrittenByAi(id);
        else if (source != null) updateSource(id, source);
    }

    /**
     * Records that an AI rewrote a question, whatever it was before: it becomes an unchecked AI question.
     */
    public void markRewrittenByAi(int id) {
        catalogRepository.updateSource(id, QuizQuestionSource.AI_GENERATED);
    }

    /**
     * Takes an answer a person found right into what a question accepts: a free answer's sample answers, an
     * enumeration's accepted answers, or a further variant of one gap of a gap text. What the question asks stays, so
     * its points and statistics stay as they are; an enumeration that expected every answer keeps expecting as many
     * as before, so the new answer is an alternative. An answer the question already accepts changes nothing. A word
     * taken into a gap leaves the wrong words of the gap text.
     *
     * @param gapIndex the gap the answer belongs to, for a gap text only
     * @throws dev.chojo.ember.api.refusal.RefusalResponse when the question takes no answers this way: another type,
     *                                                     an enumeration counted in order, a gap that does not exist
     *                                                     or a word that cannot stand in a gap
     */
    public void takeIntoSolution(QuizQuestion question, String answer, @Nullable Integer gapIndex) {
        String added = answer.strip();
        if (added.isEmpty()) return;
        String config =
                switch (question.config()) {
                    case QuestionConfig.FreeAnswer free -> {
                        var answers = new ArrayList<>(Objects.requireNonNullElse(free.answers(), List.<String>of()));
                        if (holds(answers, added)) yield null;
                        answers.add(added);
                        yield serializeConfig(free.withAnswers(answers));
                    }
                    case QuestionConfig.Enumeration enumeration -> {
                        if (enumeration.orderedRequired()) throw QuizRefusal.QUIZ_SAMPLE_ANSWER_NOT_TAKEN.raise();
                        var answers =
                                new ArrayList<>(Objects.requireNonNullElse(enumeration.answers(), List.<String>of()));
                        if (holds(answers, added)) yield null;
                        int expected = enumeration.requiredCount() > 0 ? enumeration.requiredCount() : answers.size();
                        answers.add(added);
                        yield serializeConfig(new QuestionConfig.Enumeration(
                                answers,
                                expected,
                                enumeration.orderedRequired(),
                                enumeration.pointsPerCorrect(),
                                enumeration.orderPoints()));
                    }
                    case QuestionConfig.FillInTheBlank fill -> {
                        if (gapIndex == null) throw QuizRefusal.QUIZ_SAMPLE_ANSWER_NOT_TAKEN.raise();
                        var kept = QuizGapText.normalized(fill, question.title());
                        String text = QuizGapText.withVariant(kept.text(), gapIndex, added);
                        if (text == null) throw QuizRefusal.QUIZ_SAMPLE_ANSWER_NOT_TAKEN.raise();
                        if (text.equals(fill.text())) yield null;
                        var distractors = Objects.requireNonNullElse(kept.distractors(), List.<String>of()).stream()
                                .filter(word -> !word.strip().equalsIgnoreCase(added))
                                .toList();
                        yield serializeConfig(QuizGapText.normalized(
                                new QuestionConfig.FillInTheBlank(
                                        text, kept.answers(), distractors, kept.pointsPerCorrect()),
                                question.title()));
                    }
                    default -> throw QuizRefusal.QUIZ_SAMPLE_ANSWER_NOT_TAKEN.raise();
                };
        if (config != null) catalogRepository.setQuestionConfig(question.id(), config);
    }

    private static boolean holds(List<String> answers, String added) {
        return answers.stream().anyMatch(known -> known.strip().equalsIgnoreCase(added));
    }

    /** Records that the main picture of a question changed, so its statistics start again. */
    public void markContentChanged(int questionId) {
        catalogRepository.markContentChanged(questionId);
    }

    /** Sets why the answer of a question is right, shown once it is answered; empty for none. */
    public void setExplanation(int questionId, String explanation) {
        catalogRepository.setQuestionExplanation(questionId, explanation.strip());
    }

    /**
     * Sets how hard a question is, as an AI rated it or a person set it.
     *
     * @param difficulty 1 to 10, or {@code null} for not rated
     * @throws dev.chojo.ember.api.refusal.RefusalResponse when the level lies outside the scale
     */
    public void setDifficulty(int questionId, @Nullable Integer difficulty) {
        catalogRepository.setQuestionDifficulty(questionId, AiDifficulty.checked(difficulty));
    }

    /**
     * Marks the unchecked AI questions among the given ones of a catalog as checked.
     *
     * @return how many questions were marked
     */
    public int verifyQuestions(int catalogId, List<Integer> questionIds) {
        int verified = catalogRepository.verifyQuestions(catalogId, questionIds);
        log.info("Marked {} AI questions of catalog {} as checked", verified, catalogId);
        return verified;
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
     * The stored config of a gap question: its text in brackets and its answers taken from that text.
     */
    private String keptGapConfig(String config, String title) {
        var fill = QuizQuestionType.FILL_IN_THE_BLANK.readConfig(config).orElse(null)
                        instanceof QuestionConfig.FillInTheBlank given
                ? given
                : new QuestionConfig.FillInTheBlank(null, null, null, 0);
        return serializeConfig(QuizGapText.normalized(fill, title));
    }

    /**
     * A command for a gap question with its text in brackets, its answers taken from that text, and the
     * fixed title in the station's language. Any other command is handed back as it is.
     */
    private CreateQuestionCommand withGapText(CreateQuestionCommand command) {
        if (!(command.config() instanceof QuestionConfig.FillInTheBlank fill)) return command;
        return new CreateQuestionCommand(
                command.catalogId(),
                command.categoryId(),
                command.questionType(),
                QuizGapText.titleIn(catalogRepository.findLanguage(command.catalogId())),
                command.description(),
                command.imageUrl(),
                command.points(),
                command.autoPoints(),
                QuizGapText.normalized(fill, command.title()),
                command.position(),
                command.source(),
                command.difficulty(),
                command.explanation());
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
