/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.service;

import dev.chojo.ember.api.refusal.QuizRefusal;
import dev.chojo.ember.feature.media.entity.MediaContent;
import dev.chojo.ember.feature.quiz.entity.CreateQuestionCommand;
import dev.chojo.ember.feature.quiz.entity.QuizQuestion;
import dev.chojo.ember.feature.quiz.repository.QuizCatalogRepository;
import dev.chojo.ember.feature.quiz.repository.QuizTestRepository;
import dev.chojo.ember.feature.quiz.service.QuizArchivePictures.Attached;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Moves and copies questions between two catalogs of one station. A moved question keeps its id, so everything that
 * refers to it (frozen tests, attempts, reports, training, statistics) stays with it; a copy is a new question with
 * the same content and its own copies of the pictures, and nothing else.
 */
@Singleton
public class QuizQuestionMoveService {
    private static final Logger log = LoggerFactory.getLogger(QuizQuestionMoveService.class);
    /** Reads a stored picture at the size it was stored. */
    private static final int ORIGINAL = 0;

    private final QuizCatalogRepository catalogRepository;
    private final QuizTestRepository testRepository;
    private final QuizQuestionService questionService;
    private final QuizQuestionImageService imageService;
    private final QuizQuestionPictureService pictureService;
    private final QuizArchivePictures archivePictures;

    @Inject
    public QuizQuestionMoveService(
            QuizCatalogRepository catalogRepository,
            QuizTestRepository testRepository,
            QuizQuestionService questionService,
            QuizQuestionImageService imageService,
            QuizQuestionPictureService pictureService,
            QuizArchivePictures archivePictures) {
        this.catalogRepository = catalogRepository;
        this.testRepository = testRepository;
        this.questionService = questionService;
        this.imageService = imageService;
        this.pictureService = pictureService;
        this.archivePictures = archivePictures;
    }

    /**
     * Moves the given questions of the source catalog into the target. A question an active test draws from stays
     * where it is, since that test's pool would change underneath it; the result names those tests.
     *
     * @throws dev.chojo.ember.api.refusal.RefusalResponse when source and target are the same catalog
     */
    public MoveResult move(int sourceCatalogId, int targetCatalogId, List<Integer> questionIds) {
        requireAnotherCatalog(sourceCatalogId, targetCatalogId);
        var movable = new ArrayList<Integer>();
        var held = new ArrayList<HeldQuestion>();
        var testsByCategory = new HashMap<Optional<Integer>, List<String>>();
        for (var question : chosen(sourceCatalogId, questionIds)) {
            var tests = testsByCategory.computeIfAbsent(
                    Optional.ofNullable(question.categoryId()),
                    category -> testRepository.activeTestsDrawing(sourceCatalogId, category.orElse(null)));
            if (tests.isEmpty()) movable.add(question.id());
            else held.add(new HeldQuestion(question.id(), question.title(), tests));
        }
        int moved = catalogRepository.moveQuestions(sourceCatalogId, targetCatalogId, movable);
        log.info("Moved {} quiz questions from catalog {} to {}", moved, sourceCatalogId, targetCatalogId);
        return new MoveResult(moved, held);
    }

    /**
     * Copies the given questions of the source catalog into the target, with their content, explanation, difficulty,
     * source and pictures.
     *
     * @return how many questions were copied
     * @throws dev.chojo.ember.api.refusal.RefusalResponse when source and target are the same catalog, or a picture
     *                                                     does not fit the station's storage
     */
    public int copy(int stationId, int sourceCatalogId, int targetCatalogId, List<Integer> questionIds) {
        requireAnotherCatalog(sourceCatalogId, targetCatalogId);
        var questions = chosen(sourceCatalogId, questionIds);
        for (var question : questions) copyOne(stationId, question, targetCatalogId);
        log.info("Copied {} quiz questions from catalog {} to {}", questions.size(), sourceCatalogId, targetCatalogId);
        return questions.size();
    }

    /**
     * Copies one question with its pictures. When the pictures cannot be stored, the copy is taken away again, so no
     * question is left naming pictures it does not have; files stored before the failure are left to the storage
     * reconciliation.
     */
    private void copyOne(int stationId, QuizQuestion question, int targetCatalogId) {
        byte[] main = imageService
                .read(stationId, question.id(), ORIGINAL)
                .map(MediaContent::data)
                .orElse(null);
        var renamed = new HashMap<UUID, UUID>();
        var further = new HashMap<UUID, byte[]>();
        for (var picture : pictureService.list(question.id())) {
            var data = pictureService.read(stationId, picture.key(), ORIGINAL);
            if (data.isEmpty()) continue;
            UUID copyKey = UUID.randomUUID();
            renamed.put(picture.key(), copyKey);
            further.put(copyKey, data.get().data());
        }
        var copy = questionService.createQuestion(
                CreateQuestionCommand.builder(targetCatalogId, question.quizQuestionType(), question.title())
                        .category(question.categoryId())
                        .description(question.description())
                        .imageUrl(main != null ? question.imageUrl() : null)
                        .points(question.points())
                        .autoPoints(question.autoPoints())
                        .config(QuizPictureKeys.rename(question.quizQuestionType(), question.config(), renamed))
                        .position(question.position())
                        .source(question.source())
                        .difficulty(question.difficulty())
                        .explanation(question.explanation())
                        .build());
        try {
            archivePictures.store(stationId, copy.id(), new Attached(copy.config(), main, further));
        } catch (RuntimeException e) {
            questionService.deleteQuestion(copy.id());
            throw e;
        }
    }

    private List<QuizQuestion> chosen(int catalogId, List<Integer> questionIds) {
        var wanted = new HashSet<>(questionIds);
        return questionService.findQuestions(catalogId).stream()
                .filter(question -> wanted.contains(question.id()))
                .toList();
    }

    private static void requireAnotherCatalog(int sourceCatalogId, int targetCatalogId) {
        if (sourceCatalogId == targetCatalogId) throw QuizRefusal.QUIZ_QUESTIONS_SAME_CATALOG.raise();
    }

    /**
     * @param moved how many questions moved
     * @param held  the questions that stayed because an active test draws from them
     */
    public record MoveResult(int moved, List<HeldQuestion> held) {}

    /**
     * @param questionId the question that stayed
     * @param title      its text
     * @param tests      the active tests drawing from it
     */
    public record HeldQuestion(int questionId, String title, List<String> tests) {}
}
