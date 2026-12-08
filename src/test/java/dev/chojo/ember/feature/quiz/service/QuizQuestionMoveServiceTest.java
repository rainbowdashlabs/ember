/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.service;

import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.feature.media.entity.MediaContent;
import dev.chojo.ember.feature.quiz.entity.CreateQuestionCommand;
import dev.chojo.ember.feature.quiz.entity.QuestionConfig;
import dev.chojo.ember.feature.quiz.entity.QuizQuestion;
import dev.chojo.ember.feature.quiz.entity.QuizQuestionPicture;
import dev.chojo.ember.feature.quiz.entity.QuizQuestionSource;
import dev.chojo.ember.feature.quiz.entity.QuizQuestionType;
import dev.chojo.ember.feature.quiz.repository.QuizCatalogRepository;
import dev.chojo.ember.feature.quiz.repository.QuizTestRepository;
import dev.chojo.ember.feature.quiz.service.QuizArchivePictures.Attached;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** Moving keeps questions an active test draws from in place; copying takes the content and the pictures along. */
class QuizQuestionMoveServiceTest {
    private static final int STATION = 3;
    private static final int SOURCE = 10;
    private static final int TARGET = 11;

    private final QuizCatalogRepository catalogs = mock(QuizCatalogRepository.class);
    private final QuizTestRepository tests = mock(QuizTestRepository.class);
    private final QuizQuestionService questions = mock(QuizQuestionService.class);
    private final QuizQuestionImageService images = mock(QuizQuestionImageService.class);
    private final QuizQuestionPictureService pictures = mock(QuizQuestionPictureService.class);
    private final QuizArchivePictures archive = mock(QuizArchivePictures.class);
    private final QuizQuestionMoveService service =
            new QuizQuestionMoveService(catalogs, tests, questions, images, pictures, archive);

    private static QuizQuestion question(int id, Integer category, QuestionConfig config) {
        return new QuizQuestion(
                id,
                SOURCE,
                category,
                QuizQuestionType.TRUE_FALSE,
                "Frage " + id,
                "Hinweis",
                null,
                2,
                false,
                config,
                id,
                Instant.EPOCH,
                Instant.EPOCH,
                QuizQuestionSource.AI_GENERATED_VERIFIED,
                6,
                "Weil.");
    }

    @Test
    void aQuestionAnActiveTestDrawsFromStaysAndIsNamed() {
        when(questions.findQuestions(SOURCE))
                .thenReturn(List.of(
                        question(1, 4, new QuestionConfig.TrueFalse(true)),
                        question(2, 5, new QuestionConfig.TrueFalse(true)),
                        question(3, null, new QuestionConfig.TrueFalse(true))));
        when(tests.activeTestsDrawing(SOURCE, 4)).thenReturn(List.of("Grundtest"));
        when(tests.activeTestsDrawing(SOURCE, 5)).thenReturn(List.of());
        when(tests.activeTestsDrawing(SOURCE, null)).thenReturn(List.of());
        when(catalogs.moveQuestions(SOURCE, TARGET, List.of(2))).thenReturn(1);

        var result = service.move(SOURCE, TARGET, List.of(1, 2, 404));

        assertEquals(1, result.moved());
        assertEquals(
                List.of(new QuizQuestionMoveService.HeldQuestion(1, "Frage 1", List.of("Grundtest"))), result.held());
        verify(catalogs).moveQuestions(SOURCE, TARGET, List.of(2));
    }

    @Test
    void aCopyTakesTheContentAndItsOwnPictures() {
        UUID key = UUID.randomUUID();
        var match = new QuestionConfig.TrueFalse(true);
        when(questions.findQuestions(SOURCE)).thenReturn(List.of(question(1, 4, match)));
        when(images.read(STATION, 1, 0)).thenReturn(Optional.of(new MediaContent(new byte[] {1}, "image/png")));
        when(pictures.list(1)).thenReturn(List.of(new QuizQuestionPicture(8, 1, key, Instant.EPOCH)));
        when(pictures.read(STATION, key, 0)).thenReturn(Optional.of(new MediaContent(new byte[] {2}, "image/png")));
        when(questions.createQuestion(any()))
                .thenAnswer(call -> question(
                        99, 4, call.<CreateQuestionCommand>getArgument(0).config()));

        assertEquals(1, service.copy(STATION, SOURCE, TARGET, List.of(1)));

        var command = ArgumentCaptor.forClass(CreateQuestionCommand.class);
        verify(questions).createQuestion(command.capture());
        assertEquals(TARGET, command.getValue().catalogId());
        assertEquals("Weil.", command.getValue().explanation());
        assertEquals(6, command.getValue().difficulty());
        assertEquals(
                QuizQuestionSource.AI_GENERATED_VERIFIED, command.getValue().source());
        var attached = ArgumentCaptor.forClass(Attached.class);
        verify(archive).store(eq(STATION), eq(99), attached.capture());
        assertArrayEquals(new byte[] {1}, attached.getValue().main());
        assertEquals(1, attached.getValue().further().size());
        assertFalse(attached.getValue().further().containsKey(key));
    }

    @Test
    void aCopyWhosePicturesCannotBeStoredIsTakenAwayAgain() {
        when(questions.findQuestions(SOURCE)).thenReturn(List.of(question(1, 4, new QuestionConfig.TrueFalse(true))));
        when(images.read(STATION, 1, 0)).thenReturn(Optional.of(new MediaContent(new byte[] {1}, "image/png")));
        when(questions.createQuestion(any())).thenReturn(question(99, 4, new QuestionConfig.TrueFalse(true)));
        doThrow(new IllegalStateException("quota")).when(archive).store(eq(STATION), eq(99), any());

        assertThrows(IllegalStateException.class, () -> service.copy(STATION, SOURCE, TARGET, List.of(1)));

        verify(questions).deleteQuestion(99);
    }

    @Test
    void theSameCatalogIsRefused() {
        assertThrows(RefusalResponse.class, () -> service.move(SOURCE, SOURCE, List.of(1)));
        assertThrows(RefusalResponse.class, () -> service.copy(STATION, SOURCE, SOURCE, List.of(1)));
        verifyNoInteractions(catalogs, questions);
        verify(tests, never()).activeTestsDrawing(anyInt(), any());
    }
}
