/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.service;

import dev.chojo.ember.feature.media.MediaLayoutFixtures;
import dev.chojo.ember.feature.media.service.ImageVariants;
import dev.chojo.ember.feature.quiz.entity.QuizQuestionPicture;
import dev.chojo.ember.feature.quiz.repository.QuizQuestionPictureRepository;
import dev.chojo.ember.feature.station.repository.StationRepository;
import dev.chojo.ember.feature.storage.backend.StorageBackendResolver;
import dev.chojo.ember.feature.storage.backend.local.LocalStorageBackend;
import dev.chojo.ember.feature.storage.service.StorageService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mockito;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The pictures of a question besides its main one: stored under their key, read and removed with
 * their row, and never left as a row without a file.
 */
class QuizQuestionPictureServiceTest {
    private static final int STATION_ID = 1;
    private static final int QUESTION_ID = 12;
    private static final int PICTURE_ID = 40;
    private static final UUID PICTURE_KEY = UUID.fromString("00000000-0000-0000-0000-0000000000b1");

    @TempDir
    Path root;

    private QuizQuestionPictureRepository repository;
    private QuizQuestionPictureService pictures;

    @BeforeEach
    void setUp() {
        var backend = new LocalStorageBackend(root);
        var stations = Mockito.mock(StationRepository.class);
        when(stations.requireUid(STATION_ID)).thenReturn(MediaLayoutFixtures.STATION_UID);
        repository = Mockito.mock(QuizQuestionPictureRepository.class);
        when(repository.create(eq(QUESTION_ID), any(UUID.class)))
                .thenReturn(new QuizQuestionPicture(PICTURE_ID, QUESTION_ID, PICTURE_KEY, Instant.EPOCH));
        pictures = new QuizQuestionPictureService(
                repository,
                new ImageVariants(new StorageService(new StorageBackendResolver(backend), backend)),
                stations);
    }

    @Test
    void aPictureIsStoredUnderItsKeyAndRemovedWithItsRow() throws IOException {
        var picture = pictures.add(STATION_ID, QUESTION_ID, MediaLayoutFixtures.picture("picture.webp"), 0);

        Path folder = root.resolve(
                "station/" + MediaLayoutFixtures.STATION_UID + "/images/quiz-question-pictures/" + PICTURE_KEY);
        assertTrue(Files.isDirectory(folder));
        assertTrue(pictures.read(STATION_ID, PICTURE_KEY, 0).isPresent());

        pictures.delete(STATION_ID, picture);

        assertFalse(pictures.read(STATION_ID, PICTURE_KEY, 0).isPresent());
        verify(repository).delete(PICTURE_ID);
    }

    @Test
    void aPictureThatCannotBeStoredLeavesNoRowBehind() {
        byte[] notAPicture = "not a picture".getBytes();

        assertThrows(Exception.class, () -> pictures.add(STATION_ID, QUESTION_ID, notAPicture, 0));

        verify(repository).delete(PICTURE_ID);
    }
}
