/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.service;

import dev.chojo.ember.api.refusal.QuizRefusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.feature.account.entity.Account;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.quiz.entity.CatalogMetadata;
import dev.chojo.ember.feature.quiz.entity.QuizQuestionType;
import dev.chojo.ember.feature.quiz.entity.SectionEntry;
import dev.chojo.ember.feature.quiz.entity.SourceEntry;
import dev.chojo.ember.feature.quiz.entity.TestStatus;
import dev.chojo.ember.feature.restriction.RestrictionSelection;
import dev.chojo.ember.feature.restriction.RestrictionType;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class QuizTestServiceTest extends RepositoryTestBase {
    private static QuizTestService service;
    private static Station station;
    private static Account account;
    private static StationMember member;
    private static int catalogId;
    private static int categoryId;
    private static int questionId;
    private static int testId;

    @BeforeAll
    static void setup() {
        service = new QuizTestService(
                quizTestRepo, new QuizQuestionSelector(quizCatalogRepo, quizTestRepo), restrictionService);
        station = stationRepo.create("QuizTestSvcStation");
        account = accountRepo.create("quiz-test-svc@test.com", "Quiz", "Tester");
        member = stationMemberRepo.create(station.id(), account.id());
        catalogId = quizCatalogRepo
                .create(station.id(), "Test Catalog", "Questions", false, CatalogMetadata.none(), null)
                .id();
        categoryId =
                quizCatalogRepo.createCategory(station.id(), "TestCat", "", 0).id();
        questionId = createQuestion("Base question", categoryId, 0);
    }

    @AfterAll
    static void cleanup() {
        for (var test : service.findTests(station.id())) {
            service.deleteTest(test.id());
        }
        for (var question : quizCatalogRepo.findQuestions(catalogId)) {
            quizCatalogRepo.deleteQuestion(question.id());
        }
        quizCatalogRepo.deleteCategory(categoryId);
        quizCatalogRepo.delete(catalogId);
        stationRepo.delete(station.id());
        accountRepo.delete(account.id());
    }

    private static int createQuestion(String title, Integer categoryId, int position) {
        return quizCatalogRepo
                .createQuestion(
                        catalogId,
                        categoryId,
                        QuizQuestionType.TRUE_FALSE,
                        title,
                        "",
                        null,
                        1.0,
                        false,
                        "{\"correctAnswer\":true}",
                        position)
                .id();
    }

    private static List<SectionEntry> oneSection(Integer categoryId, int questionCount) {
        return List.of(new SectionEntry(
                "Section",
                "",
                List.of(new SourceEntry(
                        catalogId, categoryId == null ? List.of() : List.of(categoryId), questionCount))));
    }

    @Test
    @Order(1)
    void createTest() {
        var test = service.createTest(station.id(), "First Aid Test", "Basic first aid", 60, false, false, member.id());
        assertEquals("First Aid Test", test.title());
        assertEquals(TestStatus.DRAFT, test.status());
        testId = test.id();
    }

    @Test
    @Order(2)
    void findTests() {
        assertTrue(service.findTests(station.id()).stream().anyMatch(t -> t.id() == testId));
    }

    @Test
    @Order(3)
    void findTest() {
        assertTrue(service.findTest(testId).isPresent());
        assertTrue(service.findTest(99999).isEmpty());
    }

    @Test
    @Order(4)
    void findTestsForMember() {
        assertNotNull(service.findTestsForMember(station.id(), member.id(), false));
    }

    @Test
    @Order(5)
    void updateTest() {
        assertTrue(service.updateTest(testId, "Updated Test", "Updated", 90, true, false, null, null));
        assertFalse(service.updateTest(99999, "Nothing", "", null, false, false, null, null));
    }

    @Test
    @Order(6)
    void countAttempts() {
        assertEquals(0, service.countAttempts(testId));
    }

    @Test
    @Order(10)
    void replaceSections() {
        service.replaceSections(testId, oneSection(categoryId, 1));
        var sections = service.findSections(testId);
        assertEquals(1, sections.size());
        assertEquals("Section", sections.getFirst().title());
        assertFalse(service.findSources(sections.getFirst().id()).isEmpty());
    }

    @Test
    @Order(11)
    void generateFrozenQuestions() {
        service.generateFrozenQuestions(testId);
        var frozen = service.findFrozenQuestions(testId);
        assertEquals(1, frozen.size());
        assertEquals(questionId, frozen.getFirst().questionId());
    }

    @Test
    @Order(12)
    void findAvailableReplacements() {
        int extra = createQuestion("Replacement candidate", categoryId, 1);
        var replacements = service.findAvailableReplacements(testId);
        assertTrue(replacements.stream().anyMatch(q -> q.id() == extra));
        quizCatalogRepo.deleteQuestion(extra);
    }

    @Test
    @Order(13)
    void replaceFrozenQuestion() {
        int extra = createQuestion("Manual replacement", null, 2);
        service.replaceFrozenQuestion(testId, 0, extra);
        assertTrue(service.findFrozenQuestions(testId).stream().anyMatch(fq -> fq.questionId() == extra));
        service.replaceFrozenQuestion(testId, 0, questionId);
        quizCatalogRepo.deleteQuestion(extra);
    }

    @Test
    @Order(14)
    void replaceWithRandomQuestion() {
        int extra = createQuestion("Random replacement", categoryId, 3);
        service.replaceWithRandomQuestion(testId, 0);
        assertTrue(service.findFrozenQuestions(testId).stream().anyMatch(fq -> fq.questionId() == extra));
        service.replaceFrozenQuestion(testId, 0, questionId);
        quizCatalogRepo.deleteQuestion(extra);
    }

    @Test
    @Order(15)
    void replaceWithRandomQuestionWithoutCandidates() {
        assertThrows(IllegalStateException.class, () -> service.replaceWithRandomQuestion(testId, 0));
    }

    @Test
    @Order(20)
    void activateTest() {
        assertTrue(service.activateTest(testId));
        assertEquals(TestStatus.ACTIVE, service.findTest(testId).orElseThrow().status());
    }

    @Test
    @Order(21)
    void closeTest() {
        assertTrue(service.closeTest(testId));
        assertEquals(TestStatus.CLOSED, service.findTest(testId).orElseThrow().status());
    }

    @Test
    @Order(30)
    void activateTestGeneratesFrozenQuestions() {
        var test = service.createTest(station.id(), "AutoFrozen", "", null, false, false, member.id());
        service.replaceSections(test.id(), oneSection(categoryId, 1));
        assertTrue(service.activateTest(test.id()));
        assertFalse(service.findFrozenQuestions(test.id()).isEmpty());
        service.deleteTest(test.id());
    }

    @Test
    @Order(31)
    void generateFrozenQuestionsShuffled() {
        var test = service.createTest(station.id(), "Shuffled", "", null, true, false, member.id());
        int second = createQuestion("Shuffle partner", categoryId, 4);
        service.replaceSections(test.id(), oneSection(categoryId, 0));
        service.generateFrozenQuestions(test.id());
        assertEquals(2, service.findFrozenQuestions(test.id()).size());
        service.deleteTest(test.id());
        quizCatalogRepo.deleteQuestion(second);
    }

    @Test
    @Order(32)
    void generateFrozenQuestionsBalancedAcrossCategories() {
        int otherCategory =
                quizCatalogRepo.createCategory(station.id(), "OtherCat", "", 1).id();
        int first = createQuestion("Balanced one", categoryId, 5);
        int second = createQuestion("Balanced two", categoryId, 6);
        int third = createQuestion("Balanced three", otherCategory, 7);

        var test = service.createTest(station.id(), "Balanced", "", null, false, false, member.id());
        service.replaceSections(test.id(), oneSection(null, 2));
        service.generateFrozenQuestions(test.id());
        assertEquals(2, service.findFrozenQuestions(test.id()).size());

        service.deleteTest(test.id());
        quizCatalogRepo.deleteQuestion(first);
        quizCatalogRepo.deleteQuestion(second);
        quizCatalogRepo.deleteQuestion(third);
        quizCatalogRepo.deleteCategory(otherCategory);
    }

    @Test
    @Order(33)
    void generateFrozenQuestionsTakesWholeCatalogWhenCountExceedsPool() {
        var test = service.createTest(station.id(), "WholeCatalog", "", null, false, false, member.id());
        var section = quizTestRepo.createSection(test.id(), "Section", "", 0);
        quizTestRepo.createSource(section.id(), catalogId, List.of(), 10);
        service.generateFrozenQuestions(test.id());
        assertEquals(1, service.findFrozenQuestions(test.id()).size());
        service.deleteTest(test.id());
    }

    /** A source asking for more questions than its catalog holds is refused, and the sections stay as they were. */
    @Test
    @Order(34)
    void aSourceAskingForTooManyQuestionsIsRefused() {
        var test = service.createTest(station.id(), "TooMany", "", null, false, false, member.id());
        service.replaceSections(test.id(), oneSection(categoryId, 1));

        var refused =
                assertThrows(RefusalResponse.class, () -> service.replaceSections(test.id(), oneSection(null, 2)));

        assertEquals(QuizRefusal.QUIZ_SOURCE_ASKS_FOR_TOO_MANY, refused.refusal());
        assertEquals(1, service.findSections(test.id()).size());
        service.deleteTest(test.id());
    }

    /** A source naming several categories draws from those alone. */
    @Test
    @Order(35)
    void aSourceDrawsFromItsCategoriesAlone() {
        int second =
                quizCatalogRepo.createCategory(station.id(), "SecondCat", "", 2).id();
        int third =
                quizCatalogRepo.createCategory(station.id(), "ThirdCat", "", 3).id();
        int inSecond = createQuestion("In second", second, 8);
        int inThird = createQuestion("In third", third, 9);
        var test = service.createTest(station.id(), "Several", "", null, false, false, member.id());
        service.replaceSections(
                test.id(),
                List.of(new SectionEntry(
                        "Section", "", List.of(new SourceEntry(catalogId, List.of(categoryId, second), 0)))));

        service.generateFrozenQuestions(test.id());

        var drawn = service.findFrozenQuestions(test.id()).stream()
                .map(frozen -> frozen.questionId())
                .collect(Collectors.toSet());
        assertEquals(Set.of(questionId, inSecond), drawn);
        var stored = service.findSources(
                        service.findSections(test.id()).getFirst().id())
                .getFirst();
        assertEquals(List.of(categoryId, second).stream().sorted().toList(), stored.categoryIds());
        service.deleteTest(test.id());
        quizCatalogRepo.deleteQuestion(inSecond);
        quizCatalogRepo.deleteQuestion(inThird);
        quizCatalogRepo.deleteCategory(second);
        quizCatalogRepo.deleteCategory(third);
    }

    @Test
    @Order(21)
    void aSourceDrawsOnlyRatedQuestionsInsideItsRange() {
        int easy = createQuestion("Leicht", null, 20);
        int hard = createQuestion("Schwer", null, 21);
        quizCatalogRepo.setQuestionDifficulty(easy, 2);
        quizCatalogRepo.setQuestionDifficulty(hard, 8);
        var test = service.createTest(station.id(), "Range", "", null, false, false, member.id());
        service.replaceSections(
                test.id(),
                List.of(new SectionEntry("Section", "", List.of(new SourceEntry(catalogId, List.of(), 0, 6, 10)))));

        service.generateFrozenQuestions(test.id());

        var drawn = service.findFrozenQuestions(test.id()).stream()
                .map(frozen -> frozen.questionId())
                .collect(Collectors.toSet());
        assertEquals(Set.of(hard), drawn);
        var stored = service.findSources(
                        service.findSections(test.id()).getFirst().id())
                .getFirst();
        assertEquals(6, stored.minDifficulty());
        assertEquals(10, stored.maxDifficulty());
        assertThrows(
                RefusalResponse.class,
                () -> service.replaceSections(
                        test.id(),
                        List.of(new SectionEntry("S", "", List.of(new SourceEntry(catalogId, List.of(), 0, 8, 3))))));
        assertThrows(
                RefusalResponse.class,
                () -> service.replaceSections(
                        test.id(),
                        List.of(new SectionEntry("S", "", List.of(new SourceEntry(catalogId, List.of(), 2, 6, 10))))));
        service.deleteTest(test.id());
        quizCatalogRepo.deleteQuestion(easy);
        quizCatalogRepo.deleteQuestion(hard);
    }

    @Test
    @Order(40)
    void findForcedPending() {
        var test = service.createTest(station.id(), "Forced", "", null, false, true, member.id());
        service.replaceSections(test.id(), oneSection(categoryId, 1));
        service.activateTest(test.id());
        assertTrue(
                service.findForcedPending(station.id(), member.id()).stream().anyMatch(item -> item.id() == test.id()));
        service.deleteTest(test.id());
    }

    /** After its end a mandatory test is owed only by the make-up writers, those with an open direct grant. */
    @Test
    @Order(41)
    void anEndedForcedTestIsOwedOnlyByMakeUpWriters() {
        var test = service.createTest(
                station.id(),
                "Forced ended",
                "",
                null,
                false,
                true,
                Instant.now().minusSeconds(86400),
                Instant.now().plusSeconds(3600),
                member.id());
        service.replaceSections(test.id(), oneSection(categoryId, 1));
        service.activateTest(test.id());
        quizTestRepo.update(
                test.id(),
                "Forced ended",
                "",
                null,
                false,
                true,
                Instant.now().minusSeconds(86400),
                Instant.now().minusSeconds(3600));
        assertTrue(service.findForcedPending(station.id(), member.id()).stream()
                .noneMatch(item -> item.id() == test.id()));

        quizTestRepo.grantMemberAccess(test.id(), member.id(), null);

        assertTrue(
                service.findForcedPending(station.id(), member.id()).stream().anyMatch(item -> item.id() == test.id()));
        service.deleteTest(test.id());
    }

    /** A test created with a start and an end keeps both. */
    @Test
    @Order(42)
    void aCreatedTestKeepsItsStartAndEnd() {
        var start = Instant.parse("2026-12-10T08:00:00Z");
        var end = Instant.parse("2026-12-10T10:00:00Z");

        var test = service.createTest(station.id(), "Timed", "", null, false, false, start, end, member.id());

        var stored = service.findTest(test.id()).orElseThrow();
        assertEquals(start, stored.startAt());
        assertEquals(end, stored.endAt());
        service.deleteTest(test.id());
    }

    /** A forced test restricted to a group is owed by its members and by nobody outside it. */
    @Test
    @Order(41)
    void aForcedTestIsOwedOnlyByThoseItIsRestrictedTo() {
        var insiderAccount = accountRepo.create("quiz-forced-insider@test.com", "In", "Gruppe");
        var insider = stationMemberRepo.create(station.id(), insiderAccount.id());
        var group = memberGroupRepo.create(station.id(), "Prüflinge");
        memberGroupRepo.addMember(group.id(), insider.id());
        var test = service.createTest(station.id(), "Forced restricted", "", null, false, true, member.id());
        service.replaceSections(test.id(), oneSection(categoryId, 1));
        restrictionService.setRestrictions(
                RestrictionType.QUIZ_TEST,
                test.id(),
                new RestrictionSelection(List.of(), List.of(group.id()), List.of(), List.of(), null));
        service.activateTest(test.id());
        try {
            assertTrue(service.findForcedPending(station.id(), insider.id()).stream()
                    .anyMatch(item -> item.id() == test.id()));
            assertTrue(service.findForcedPending(station.id(), member.id()).stream()
                    .noneMatch(item -> item.id() == test.id()));
        } finally {
            service.deleteTest(test.id());
            memberGroupRepo.delete(group.id());
            stationMemberRepo.delete(insider.id());
            accountRepo.delete(insiderAccount.id());
        }
    }

    @Test
    @Order(90)
    void deleteTest() {
        assertTrue(service.deleteTest(testId));
        assertFalse(service.deleteTest(testId));
    }
}
