/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.repository;

import dev.chojo.ember.feature.account.entity.Account;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.quiz.entity.CatalogMetadata;
import dev.chojo.ember.feature.quiz.entity.CatalogProgress;
import dev.chojo.ember.feature.quiz.entity.QuizQuestionType;
import dev.chojo.ember.feature.quiz.entity.TrainingOutcome;
import dev.chojo.ember.feature.quiz.entity.TrainingProgress;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A member's progress on a question is kept in one row that every answer replaces. */
class QuizTrainingRepositoryTest extends RepositoryTestBase {
    private static final QuizTrainingRepository repository = new QuizTrainingRepository();
    private static Station station;
    private static Account account;
    private static StationMember member;
    private static int catalogId;
    private static int questionId;

    @BeforeAll
    static void setup() {
        station = stationRepo.create("QuizTrainingRepoStation");
        account = accountRepo.create("quiztraining-repo@test.com", "Quiz", "Trainee");
        member = stationMemberRepo.create(station.id(), account.id());
        catalogId = quizCatalogRepo
                .create(station.id(), "TrainingRepoCatalog", "", true, CatalogMetadata.none(), null)
                .id();
        questionId = quizCatalogRepo
                .createQuestion(
                        catalogId,
                        null,
                        QuizQuestionType.TRUE_FALSE,
                        "Ist Wasser nass?",
                        "",
                        null,
                        1.0,
                        true,
                        "{\"correctAnswer\":true}",
                        0)
                .id();
    }

    @AfterAll
    static void cleanup() {
        stationRepo.delete(station.id());
        accountRepo.delete(account.id());
    }

    @Test
    void everyAnswerReplacesTheRowOfItsQuestion() {
        var now = Instant.now().truncatedTo(ChronoUnit.MILLIS);
        var first = TrainingProgress.first(member.id(), questionId, now).after(TrainingOutcome.RIGHT, now);
        repository.save(first);
        repository.save(first.after(TrainingOutcome.WRONG, now));

        var kept = repository.find(member.id(), questionId).orElseThrow();
        assertEquals(1, kept.box());
        assertEquals(1, kept.rightCount());
        assertEquals(1, kept.wrongCount());
        assertEquals(1, repository.findInCatalog(member.id(), catalogId).size());
        assertTrue(repository.find(member.id() + 100000, questionId).isEmpty());
    }

    @Test
    void theCountsPerCatalogHoldTheUnseenTheBoxesAndTheDue() {
        int second = quizCatalogRepo
                .createQuestion(
                        catalogId,
                        null,
                        QuizQuestionType.TRUE_FALSE,
                        "Brennt Sand?",
                        "",
                        null,
                        1.0,
                        true,
                        "{\"correctAnswer\":false}",
                        1)
                .id();
        quizCatalogRepo.setQuestionDifficulty(second, 6);
        var now = Instant.now();
        repository.save(TrainingProgress.first(member.id(), second, now).after(TrainingOutcome.RIGHT, now));

        var counts = repository.countByCatalog(station.id(), member.id()).stream()
                .filter(entry -> entry.catalogId() == catalogId)
                .findFirst()
                .orElseThrow();

        assertEquals(1, counts.boxes().get(1));
        assertEquals(counts.unseen() + counts.boxes().getFirst(), counts.due());
        assertEquals(List.of(6), counts.levels());
    }

    @Test
    void theCategoriesOfTrainingCatalogsAreCountedAndNothingElse() {
        int knots =
                quizCatalogRepo.createCategory(station.id(), "Knoten", "", 0).id();
        int closed = quizCatalogRepo
                .create(station.id(), "ClosedCatalog", "", false, CatalogMetadata.none(), null)
                .id();
        var other = stationRepo.create("QuizTrainingRepoOtherStation");
        try {
            int foreignCategory =
                    quizCatalogRepo.createCategory(other.id(), "Fremd", "", 0).id();
            int foreignCatalog = quizCatalogRepo
                    .create(other.id(), "ForeignCatalog", "", true, CatalogMetadata.none(), null)
                    .id();
            for (int position : new int[] {10, 11}) {
                quizCatalogRepo.createQuestion(
                        catalogId,
                        knots,
                        QuizQuestionType.TRUE_FALSE,
                        "Knoten " + position,
                        "",
                        null,
                        1.0,
                        true,
                        "{\"correctAnswer\":true}",
                        position);
            }
            quizCatalogRepo.createQuestion(
                    closed,
                    knots,
                    QuizQuestionType.TRUE_FALSE,
                    "Geschlossen",
                    "",
                    null,
                    1.0,
                    true,
                    "{\"correctAnswer\":true}",
                    0);
            quizCatalogRepo.createQuestion(
                    foreignCatalog,
                    foreignCategory,
                    QuizQuestionType.TRUE_FALSE,
                    "Fremd",
                    "",
                    null,
                    1.0,
                    true,
                    "{\"correctAnswer\":true}",
                    0);

            var categories = repository.trainingCategories(station.id());

            assertEquals(List.of(new CatalogProgress.TrainingCategory(knots, "Knoten", 2)), categories.get(catalogId));
            assertEquals(Set.of(catalogId), categories.keySet());
        } finally {
            stationRepo.delete(other.id());
        }
    }
}
