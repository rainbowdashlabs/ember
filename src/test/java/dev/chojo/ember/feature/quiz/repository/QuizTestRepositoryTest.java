/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.repository;

import dev.chojo.ember.feature.account.entity.Account;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.quiz.entity.AttemptStatus;
import dev.chojo.ember.feature.quiz.entity.CatalogMetadata;
import dev.chojo.ember.feature.quiz.entity.QuizAnswerValue;
import dev.chojo.ember.feature.quiz.entity.QuizQuestionType;
import dev.chojo.ember.feature.quiz.entity.TestStatus;
import dev.chojo.ember.feature.restriction.RestrictionMode;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class QuizTestRepositoryTest extends RepositoryTestBase {
    private static Station station;
    private static Account account;
    private static StationMember member;
    private static int testId;
    private static int catalogId;
    private static int questionId;
    private static int sectionId;

    @BeforeAll
    static void setup() {
        station = stationRepo.create("QuizTestRepoStation");
        account = accountRepo.create("quiztest-repo@test.com", "Quiz", "Tester");
        member = stationMemberRepo.create(station.id(), account.id());

        catalogId = quizCatalogRepo
                .create(station.id(), "TestRepoCatalog", "", false, CatalogMetadata.none(), null)
                .id();
        questionId = quizCatalogRepo
                .createQuestion(
                        catalogId,
                        null,
                        QuizQuestionType.TRUE_FALSE,
                        "Is the sky blue?",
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
        quizCatalogRepo.delete(catalogId);
        stationRepo.delete(station.id());
        accountRepo.delete(account.id());
    }

    @Test
    @Order(1)
    void createTest() {
        var test =
                quizTestRepo.create(station.id(), "First Aid Test", "Basic first aid", 60, false, false, member.id());
        assertNotNull(test);
        assertEquals("First Aid Test", test.title());
        assertEquals(TestStatus.DRAFT, test.status());
        testId = test.id();
    }

    @Test
    @Order(2)
    void findByStation() {
        var tests = quizTestRepo.findByStation(station.id());
        assertFalse(tests.isEmpty());
        assertTrue(tests.stream().anyMatch(t -> t.id() == testId));
    }

    @Test
    @Order(3)
    void findById() {
        var found = quizTestRepo.findById(testId);
        assertTrue(found.isPresent());
        assertTrue(quizTestRepo.findById(99999).isEmpty());
    }

    @Test
    @Order(4)
    void updateTest() {
        assertTrue(quizTestRepo.update(testId, "Updated Test", "Updated desc", 90, true, true, null, null));
        var found = quizTestRepo.findById(testId).orElseThrow();
        assertEquals("Updated Test", found.title());
        assertTrue(found.shuffle());
        assertTrue(found.forced());
    }

    @Test
    @Order(5)
    void updateStatus() {
        assertTrue(quizTestRepo.updateStatus(testId, TestStatus.ACTIVE));
        assertEquals(
                TestStatus.ACTIVE, quizTestRepo.findById(testId).orElseThrow().status());
    }

    @Test
    @Order(6)
    void updateRestrictionMode() {
        assertTrue(quizTestRepo.updateRestrictionMode(testId, RestrictionMode.AND));
        assertEquals(
                RestrictionMode.AND, quizTestRepo.findById(testId).orElseThrow().restrictionMode());
    }

    @Test
    @Order(7)
    void countAttempts() {
        assertEquals(0, quizTestRepo.countAttempts(testId));
    }

    @Test
    @Order(10)
    void createSection() {
        var section = quizTestRepo.createSection(testId, "Section One", "First section", 0);
        assertNotNull(section);
        assertEquals("Section One", section.title());
        sectionId = section.id();
    }

    @Test
    @Order(11)
    void findSections() {
        var sections = quizTestRepo.findSections(testId);
        assertFalse(sections.isEmpty());
        assertTrue(sections.stream().anyMatch(s -> s.id() == sectionId));
    }

    @Test
    @Order(12)
    void updateSection() {
        assertTrue(quizTestRepo.updateSection(sectionId, "Updated Section", "Updated desc", 1));
    }

    @Test
    @Order(13)
    void createSource() {
        var source = quizTestRepo.createSource(sectionId, catalogId, List.of(), 1);
        assertNotNull(source);
        assertEquals(catalogId, source.catalogId());

        var sources = quizTestRepo.findSources(sectionId);
        assertFalse(sources.isEmpty());
    }

    @Test
    @Order(14)
    void deleteSourcesBySection() {
        quizTestRepo.deleteSourcesBySection(sectionId);
        assertTrue(quizTestRepo.findSources(sectionId).isEmpty());
    }

    @Test
    @Order(20)
    void frozenQuestions() {
        quizTestRepo.createFrozenQuestion(testId, questionId, sectionId, 0);
        var frozen = quizTestRepo.findFrozenQuestions(testId);
        assertFalse(frozen.isEmpty());
        assertEquals(questionId, frozen.getFirst().questionId());
    }

    @Test
    @Order(21)
    void deleteFrozenQuestionAtPosition() {
        quizTestRepo.deleteFrozenQuestionAtPosition(testId, 0);
        assertTrue(quizTestRepo.findFrozenQuestions(testId).isEmpty());
    }

    @Test
    @Order(22)
    void deleteFrozenQuestions() {
        quizTestRepo.createFrozenQuestion(testId, questionId, null, 0);
        assertFalse(quizTestRepo.findFrozenQuestions(testId).isEmpty());
        quizTestRepo.deleteFrozenQuestions(testId);
        assertTrue(quizTestRepo.findFrozenQuestions(testId).isEmpty());
    }

    @Test
    @Order(30)
    void createAttempt() {
        quizTestRepo.createFrozenQuestion(testId, questionId, null, 0);
        var attempt = quizTestRepo.createAttempt(testId, member.id(), 10);
        assertNotNull(attempt);
        assertEquals(testId, attempt.testId());
        assertEquals(member.id(), attempt.memberId());

        var found = quizTestRepo.findAttemptById(attempt.id());
        assertTrue(found.isPresent());

        var byMember = quizTestRepo.findAttempt(testId, member.id());
        assertTrue(byMember.isPresent());

        var attempts = quizTestRepo.findAttempts(testId);
        assertFalse(attempts.isEmpty());

        assertEquals(1, quizTestRepo.countAttempts(testId));
    }

    @Test
    @Order(31)
    void submitAttempt() {
        var attempt = quizTestRepo.findAttempt(testId, member.id()).orElseThrow();
        assertTrue(quizTestRepo.submitAttempt(attempt.id()));
    }

    @Test
    @Order(32)
    void gradeAttempt() {
        var attempt = quizTestRepo.findAttempt(testId, member.id()).orElseThrow();
        assertTrue(quizTestRepo.gradeAttempt(attempt.id(), 8.0, member.id()));
    }

    @Test
    @Order(40)
    void attemptQuestions() {
        var attempt = quizTestRepo.findAttempt(testId, member.id()).orElseThrow();
        quizTestRepo.createAttemptQuestion(attempt.id(), questionId, null, 0);
        var qs = quizTestRepo.findAttemptQuestions(attempt.id());
        assertFalse(qs.isEmpty());
    }

    @Test
    @Order(50)
    void saveAndFindAnswer() {
        var attempt = quizTestRepo.findAttempt(testId, member.id()).orElseThrow();
        quizTestRepo.saveAnswer(attempt.id(), questionId, new QuizAnswerValue.TrueFalse(true));
        var answers = quizTestRepo.findAnswers(attempt.id());
        assertFalse(answers.isEmpty());
        int answerId = answers.getFirst().id();
        assertTrue(quizTestRepo.findAnswerById(answerId).isPresent());
        assertEquals(
                attempt.id(),
                quizTestRepo.findAnswerById(answerId).orElseThrow().attemptId());
        assertTrue(quizTestRepo.findAnswerById(-1).isEmpty());
    }

    @Test
    @Order(51)
    void gradeAnswer() {
        var attempt = quizTestRepo.findAttempt(testId, member.id()).orElseThrow();
        var answers = quizTestRepo.findAnswers(attempt.id());
        if (!answers.isEmpty()) {
            assertTrue(quizTestRepo.gradeAnswer(answers.getFirst().id(), 1.0));
        }
    }

    @Test
    @Order(60)
    void memberAccess() {
        assertFalse(quizTestRepo.hasMemberAccess(testId, member.id()));
        quizTestRepo.grantMemberAccess(testId, member.id(), null);
        assertTrue(quizTestRepo.hasMemberAccess(testId, member.id()));
        quizTestRepo.revokeMemberAccess(testId, member.id());
        assertFalse(quizTestRepo.hasMemberAccess(testId, member.id()));
    }

    @Test
    @Order(61)
    void findByStationForMember() {
        var tests = quizTestRepo.findByStationForMember(station.id(), member.id(), false);
        assertNotNull(tests);
    }

    /** A source names each of its categories once, however often the request repeats one. */
    @Test
    @Order(65)
    void createSourceKeepsEachCategoryOnce() {
        var sec = quizTestRepo.createSection(testId, "Categories", "", 98);
        int first = quizCatalogRepo
                .createCategory(station.id(), "Repo first", "", 0)
                .id();
        int second = quizCatalogRepo
                .createCategory(station.id(), "Repo second", "", 1)
                .id();

        var src = quizTestRepo.createSource(sec.id(), catalogId, List.of(second, first, second), 2);

        assertEquals(List.of(Math.min(first, second), Math.max(first, second)), src.categoryIds());
        quizTestRepo.deleteSection(sec.id());
        quizCatalogRepo.deleteCategory(first);
        quizCatalogRepo.deleteCategory(second);
    }

    @Test
    @Order(62)
    void deleteSource() {
        var sec = quizTestRepo.createSection(testId, "TmpSection", "", 99);
        var src = quizTestRepo.createSource(sec.id(), catalogId, List.of(), 1);
        assertNotNull(src);
        assertTrue(quizTestRepo.deleteSource(src.id()));
        assertTrue(quizTestRepo.findSources(sec.id()).isEmpty());
        quizTestRepo.deleteSection(sec.id());
    }

    @Test
    @Order(63)
    void upsertAnswer() {
        var attempt = quizTestRepo.findAttempt(testId, member.id()).orElseThrow();
        var answer = new QuizAnswerValue.TrueFalse(false);
        assertDoesNotThrow(() -> quizTestRepo.upsertAnswer(attempt.id(), questionId, null, answer, 0));
        var answers = quizTestRepo.findAnswers(attempt.id());
        assertFalse(answers.isEmpty());
    }

    /** A handed in and graded attempt opens again with its answers kept and every grade dropped. */
    @Test
    @Order(64)
    void reopenAttemptKeepsAnswersAndDropsGrades() {
        var attempt = quizTestRepo.findAttempt(testId, member.id()).orElseThrow();
        quizTestRepo.submitAttempt(attempt.id());
        quizTestRepo.gradeAnswer(
                quizTestRepo.findAnswers(attempt.id()).getFirst().id(), 1.0);
        quizTestRepo.gradeAttempt(attempt.id(), 1.0, member.id());

        assertTrue(quizTestRepo.reopenAttempt(attempt.id()));

        var reopened = quizTestRepo.findAttemptById(attempt.id()).orElseThrow();
        assertEquals(AttemptStatus.IN_PROGRESS, reopened.status());
        assertNull(reopened.submittedAt());
        assertNull(reopened.gradedBy());
        assertEquals(0.0, reopened.totalPoints());
        var answers = quizTestRepo.findAnswers(attempt.id());
        assertFalse(answers.isEmpty());
        assertFalse(answers.getFirst().graded());
        assertNull(answers.getFirst().points());
    }

    /** An attempt still being written has nothing to open again. */
    @Test
    @Order(67)
    void reopenAttemptRefusesRunningAttempt() {
        var attempt = quizTestRepo.findAttempt(testId, member.id()).orElseThrow();
        assertFalse(quizTestRepo.reopenAttempt(attempt.id()));
    }

    /** A deleted attempt takes its answers along, so its member starts anew. */
    @Test
    @Order(68)
    void deleteAttemptRemovesAnswers() {
        var attempt = quizTestRepo.findAttempt(testId, member.id()).orElseThrow();

        assertTrue(quizTestRepo.deleteAttempt(attempt.id()));

        assertTrue(quizTestRepo.findAttemptById(attempt.id()).isEmpty());
        assertTrue(quizTestRepo.findAnswers(attempt.id()).isEmpty());
        assertFalse(quizTestRepo.deleteAttempt(attempt.id()));
    }

    @Test
    @Order(70)
    void deleteSection() {
        assertTrue(quizTestRepo.deleteSection(sectionId));
    }

    @Test
    @Order(99)
    void deleteTest() {
        quizTestRepo.deleteSectionsByTest(testId);
        assertTrue(quizTestRepo.delete(testId));
        assertTrue(quizTestRepo.findById(testId).isEmpty());
    }

    @Test
    void aMemberSeesOnlyGradedAttemptsOfTheOwnStationAndTheQuestionsChangedSince() {
        var graded = quizTestRepo.create(station.id(), "Bewertet", "", null, false, false, member.id());
        var open = quizTestRepo.create(station.id(), "Offen", "", null, false, false, member.id());
        var gradedAttempt = quizTestRepo.createAttempt(graded.id(), member.id(), 1);
        quizTestRepo.createAttemptQuestion(gradedAttempt.id(), questionId, null, 0);
        quizTestRepo.submitAttempt(gradedAttempt.id());
        quizTestRepo.gradeAttempt(gradedAttempt.id(), 1, member.id());
        var openAttempt = quizTestRepo.createAttempt(open.id(), member.id(), 1);
        quizTestRepo.submitAttempt(openAttempt.id());
        var otherStation = stationRepo.create("QuizTestRepoOtherStation");
        var foreign = quizTestRepo.create(otherStation.id(), "Fremd", "", null, false, false, member.id());
        var foreignAttempt = quizTestRepo.createAttempt(foreign.id(), member.id(), 1);
        quizTestRepo.submitAttempt(foreignAttempt.id());
        quizTestRepo.gradeAttempt(foreignAttempt.id(), 1, member.id());

        var results = quizTestRepo.findGradedAttempts(member.id(), station.id());
        assertEquals(1, results.size());
        assertEquals(gradedAttempt.id(), results.getFirst().attempt().id());
        assertEquals("Bewertet", results.getFirst().testTitle());
        assertTrue(
                quizTestRepo.findQuestionsChangedAfterHandIn(gradedAttempt.id()).isEmpty());

        quizCatalogRepo.markContentChanged(questionId);

        assertEquals(List.of(questionId), quizTestRepo.findQuestionsChangedAfterHandIn(gradedAttempt.id()));
        stationRepo.delete(otherStation.id());
    }
}
