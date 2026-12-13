/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.repository;

import dev.chojo.ember.feature.account.entity.Account;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.quiz.entity.CatalogMetadata;
import dev.chojo.ember.feature.quiz.entity.QuizQuestionReport;
import dev.chojo.ember.feature.quiz.entity.QuizQuestionType;
import dev.chojo.ember.feature.quiz.entity.QuizReportSource;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class QuizQuestionReportRepositoryTest extends RepositoryTestBase {
    private static Station station;
    private static Account account;
    private static StationMember member;
    private static int catalogId;
    private static int questionId;
    private static int reportId;

    @BeforeAll
    static void setup() {
        station = stationRepo.create("QuizReportRepoStation");
        account = accountRepo.create("quizreport-repo@test.com", "Quiz", "Reporter");
        member = stationMemberRepo.create(station.id(), account.id());

        catalogId = quizCatalogRepo
                .create(station.id(), "ReportRepoCatalog", "", true, CatalogMetadata.none(), null)
                .id();
        questionId = quizCatalogRepo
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

    @AfterAll
    static void cleanup() {
        stationRepo.delete(station.id());
        accountRepo.delete(account.id());
    }

    @Test
    @Order(1)
    void createKeepsTheReporter() {
        var report = quizQuestionReportRepo.create(questionId, member.id(), "Die Antwort stimmt nicht.");

        assertEquals(questionId, report.questionId());
        assertEquals("Die Antwort stimmt nicht.", report.note());
        assertEquals(member.id(), report.reportedBy());
        reportId = report.id();
    }

    /** A note whose author has left the station keeps the note and loses only the name. */
    @Test
    @Order(2)
    void createWithoutAMemberIsAnonymous() {
        var report = quizQuestionReportRepo.create(questionId, null, "Anonym gemeldet.");

        assertNull(report.reportedBy());
        assertTrue(quizQuestionReportRepo.delete(report.id()));
    }

    @Test
    @Order(3)
    void findByCatalogReadsTheOpenNotes() {
        var reports = quizQuestionReportRepo.findByCatalog(catalogId);

        assertEquals(1, reports.size());
        assertEquals(reportId, reports.getFirst().id());
    }

    @Test
    @Order(4)
    void findCatalogOfReportAnswersThePermissionQuestion() {
        assertEquals(
                catalogId, quizQuestionReportRepo.findCatalogOfReport(reportId).orElseThrow());
        assertTrue(quizQuestionReportRepo.findCatalogOfReport(reportId + 10_000).isEmpty());
    }

    @Test
    @Order(5)
    void deleteRemovesTheNote() {
        assertTrue(quizQuestionReportRepo.delete(reportId));
        assertFalse(quizQuestionReportRepo.delete(reportId));
        assertTrue(quizQuestionReportRepo.findByCatalog(catalogId).isEmpty());
    }

    /** Saving a question that answers its reports closes those, and a report of another question named with them stays. */
    @Test
    @Order(10)
    void deleteOfQuestionRemovesOnlyThatQuestionsReports() {
        int otherQuestion = quizCatalogRepo
                .createQuestion(
                        catalogId,
                        null,
                        QuizQuestionType.TRUE_FALSE,
                        "Is water wet?",
                        "",
                        null,
                        1.0,
                        false,
                        "{\"correctAnswer\":true}",
                        1)
                .id();
        var own = quizQuestionReportRepo.create(questionId, null, "Falsch.");
        var foreign = quizQuestionReportRepo.create(otherQuestion, null, "Auch falsch.");

        assertEquals(1, quizQuestionReportRepo.deleteOfQuestion(questionId, List.of(own.id(), foreign.id())));

        var left = quizQuestionReportRepo.findByCatalog(catalogId).stream()
                .map(QuizQuestionReport::id)
                .toList();
        assertTrue(left.contains(foreign.id()));
        assertFalse(left.contains(own.id()));
        assertEquals(0, quizQuestionReportRepo.deleteOfQuestion(questionId, List.of()));
    }

    /** A check replaces only the notes an AI left, a member's note on the same question stays. */
    @Test
    @Order(11)
    void replaceAiFindingsLeavesTheMembersNotes() {
        var members = quizQuestionReportRepo.create(questionId, member.id(), "Von Hand.");
        var ai = quizQuestionReportRepo.create(questionId, null, "Unklar: zwei Lesarten.", QuizReportSource.AI);
        assertEquals(QuizReportSource.AI, ai.source());

        quizQuestionReportRepo.replaceAiFindings(questionId, List.of("Erratbar: steht in der Frage."));

        var left = quizQuestionReportRepo.findByCatalog(catalogId);
        var ids = left.stream().map(QuizQuestionReport::id).toList();
        assertTrue(ids.contains(members.id()));
        assertFalse(ids.contains(ai.id()));
        assertEquals(QuizReportSource.MEMBER, members.source());
        assertTrue(left.stream()
                .anyMatch(report -> report.source() == QuizReportSource.AI
                        && report.note().equals("Erratbar: steht in der Frage.")));
    }
}
