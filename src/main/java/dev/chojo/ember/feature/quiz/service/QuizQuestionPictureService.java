/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.service;

import dev.chojo.ember.feature.media.entity.MediaContent;
import dev.chojo.ember.feature.media.image.ImageProfile;
import dev.chojo.ember.feature.media.service.ImageVariants;
import dev.chojo.ember.feature.quiz.entity.QuizQuestionPicture;
import dev.chojo.ember.feature.quiz.repository.QuizQuestionPictureRepository;
import dev.chojo.ember.feature.station.repository.StationRepository;
import dev.chojo.ember.feature.storage.entity.StorageCategory;
import dev.chojo.ember.feature.storage.entity.StorageScope;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * The pictures a quiz question carries besides its main one, row and file together. A picture is stored
 * under its key in the owning station's scope:
 * {@code station/<stationUid>/images/quiz-question-pictures/<pictureKey>/...}.
 *
 * <p>Deleting a question leaves its picture files to the storage reconciliation, as it does for the
 * question's main picture: the rows go with the question, and a file without a row is what the
 * reconciliation removes.
 */
@Singleton
public class QuizQuestionPictureService {
    private static final Logger log = LoggerFactory.getLogger(QuizQuestionPictureService.class);
    private static final ImageProfile PROFILE = ImageProfile.CONTENT;
    private static final StorageCategory CATEGORY = StorageCategory.IMAGE_QUIZ_QUESTION_PICTURE;

    private final QuizQuestionPictureRepository repository;
    private final ImageVariants images;
    private final StationRepository stationRepository;

    @Inject
    public QuizQuestionPictureService(
            QuizQuestionPictureRepository repository, ImageVariants images, StationRepository stationRepository) {
        this.repository = repository;
        this.images = images;
        this.stationRepository = stationRepository;
    }

    /**
     * Adds a picture to a question. The row is removed again when the file cannot be stored, so a
     * question never names a picture that has no file.
     *
     * @param stationId  the station owning the question
     * @param questionId the question
     * @param data       the picture as uploaded
     * @param maxBytes   the largest picture taken
     * @return the new picture
     * @throws IOException when the picture cannot be read as an image
     */
    public QuizQuestionPicture add(int stationId, int questionId, byte[] data, int maxBytes) throws IOException {
        return add(stationId, questionId, UUID.randomUUID(), data, maxBytes);
    }

    /**
     * Adds a picture to a question under a key chosen beforehand, which is how a copied question names
     * its pictures in its config before they exist.
     *
     * @param stationId  the station owning the question
     * @param questionId the question
     * @param key        the key the question's config names the picture by
     * @param data       the picture
     * @param maxBytes   the largest picture taken
     * @return the new picture
     * @throws IOException when the picture cannot be read as an image
     */
    public QuizQuestionPicture add(int stationId, int questionId, UUID key, byte[] data, int maxBytes)
            throws IOException {
        var picture = repository.create(questionId, key);
        try {
            images.store(PROFILE, scope(stationId), CATEGORY, picture.key().toString(), data, maxBytes);
        } catch (IOException | RuntimeException e) {
            repository.delete(picture.id());
            throw e;
        }
        log.info(
                "Stored quiz question picture {}: station {}, question {} ({} bytes)",
                picture.key(),
                stationId,
                questionId,
                data.length);
        return picture;
    }

    public Optional<QuizQuestionPicture> findInStation(UUID key, int stationId) {
        return repository.findInStation(key, stationId);
    }

    public List<QuizQuestionPicture> list(int questionId) {
        return repository.findByQuestion(questionId);
    }

    /**
     * The further pictures of every question of a catalog, by question.
     */
    public Map<Integer, List<QuizQuestionPicture>> listByCatalog(int catalogId) {
        return repository.findByCatalog(catalogId).stream()
                .collect(Collectors.groupingBy(QuizQuestionPicture::questionId));
    }

    /**
     * Reads the requested size of a picture, falling back to the original when that size is missing.
     */
    public Optional<MediaContent> read(int stationId, UUID key, int size) {
        return images.read(PROFILE, scope(stationId), CATEGORY, key.toString(), size);
    }

    /**
     * Removes a picture's row and then every variant of its file. A file left behind when the second
     * half fails is what the storage reconciliation removes; a row left without its file would not be.
     */
    public void delete(int stationId, QuizQuestionPicture picture) {
        repository.delete(picture.id());
        images.delete(scope(stationId), CATEGORY, picture.key().toString());
        log.info("Deleted quiz question picture {} of station {}", picture.key(), stationId);
    }

    private StorageScope.Station scope(int stationId) {
        UUID uid = stationRepository.requireUid(stationId);
        return new StorageScope.Station(stationId, uid);
    }
}
