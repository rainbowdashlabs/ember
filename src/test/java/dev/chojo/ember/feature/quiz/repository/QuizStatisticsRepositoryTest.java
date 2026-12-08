/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.repository;

import dev.chojo.ember.feature.account.entity.Account;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.quiz.entity.CatalogMetadata;
import dev.chojo.ember.feature.quiz.entity.QuizAnswerValue;
import dev.chojo.ember.feature.quiz.entity.QuizQuestionType;
import dev.chojo.ember.feature.quiz.entity.TrainingOutcome;
import dev.chojo.ember.feature.quiz.entity.TrainingProgress;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Statistics count test and training answers only since a question's content last changed. */
class QuizStatisticsRepositoryTest extends RepositoryTestBase {
    private static final QuizStatisticsRepository repository = new QuizStatisticsRepository();
    private static final QuizTrainingRepository training = new QuizTrainingRepository();
    private static Station station;
    private static Account account;
    private static StationMember member;
    private static int catalogId;
    private static int questionId;

    @BeforeAll
    static void setup() {
        station = stationRepo.create("QuizStatisticsRepoStation");
        account = accountRepo.create("quizstatistics-repo@test.com", "Quiz", "Statistik");
        member = stationMemberRepo.create(station.id(), account.id());
        catalogId = quizCatalogRepo
                .create(station.id(), "StatisticsCatalog", "", true, CatalogMetadata.none(), null)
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
    void answersGivenBeforeTheContentChangedNoLongerCount() {
        var test = quizTestRepo.create(station.id(), "Statistik", "", null, false, false, member.id());
        var attempt = quizTestRepo.createAttempt(test.id(), member.id(), 1);
        quizTestRepo.saveAnswer(attempt.id(), questionId, new QuizAnswerValue.TrueFalse(true));
        quizTestRepo.gradeAnswer(
                quizTestRepo.findAnswers(attempt.id()).getFirst().id(), 1.0);
        quizTestRepo.submitAttempt(attempt.id());
        var now = Instant.now();
        training.save(TrainingProgress.first(member.id(), questionId, now).after(TrainingOutcome.RIGHT, now));

        var handedIn = repository.handedInAnswers(catalogId);
        assertEquals(1, handedIn.size());
        assertEquals(1.0, handedIn.getFirst().points());
        assertEquals(1, repository.trainingCounts(catalogId).getFirst().right());

        quizCatalogRepo.markContentChanged(questionId);

        assertTrue(repository.handedInAnswers(catalogId).isEmpty());
        assertTrue(repository.trainingCounts(catalogId).isEmpty());
        var kept = training.find(member.id(), questionId).orElseThrow();
        assertEquals(2, kept.box());
        assertEquals(0, kept.rightCount());
    }
}
