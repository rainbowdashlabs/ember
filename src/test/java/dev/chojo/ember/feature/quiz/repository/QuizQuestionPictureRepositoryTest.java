/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.repository;

import dev.chojo.ember.feature.quiz.entity.CatalogMetadata;
import dev.chojo.ember.feature.quiz.entity.QuizQuestionPicture;
import dev.chojo.ember.feature.quiz.entity.QuizQuestionType;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The pictures of a question besides its main one: listed in the order they were added, found by key
 * only through their own station, removed one by one, and gone with their question.
 */
class QuizQuestionPictureRepositoryTest extends RepositoryTestBase {
    private static Station station;
    private static int catalogId;

    @BeforeAll
    static void setup() {
        station = stationRepo.create("QuizPictureRepoStation");
        catalogId = quizCatalogRepo
                .create(station.id(), "PictureRepoCatalog", "", true, CatalogMetadata.none(), null)
                .id();
    }

    @AfterAll
    static void cleanup() {
        stationRepo.delete(station.id());
    }

    private static int question() {
        return quizCatalogRepo
                .createQuestion(
                        catalogId,
                        null,
                        QuizQuestionType.TRUE_FALSE,
                        "Is the hydrant red?",
                        "",
                        null,
                        1.0,
                        false,
                        "{\"correctAnswer\":true}",
                        0)
                .id();
    }

    @Test
    void picturesAreListedInTheOrderTheyWereAddedAndRemovedOneByOne() {
        int questionId = question();
        var first = quizQuestionPictureRepo.create(questionId, UUID.randomUUID());
        var second = quizQuestionPictureRepo.create(questionId, UUID.randomUUID());

        assertEquals(
                List.of(first.id(), second.id()),
                quizQuestionPictureRepo.findByQuestion(questionId).stream()
                        .map(QuizQuestionPicture::id)
                        .toList());
        assertEquals(
                first,
                quizQuestionPictureRepo.findInStation(first.key(), station.id()).orElseThrow());
        assertNotEquals(first.key(), second.key());

        assertTrue(quizQuestionPictureRepo.delete(first.id()));

        assertEquals(
                List.of(second.id()),
                quizQuestionPictureRepo.findByQuestion(questionId).stream()
                        .map(QuizQuestionPicture::id)
                        .toList());
    }

    @Test
    void aKeyIsNotFoundThroughAnotherStation() {
        var picture = quizQuestionPictureRepo.create(question(), UUID.randomUUID());
        var other = stationRepo.create("QuizPictureRepoOtherStation");
        try {
            assertTrue(quizQuestionPictureRepo
                    .findInStation(picture.key(), other.id())
                    .isEmpty());
        } finally {
            stationRepo.delete(other.id());
        }
    }

    @Test
    void picturesGoWithTheirQuestion() {
        int questionId = question();
        var picture = quizQuestionPictureRepo.create(questionId, UUID.randomUUID());

        quizCatalogRepo.deleteQuestion(questionId);

        assertTrue(quizQuestionPictureRepo
                .findInStation(picture.key(), station.id())
                .isEmpty());
    }
}
