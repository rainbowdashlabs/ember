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
import dev.chojo.ember.feature.quiz.entity.QuizQuestion;
import dev.chojo.ember.feature.quiz.entity.QuizQuestionSource;
import dev.chojo.ember.feature.quiz.entity.QuizQuestionType;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Where a question comes from: stored with the question, changed by a person only between checked and
 * unchecked AI questions, and set to an unchecked AI question when an AI rewrites it.
 */
class QuizQuestionSourceServiceTest extends RepositoryTestBase {
    private static QuizQuestionService service;
    private static Station station;
    private static int catalogId;
    private static int otherCatalogId;

    @BeforeAll
    static void setup() {
        service = new QuizQuestionService(quizCatalogRepo, quizQuestionPictureRepo);
        station = stationRepo.create("QuizQuestionSourceStation");
        catalogId = quizCatalogRepo
                .create(station.id(), "Source Catalog", "", false, CatalogMetadata.none(), null)
                .id();
        otherCatalogId = quizCatalogRepo
                .create(station.id(), "Other Source Catalog", "", false, CatalogMetadata.none(), null)
                .id();
    }

    @AfterAll
    static void cleanup() {
        for (int catalog : List.of(catalogId, otherCatalogId)) {
            for (var question : service.findQuestions(catalog)) quizCatalogRepo.deleteQuestion(question.id());
            quizCatalogRepo.delete(catalog);
        }
        stationRepo.delete(station.id());
    }

    private static QuizQuestion create(int catalog, QuizQuestionSource source) {
        return service.createQuestion(CreateQuestionCommand.builder(catalog, QuizQuestionType.TRUE_FALSE, "Is it?")
                .configJson("{\"correctAnswer\":true}")
                .source(source)
                .build());
    }

    private static QuizQuestionSource stored(QuizQuestion question) {
        return service.findQuestion(question.id()).orElseThrow().source();
    }

    @Test
    void aQuestionKeepsTheSourceItWasCreatedWith() {
        assertEquals(QuizQuestionSource.HUMAN, stored(create(catalogId, QuizQuestionSource.HUMAN)));
        assertEquals(QuizQuestionSource.AI_GENERATED, stored(create(catalogId, QuizQuestionSource.AI_GENERATED)));
        var command = CreateQuestionCommand.builder(catalogId, QuizQuestionType.TRUE_FALSE, "Plain")
                .configJson("{\"correctAnswer\":true}")
                .build();
        assertEquals(QuizQuestionSource.HUMAN, stored(service.createQuestion(command)));
    }

    @Test
    void anAiQuestionIsCheckedAndUncheckedButNeverBecomesAPersonsQuestion() {
        var question = create(catalogId, QuizQuestionSource.AI_GENERATED);

        service.updateSource(question.id(), QuizQuestionSource.AI_GENERATED_VERIFIED);
        assertEquals(QuizQuestionSource.AI_GENERATED_VERIFIED, stored(question));
        service.updateSource(question.id(), QuizQuestionSource.AI_GENERATED);
        assertEquals(QuizQuestionSource.AI_GENERATED, stored(question));

        var refused = assertThrows(
                RefusalResponse.class, () -> service.updateSource(question.id(), QuizQuestionSource.HUMAN));
        assertEquals(QuizRefusal.QUIZ_QUESTION_SOURCE_FIXED, refused.refusal());
        assertEquals(QuizQuestionSource.AI_GENERATED, stored(question));
    }

    @Test
    void aPersonsQuestionCannotBeMarkedAsAnAiQuestion() {
        var question = create(catalogId, QuizQuestionSource.HUMAN);

        service.updateSource(question.id(), QuizQuestionSource.HUMAN);
        var refused = assertThrows(
                RefusalResponse.class,
                () -> service.updateSource(question.id(), QuizQuestionSource.AI_GENERATED_VERIFIED));

        assertEquals(QuizRefusal.QUIZ_QUESTION_SOURCE_FIXED, refused.refusal());
        assertEquals(QuizQuestionSource.HUMAN, stored(question));
    }

    @Test
    void aRewriteByAnAiMakesAnyQuestionAnUncheckedAiQuestion() {
        var human = create(catalogId, QuizQuestionSource.HUMAN);
        var checked = create(catalogId, QuizQuestionSource.AI_GENERATED);
        service.updateSource(checked.id(), QuizQuestionSource.AI_GENERATED_VERIFIED);

        service.markRewrittenByAi(human.id());
        service.markRewrittenByAi(checked.id());

        assertEquals(QuizQuestionSource.AI_GENERATED, stored(human));
        assertEquals(QuizQuestionSource.AI_GENERATED, stored(checked));
    }

    @Test
    void anEditWithAnswersFromAnAiMakesTheQuestionAnUncheckedAiQuestion() {
        var human = create(catalogId, QuizQuestionSource.HUMAN);
        var checked = create(catalogId, QuizQuestionSource.AI_GENERATED);
        service.updateSource(checked.id(), QuizQuestionSource.AI_GENERATED_VERIFIED);

        service.applyEditedSource(human.id(), null, true);
        service.applyEditedSource(checked.id(), QuizQuestionSource.AI_GENERATED_VERIFIED, true);

        assertEquals(QuizQuestionSource.AI_GENERATED, stored(human));
        assertEquals(QuizQuestionSource.AI_GENERATED, stored(checked));
    }

    @Test
    void anEditNamingNoSourceKeepsTheStoredOne() {
        var checked = create(catalogId, QuizQuestionSource.AI_GENERATED);
        service.updateSource(checked.id(), QuizQuestionSource.AI_GENERATED_VERIFIED);

        service.applyEditedSource(checked.id(), null, false);

        assertEquals(QuizQuestionSource.AI_GENERATED_VERIFIED, stored(checked));
    }

    @Test
    void verifyingMarksOnlyUncheckedAiQuestionsOfTheCatalog() {
        var unchecked = create(catalogId, QuizQuestionSource.AI_GENERATED);
        var human = create(catalogId, QuizQuestionSource.HUMAN);
        var elsewhere = create(otherCatalogId, QuizQuestionSource.AI_GENERATED);

        int verified = service.verifyQuestions(catalogId, List.of(unchecked.id(), human.id(), elsewhere.id()));

        assertEquals(1, verified);
        assertEquals(QuizQuestionSource.AI_GENERATED_VERIFIED, stored(unchecked));
        assertEquals(QuizQuestionSource.HUMAN, stored(human));
        assertEquals(QuizQuestionSource.AI_GENERATED, stored(elsewhere));
    }
}
