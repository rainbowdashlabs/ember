/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.service;

import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.feature.quiz.entity.CatalogMetadata;
import dev.chojo.ember.feature.quiz.entity.QuestionConfig;
import dev.chojo.ember.feature.quiz.entity.QuizCatalog;
import dev.chojo.ember.feature.quiz.entity.QuizQuestion;
import dev.chojo.ember.feature.quiz.entity.QuizQuestionSource;
import dev.chojo.ember.feature.quiz.entity.QuizQuestionType;
import dev.chojo.ember.feature.quiz.entity.TrainingOutcome;
import dev.chojo.ember.feature.quiz.entity.TrainingProgress;
import dev.chojo.ember.feature.quiz.repository.QuizTrainingRepository;
import dev.chojo.ember.feature.quiz.service.QuizTrainingService.TrainingAnswerRequest;
import dev.chojo.ember.feature.quiz.service.QuizTrainingService.TrainingFilter;
import dev.chojo.ember.feature.quiz.service.QuizTrainingService.TrainingMode;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Training grades every answer on the server and moves the question through the member's boxes; a free answer
 * counts by the member's own word; the questions come in the order the chosen way of training asks for.
 */
class QuizTrainingServiceTest {
    private static final int STATION = 4;
    private static final int MEMBER = 12;
    private static final int CATALOG = 30;

    private final QuizCatalogService catalogs = mock(QuizCatalogService.class);
    private final QuizQuestionService questions = mock(QuizQuestionService.class);
    private final QuizAnswerGrader grader = new QuizAnswerGrader();
    private final QuizTrainingRepository progress = mock(QuizTrainingRepository.class);
    private final QuizTrainingService service = new QuizTrainingService(catalogs, questions, grader, progress);

    @BeforeEach
    void stationTrainsOnTheCatalog() {
        when(catalogs.findCatalog(CATALOG))
                .thenReturn(Optional.of(new QuizCatalog(
                        CATALOG,
                        STATION,
                        "Grundwissen",
                        "",
                        true,
                        false,
                        CatalogMetadata.none(),
                        null,
                        Instant.EPOCH,
                        Instant.EPOCH)));
    }

    private static QuizQuestion question(int id, QuizQuestionType type, double points) {
        return new QuizQuestion(
                id,
                CATALOG,
                null,
                type,
                "Frage " + id,
                "",
                null,
                points,
                true,
                new QuestionConfig.FreeAnswer(List.of("x"), 1, 1),
                id,
                Instant.EPOCH,
                Instant.EPOCH,
                QuizQuestionSource.HUMAN,
                null);
    }

    private static QuizQuestion choice(int id) {
        return new QuizQuestion(
                id,
                CATALOG,
                null,
                QuizQuestionType.MULTIPLE_CHOICE,
                "Was löscht?",
                "",
                null,
                2,
                true,
                new QuestionConfig.MultipleChoice(
                        List.of(
                                new QuestionConfig.MultipleChoice.ChoiceOption("Wasser", true),
                                new QuestionConfig.MultipleChoice.ChoiceOption("Schaum", true),
                                new QuestionConfig.MultipleChoice.ChoiceOption("Öl", false)),
                        1),
                id,
                Instant.EPOCH,
                Instant.EPOCH,
                QuizQuestionSource.HUMAN,
                null);
    }

    @Test
    void aRightAnswerClimbsABoxAndAPartlyRightOneStays() {
        when(questions.findQuestion(7)).thenReturn(Optional.of(choice(7)));

        var right = service.answer(STATION, MEMBER, 7, new TrainingAnswerRequest("{\"selected\":[0,1]}", null));
        assertEquals(TrainingOutcome.RIGHT, right.outcome());
        assertEquals(1, right.boxBefore());
        assertEquals(2, right.boxAfter());
        assertEquals(3, right.waitDays());

        var saved = ArgumentCaptor.forClass(TrainingProgress.class);
        verify(progress).save(saved.capture());
        when(progress.find(MEMBER, 7)).thenReturn(Optional.of(saved.getValue()));

        var partly = service.answer(STATION, MEMBER, 7, new TrainingAnswerRequest("{\"selected\":[0]}", null));
        assertEquals(TrainingOutcome.PARTLY, partly.outcome());
        assertEquals(2, partly.boxAfter());
    }

    @Test
    void aFreeAnswerCountsByTheMembersOwnWordAndNeedsIt() {
        when(questions.findQuestion(8)).thenReturn(Optional.of(question(8, QuizQuestionType.FREE_ANSWER, 1)));

        assertThrows(
                RefusalResponse.class, () -> service.answer(STATION, MEMBER, 8, new TrainingAnswerRequest(null, null)));
        verify(progress, never()).save(any());

        assertEquals(
                TrainingOutcome.RIGHT,
                service.answer(STATION, MEMBER, 8, new TrainingAnswerRequest(null, true))
                        .outcome());
        assertEquals(
                TrainingOutcome.WRONG,
                service.answer(STATION, MEMBER, 8, new TrainingAnswerRequest(null, false))
                        .outcome());
    }

    @Test
    void aQuestionTheGraderCannotReadMovesNoBoxAndIgnoresTheWord() {
        var broken = new QuizQuestion(
                9,
                CATALOG,
                null,
                QuizQuestionType.ENUMERATION,
                "Nenne",
                "",
                null,
                1,
                true,
                new QuestionConfig.Enumeration(null, 0, false, 1),
                9,
                Instant.EPOCH,
                Instant.EPOCH,
                QuizQuestionSource.HUMAN,
                null);
        when(questions.findQuestion(9)).thenReturn(Optional.of(broken));

        var verdict = service.answer(STATION, MEMBER, 9, new TrainingAnswerRequest("{\"items\":[\"x\"]}", true));

        assertEquals(verdict.boxBefore(), verdict.boxAfter());
        verify(progress, never()).save(any());
    }

    @Test
    void aLiveAnswerMovesTheQuestionThroughTheBoxesLikeATrainingAnswer() {
        when(progress.find(MEMBER, 7)).thenReturn(Optional.empty());
        var saved = ArgumentCaptor.forClass(TrainingProgress.class);

        service.takeLiveAnswer(MEMBER, 7, 1);
        service.takeLiveAnswer(MEMBER, 8, 0);

        verify(progress, times(2)).save(saved.capture());
        assertEquals(
                TrainingProgress.FIRST_BOX + 1, saved.getAllValues().getFirst().box());
        assertEquals(1, saved.getAllValues().getFirst().rightCount());
        assertEquals(1, saved.getAllValues().get(1).wrongCount());
    }

    @Test
    void anUnknownQuestionIsRefused() {
        assertThrows(
                RefusalResponse.class,
                () -> service.answer(STATION, MEMBER, 404, new TrainingAnswerRequest(null, true)));
    }

    @Test
    void anotherStationsOrAClosedCatalogIsRefused() {
        when(catalogs.findCatalog(31))
                .thenReturn(Optional.of(new QuizCatalog(
                        31,
                        STATION,
                        "Prüfung",
                        "",
                        false,
                        false,
                        CatalogMetadata.none(),
                        null,
                        Instant.EPOCH,
                        Instant.EPOCH)));
        when(catalogs.findCatalog(32))
                .thenReturn(Optional.of(new QuizCatalog(
                        32,
                        STATION + 1,
                        "Fremd",
                        "",
                        true,
                        false,
                        CatalogMetadata.none(),
                        null,
                        Instant.EPOCH,
                        Instant.EPOCH)));

        assertThrows(
                RefusalResponse.class,
                () -> service.questions(STATION, MEMBER, 31, TrainingMode.ALL, TrainingFilter.NONE));
        assertThrows(
                RefusalResponse.class,
                () -> service.questions(STATION, MEMBER, 32, TrainingMode.ALL, TrainingFilter.NONE));
    }

    private static QuizQuestion filed(int id, @Nullable Integer category, @Nullable Integer difficulty) {
        var plain = question(id, QuizQuestionType.TRUE_FALSE, 1);
        return new QuizQuestion(
                id,
                CATALOG,
                category,
                plain.quizQuestionType(),
                plain.title(),
                "",
                null,
                1,
                true,
                plain.config(),
                id,
                Instant.EPOCH,
                Instant.EPOCH,
                QuizQuestionSource.HUMAN,
                difficulty);
    }

    @Test
    void theFilterKeepsTheChosenCategoriesAndLevels() {
        when(questions.findQuestions(CATALOG))
                .thenReturn(List.of(
                        filed(1, 10, 3), filed(2, 10, 8), filed(3, 11, 3), filed(4, 10, null), filed(5, null, 3)));
        when(progress.findInCatalog(MEMBER, CATALOG)).thenReturn(List.of());

        var filter = new TrainingFilter(Set.of(10), 1, 5, false);
        assertEquals(
                Set.of(1, 4), Set.copyOf(ids(service.questions(STATION, MEMBER, CATALOG, TrainingMode.ALL, filter))));

        var rated = new TrainingFilter(Set.of(10), 1, 5, true);
        assertEquals(List.of(1), ids(service.questions(STATION, MEMBER, CATALOG, TrainingMode.ALL, rated)));
    }

    @Test
    void dueQuestionsComeFirstUnseenOnesAmongThemAndWeakOnesAreThoseOfTheFirstBoxes() {
        var due = question(1, QuizQuestionType.TRUE_FALSE, 1);
        var later = question(2, QuizQuestionType.TRUE_FALSE, 1);
        var unseen = question(3, QuizQuestionType.TRUE_FALSE, 1);
        var strong = question(4, QuizQuestionType.TRUE_FALSE, 1);
        when(questions.findQuestions(CATALOG)).thenReturn(List.of(due, later, unseen, strong));
        var now = Instant.now();
        when(progress.findInCatalog(MEMBER, CATALOG))
                .thenReturn(List.of(
                        new TrainingProgress(MEMBER, 1, 1, 0, 0, 1, now, now.minus(Duration.ofDays(1))),
                        new TrainingProgress(MEMBER, 2, 2, 1, 0, 0, now, now.plus(Duration.ofDays(2))),
                        new TrainingProgress(MEMBER, 4, 5, 5, 0, 0, now, now.plus(Duration.ofDays(16)))));

        assertEquals(
                List.of(1, 3), ids(service.questions(STATION, MEMBER, CATALOG, TrainingMode.DUE, TrainingFilter.NONE)));
        assertEquals(
                List.of(1, 2),
                ids(service.questions(STATION, MEMBER, CATALOG, TrainingMode.WEAK, TrainingFilter.NONE)));
        assertEquals(
                List.of(1, 2, 3, 4),
                ids(service.questions(STATION, MEMBER, CATALOG, TrainingMode.ALL, TrainingFilter.NONE)));
        assertEquals(TrainingMode.DUE, TrainingMode.of(null));
        assertEquals(TrainingMode.WEAK, TrainingMode.of("weak"));
        when(progress.findInCatalog(MEMBER, CATALOG)).thenReturn(List.of());
        assertEquals(
                Set.of(1, 2, 3, 4),
                Set.copyOf(ids(service.questions(STATION, MEMBER, CATALOG, TrainingMode.DUE, TrainingFilter.NONE))));
    }

    private static List<Integer> ids(List<QuizQuestion> questions) {
        return questions.stream().map(QuizQuestion::id).toList();
    }
}
