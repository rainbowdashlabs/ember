/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.repository;

import dev.chojo.ember.feature.account.entity.Account;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.quiz.entity.CatalogMetadata;
import dev.chojo.ember.feature.quiz.entity.QuizQuestionType;
import dev.chojo.ember.feature.quiz.entity.TestStatus;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Questions move between catalogs by id, and an active test drawing from a question's category is found. */
class QuizQuestionMoveRepositoryTest extends RepositoryTestBase {
    private static Station station;
    private static Account account;
    private static StationMember member;
    private static int sourceId;
    private static int targetId;
    private static int knots;
    private static int ladders;

    @BeforeAll
    static void setup() {
        station = stationRepo.create("QuizMoveRepoStation");
        account = accountRepo.create("quizmove-repo@test.com", "Quiz", "Move");
        member = stationMemberRepo.create(station.id(), account.id());
        sourceId = quizCatalogRepo
                .create(station.id(), "Quelle", "", false, CatalogMetadata.none(), null)
                .id();
        targetId = quizCatalogRepo
                .create(station.id(), "Ziel", "", false, CatalogMetadata.none(), null)
                .id();
        knots = quizCatalogRepo.createCategory(station.id(), "Knoten", "", 0).id();
        ladders = quizCatalogRepo.createCategory(station.id(), "Leitern", "", 1).id();
    }

    @AfterAll
    static void cleanup() {
        stationRepo.delete(station.id());
        accountRepo.delete(account.id());
    }

    private static int question(Integer category) {
        return quizCatalogRepo
                .createQuestion(
                        sourceId,
                        category,
                        QuizQuestionType.TRUE_FALSE,
                        "Frage",
                        "",
                        null,
                        1.0,
                        true,
                        "{\"correctAnswer\":true}",
                        0)
                .id();
    }

    @Test
    void movedQuestionsKeepTheirIdsAndOnlyTheSourcesQuestionsMove() {
        int first = question(null);
        int foreign = quizCatalogRepo
                .createQuestion(
                        targetId,
                        null,
                        QuizQuestionType.TRUE_FALSE,
                        "Schon dort",
                        "",
                        null,
                        1.0,
                        true,
                        "{\"correctAnswer\":true}",
                        0)
                .id();

        assertEquals(1, quizCatalogRepo.moveQuestions(sourceId, targetId, List.of(first, foreign)));
        assertEquals(
                targetId, quizCatalogRepo.findQuestionById(first).orElseThrow().catalogId());
    }

    @Test
    void onlyActiveTestsDrawingTheCategoryAreNamed() {
        var drawingKnots = quizTestRepo.create(station.id(), "Knotentest", "", null, false, false, member.id());
        quizTestRepo.createSource(
                quizTestRepo.createSection(drawingKnots.id(), "S", "", 0).id(), sourceId, List.of(knots), 0);
        var drawingAll = quizTestRepo.create(station.id(), "Alles", "", null, false, false, member.id());
        quizTestRepo.createSource(
                quizTestRepo.createSection(drawingAll.id(), "S", "", 0).id(), sourceId, List.of(), 0);
        var draft = quizTestRepo.create(station.id(), "Entwurf", "", null, false, false, member.id());
        quizTestRepo.createSource(
                quizTestRepo.createSection(draft.id(), "S", "", 0).id(), sourceId, List.of(), 0);
        quizTestRepo.updateStatus(drawingKnots.id(), TestStatus.ACTIVE);
        quizTestRepo.updateStatus(drawingAll.id(), TestStatus.ACTIVE);

        assertEquals(List.of("Alles", "Knotentest"), quizTestRepo.activeTestsDrawing(sourceId, knots));
        assertEquals(List.of("Alles"), quizTestRepo.activeTestsDrawing(sourceId, ladders));
        assertEquals(List.of("Alles"), quizTestRepo.activeTestsDrawing(sourceId, null));
        assertEquals(List.of(), quizTestRepo.activeTestsDrawing(targetId, knots));
    }
}
