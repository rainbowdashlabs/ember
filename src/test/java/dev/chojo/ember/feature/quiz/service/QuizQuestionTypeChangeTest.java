/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.service;

import dev.chojo.ember.api.refusal.QuizRefusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.feature.quiz.entity.CatalogMetadata;
import dev.chojo.ember.feature.quiz.entity.CreateQuestionCommand;
import dev.chojo.ember.feature.quiz.entity.QuestionConfig;
import dev.chojo.ember.feature.quiz.entity.QuizQuestion;
import dev.chojo.ember.feature.quiz.entity.QuizQuestionType;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * A stored question takes another type with the title and config written for it, loses its main picture, and
 * keeps its id; a config that does not fit the new type is refused before anything changes.
 */
class QuizQuestionTypeChangeTest extends RepositoryTestBase {
    private static QuizQuestionService service;
    private static Station station;
    private static int catalogId;

    @BeforeAll
    static void setup() {
        service = new QuizQuestionService(quizCatalogRepo, quizQuestionPictureRepo);
        station = stationRepo.create("QuizQuestionTypeChangeStation");
        catalogId = quizCatalogRepo
                .create(station.id(), "Type Change Catalog", "", false, CatalogMetadata.none(), null)
                .id();
    }

    @AfterAll
    static void cleanup() {
        for (var question : service.findQuestions(catalogId)) quizCatalogRepo.deleteQuestion(question.id());
        quizCatalogRepo.delete(catalogId);
        stationRepo.delete(station.id());
    }

    private static QuizQuestion freeText() {
        return service.createQuestion(
                CreateQuestionCommand.builder(catalogId, QuizQuestionType.FREE_ANSWER, "Wofür steht PSA?")
                        .imageUrl("uploaded")
                        .configJson("{\"answers\":[\"Persönliche Schutzausrüstung\"],\"lines\":1}")
                        .build());
    }

    @Test
    void aQuestionTakesTheNewTypeAndLosesItsPicture() {
        var question = freeText();

        var changed = service.changeType(
                        question.id(),
                        QuizQuestionType.MULTIPLE_CHOICE,
                        "Wofür steht PSA?",
                        "{\"options\":[{\"text\":\"Persönliche Schutzausrüstung\",\"correct\":true},"
                                + "{\"text\":\"Pflicht-Schutzanzug\",\"correct\":false}],\"pointsPerCorrect\":1}")
                .orElseThrow();

        assertEquals(question.id(), changed.id());
        assertEquals(QuizQuestionType.MULTIPLE_CHOICE, changed.quizQuestionType());
        assertInstanceOf(QuestionConfig.MultipleChoice.class, changed.config());
        assertNull(changed.imageUrl());
    }

    @Test
    void aGapQuestionGetsItsFixedTitleAndTheAnswersFromItsText() {
        var question = freeText();

        var changed = service.changeType(
                        question.id(),
                        QuizQuestionType.FILL_IN_THE_BLANK,
                        "Ergänze",
                        "{\"text\":\"Die [Würde] des Menschen ist unantastbar.\",\"distractors\":[\"Freiheit\"]}")
                .orElseThrow();

        assertEquals(QuizGapText.titleIn(service.languageOf(catalogId)), changed.title());
        var gap = assertInstanceOf(QuestionConfig.FillInTheBlank.class, changed.config());
        assertEquals(List.of("Würde"), gap.answers());
    }

    @Test
    void answersOfAnotherTypeDoNotMakeAnOrderingQuestion() {
        var question = freeText();

        var refused = assertThrows(
                RefusalResponse.class,
                () -> service.changeType(
                        question.id(),
                        QuizQuestionType.ORDERING,
                        "Reihenfolge",
                        "{\"options\":[{\"text\":\"A\",\"correct\":true}]}"));

        assertEquals(QuizRefusal.QUIZ_QUESTION_TYPE_DOES_NOT_FIT, refused.refusal());
        assertEquals(
                QuizQuestionType.FREE_ANSWER,
                service.findQuestion(question.id()).orElseThrow().quizQuestionType());
    }

    @Test
    void aQuestionATestHoldsKeepsItsType() {
        var question = freeText();
        var test = quizTestRepo.create(station.id(), "Typprüfung", "", 20, false, false, 0);
        quizTestRepo.createFrozenQuestion(test.id(), question.id(), null, 0);

        var refused = assertThrows(
                RefusalResponse.class,
                () -> service.changeType(
                        question.id(), QuizQuestionType.TRUE_FALSE, "Wofür steht PSA?", "{\"correctAnswer\":true}"));

        assertEquals(QuizRefusal.QUIZ_QUESTION_IN_USE, refused.refusal());
        quizTestRepo.deleteFrozenQuestions(test.id());
        quizTestRepo.delete(test.id());
    }

    @Test
    void aQuestionOnAPrintedSheetKeepsItsType() {
        var question = freeText();
        var test = quizTestRepo.create(station.id(), "Bogen", "", 20, false, false, 0);
        quizPaperSheetRepo.create(
                test.id(),
                "TYPE" + question.id(),
                null,
                null,
                "{\"seed\":1,\"questions\":[{\"questionId\":" + question.id() + ",\"number\":1}]}");

        var refused = assertThrows(
                RefusalResponse.class,
                () -> service.changeType(
                        question.id(), QuizQuestionType.TRUE_FALSE, "Wofür steht PSA?", "{\"correctAnswer\":true}"));

        assertEquals(QuizRefusal.QUIZ_QUESTION_IN_USE, refused.refusal());
    }

    @Test
    void aConfigThatDoesNotFitTheNewTypeChangesNothing() {
        var question = freeText();

        assertThrows(
                RefusalResponse.class,
                () -> service.changeType(
                        question.id(), QuizQuestionType.FILL_IN_THE_BLANK, "Ergänze", "{\"text\":\"Keine Lücke\"}"));

        assertEquals(
                QuizQuestionType.FREE_ANSWER,
                service.findQuestion(question.id()).orElseThrow().quizQuestionType());
    }
}
