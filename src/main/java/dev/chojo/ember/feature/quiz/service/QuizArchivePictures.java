/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.service;

import dev.chojo.ember.api.refusal.QuizRefusal;
import dev.chojo.ember.conf.file.elements.Api;
import dev.chojo.ember.feature.quiz.entity.CatalogTransfer.CatalogTransferQuestion;
import dev.chojo.ember.feature.quiz.entity.QuestionConfig;
import dev.chojo.ember.feature.quiz.entity.QuizQuestionType;
import dev.chojo.ember.feature.storage.entity.StorageCategory;
import dev.chojo.ember.feature.storage.service.StorageQuotaService;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * The pictures an imported question brings from a staged catalog archive.
 *
 * <p>A question of an archive names its main picture and its further pictures by their files in the
 * archive. Each further picture gets a new key here, and the question's config is renamed to those keys
 * before the question is created, so an imported question never shares a key with anything. A file the
 * staging does not hold, and every picture of an import without a staging, is left behind: the question
 * goes without it, and its config names nothing that does not exist.
 */
@Singleton
public class QuizArchivePictures {
    private final QuizImportStaging staging;
    private final QuizQuestionImageService imageService;
    private final QuizQuestionPictureService pictureService;
    private final StorageQuotaService quotaService;
    private final Api apiConfig;

    @Inject
    public QuizArchivePictures(
            QuizImportStaging staging,
            QuizQuestionImageService imageService,
            QuizQuestionPictureService pictureService,
            StorageQuotaService quotaService,
            Api apiConfig) {
        this.staging = staging;
        this.imageService = imageService;
        this.pictureService = pictureService;
        this.quotaService = quotaService;
        this.apiConfig = apiConfig;
    }

    /**
     * Finds the pictures of one question in the staging and renames its config to their new keys.
     *
     * @param stagingId the staging of the archive, null for a plain catalog file
     * @param stationId the importing station
     * @param type      the question's type
     * @param config    the question's config as the file has it
     * @param entry     the question in the file
     * @return the config to create the question with and the pictures to store once it exists
     */
    public Attached prepare(
            @Nullable UUID stagingId,
            int stationId,
            QuizQuestionType type,
            QuestionConfig config,
            CatalogTransferQuestion entry) {
        byte[] main = null;
        var further = new HashMap<UUID, byte[]>();
        var renamed = new HashMap<UUID, UUID>();
        if (stagingId != null) {
            String image = entry.image();
            if (image != null) {
                main = staging.read(stagingId, stationId, image).orElse(null);
            }
            for (var picture : entry.picturesOrNone()) {
                var data = staging.read(stagingId, stationId, picture.file());
                var oldKey = parseKey(picture.key());
                if (data.isEmpty() || oldKey == null) continue;
                UUID newKey = UUID.randomUUID();
                renamed.put(oldKey, newKey);
                further.put(newKey, data.get());
            }
        }
        return new Attached(QuizPictureKeys.rename(type, config, renamed), main, further);
    }

    /**
     * Stores the pictures of a question that now exists, each within the station's quota. Called inside
     * the import's transaction, so a picture over the quota or one that cannot be stored undoes the whole
     * import; files stored before that are left to the storage reconciliation.
     *
     * @param stationId  the importing station
     * @param questionId the created question
     * @param attached   what {@link #prepare} found for it
     */
    public void store(int stationId, int questionId, Attached attached) {
        int maxBytes = apiConfig.maxImageSizeBytes();
        try {
            byte[] main = attached.main();
            if (main != null) {
                quotaService.checkQuota(stationId, StorageCategory.IMAGE_QUIZ_QUESTION, main.length);
                imageService.store(stationId, questionId, main, maxBytes);
            }
            for (var entry : attached.further().entrySet()) {
                quotaService.checkQuota(
                        stationId, StorageCategory.IMAGE_QUIZ_QUESTION_PICTURE, entry.getValue().length);
                pictureService.add(stationId, questionId, entry.getKey(), entry.getValue(), maxBytes);
            }
        } catch (IOException | IllegalArgumentException e) {
            throw QuizRefusal.QUIZ_PICTURE_NOT_PROCESSED.raise();
        }
    }

    private static @Nullable UUID parseKey(String key) {
        try {
            return UUID.fromString(key);
        } catch (IllegalArgumentException | NullPointerException e) {
            return null;
        }
    }

    /**
     * The pictures of one imported question.
     *
     * @param config  the question's config, naming the new keys
     * @param main    the main picture, null when the question has none
     * @param further the further pictures by their new keys
     */
    public record Attached(QuestionConfig config, byte @Nullable [] main, Map<UUID, byte[]> further) {}
}
